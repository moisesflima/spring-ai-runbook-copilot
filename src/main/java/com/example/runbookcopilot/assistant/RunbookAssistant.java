package com.example.runbookcopilot.assistant;

import com.example.runbookcopilot.retrieval.RunbookRetriever;
import com.example.runbookcopilot.tools.IncidentMetricsTool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Service for generating grounded responses using RAG.
 * Uses Spring AI ChatClient with retrieval augmentation.
 */
@Service
public class RunbookAssistant {

    private static final Logger log = LoggerFactory.getLogger(RunbookAssistant.class);

    private final RunbookRetriever retriever;
    private final ChatClient chatClient;
    private final IncidentMetricsTool metricsTool;
    private final AssistantProperties properties;

    public RunbookAssistant(RunbookRetriever retriever,
                            ChatClient.Builder chatClientBuilder,
                            IncidentMetricsTool metricsTool,
                            AssistantProperties properties) {
        this.retriever = retriever;
        this.chatClient = chatClientBuilder
            .defaultSystem(SYSTEM_PROMPT)
            .build();
        this.metricsTool = metricsTool;
        this.properties = properties;
    }

    private static final String SYSTEM_PROMPT = """
        You are an incident response assistant for a technical operations team.
        Your role is to help engineers diagnose and resolve incidents by providing
        information grounded in the official runbooks.

        RULES:
        1. ONLY use information from the provided runbook excerpts. Do not hallucinate.
        2. If the runbooks don't contain relevant information, say "I couldn't find sufficient evidence in the runbooks to answer this question."
        3. Always cite your sources using the format [sourceId:section].
        4. Be concise and actionable.
        5. Never execute commands or suggest actions outside the approved remediation list.
        6. If asked to perform an action, explain that it requires operator approval.
        """;

    /**
     * Generates a response to an incident question using RAG.
     */
    public AssistantResponse answerQuestion(String question, String incidentId, String namespace) {
        log.info("Answering question for incident {}: {}", incidentId, question);

        // Retrieve relevant passages
        var retrievalResult = retriever.retrieve(question, namespace);

        if (retrievalResult.citations().isEmpty()) {
            return new AssistantResponse(
                question,
                incidentId,
                "I couldn't find sufficient evidence in the runbooks to answer this question.",
                List.of(),
                ConfidencePolicy.NO_EVIDENCE,
                retrievalResult.totalMatches()
            );
        }

        // Build context with citations
        String context = buildContextWithCitations(retrievalResult.citations());

        // Generate response
        String userPrompt = buildUserPrompt(question, context, incidentId);
        ChatResponse response = chatClient.prompt()
            .user(userPrompt)
            .call()
            .chatResponse();

        String answer = response.getResult().getOutput().getText();

        // Validate citations in response
        var validatedCitations = validateCitations(answer, retrievalResult.citations());

        // Determine confidence policy
        ConfidencePolicy policy = determineConfidencePolicy(validatedCitations, retrievalResult.totalMatches());

        return new AssistantResponse(
            question,
            incidentId,
            answer,
            validatedCitations,
            policy,
            retrievalResult.totalMatches()
        );
    }

    /**
     * Gets incident metrics (read-only tool).
     */
    public IncidentMetricsTool.Metrics getIncidentMetrics(String incidentId) {
        return metricsTool.getIncidentMetrics(incidentId);
    }

    private String buildContextWithCitations(List<RunbookRetriever.Citation> citations) {
        StringBuilder sb = new StringBuilder();
        sb.append("Relevant runbook excerpts:\n\n");
        for (int i = 0; i < citations.size(); i++) {
            var c = citations.get(i);
            sb.append(String.format("[%d] Source: %s, Section: %s\n%s\n\n",
                i + 1, c.sourceId(), c.section(), c.excerpt()));
        }
        return sb.toString();
    }

    private String buildUserPrompt(String question, String context, String incidentId) {
        return String.format("""
            Incident ID: %s
            Question: %s

            %s

            Provide a concise answer citing sources using [sourceId:section] format.
            If the excerpts don't contain enough information, say so.
            """, incidentId, question, context);
    }

    private List<RunbookRetriever.Citation> validateCitations(String answer, List<RunbookRetriever.Citation> retrieved) {
        // Check that each citation in the answer corresponds to a retrieved passage
        // This is a simplified validation - in production, would use more sophisticated matching
        return retrieved.stream()
            .filter(c -> answer.contains(c.sourceId()) || answer.contains(c.section()))
            .toList();
    }

    private ConfidencePolicy determineConfidencePolicy(List<RunbookRetriever.Citation> citations, int totalMatches) {
        if (citations.isEmpty()) {
            return ConfidencePolicy.NO_EVIDENCE;
        }
        if (citations.size() >= 3 && totalMatches >= 5) {
            return ConfidencePolicy.HIGH;
        }
        if (citations.size() >= 1) {
            return ConfidencePolicy.MEDIUM;
        }
        return ConfidencePolicy.LOW;
    }

    public record AssistantResponse(
        String question,
        String incidentId,
        String answer,
        List<RunbookRetriever.Citation> citations,
        ConfidencePolicy confidencePolicy,
        int totalMatches
    ) {}

    public enum ConfidencePolicy {
        HIGH,      // Multiple strong citations
        MEDIUM,    // Some citations
        LOW,       // Weak citations
        NO_EVIDENCE // No relevant passages found
    }
}