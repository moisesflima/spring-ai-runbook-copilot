package com.example.runbookcopilot.retrieval;

import com.example.runbookcopilot.adapters.out.vectorstore.VectorStoreAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Service for retrieving relevant runbook passages using RAG.
 */
@Service
public class RunbookRetriever {

    private static final Logger log = LoggerFactory.getLogger(RunbookRetriever.class);

    private final VectorStoreAdapter vectorStoreAdapter;
    private final RetrievalProperties properties;

    public RunbookRetriever(VectorStoreAdapter vectorStoreAdapter, RetrievalProperties properties) {
        this.vectorStoreAdapter = vectorStoreAdapter;
        this.properties = properties;
    }

    /**
     * Retrieves relevant passages for a query.
     */
    public RetrievalResult retrieve(String query, String namespace) {
        log.debug("Retrieving for query: '{}' in namespace: '{}'", query, namespace);

        List<Document> documents = vectorStoreAdapter.similaritySearch(
            query,
            properties.getTopK(),
            namespace
        );

        // Filter by similarity threshold if available
        List<Document> filtered = documents.stream()
            .filter(d -> {
                Double score = d.getMetadata().get("score");
                return score == null || score >= properties.getMinSimilarity();
            })
            .collect(Collectors.toList());

        // Extract citations
        List<Citation> citations = filtered.stream()
            .map(this::toCitation)
            .collect(Collectors.toList());

        // Combine content for context
        String context = filtered.stream()
            .map(Document::getText)
            .collect(Collectors.joining("\n\n---\n\n"));

        log.debug("Retrieved {} passages, {} citations", filtered.size(), citations.size());

        return new RetrievalResult(query, namespace, context, citations, filtered.size());
    }

    private Citation toCitation(Document doc) {
        String sourceId = (String) doc.getMetadata().getOrDefault("sourceId", "unknown");
        String section = (String) doc.getMetadata().getOrDefault("section", "unknown");
        Integer chunkIndex = (Integer) doc.getMetadata().getOrDefault("chunkIndex", 0);
        Double score = (Double) doc.getMetadata().get("score");

        // Truncate excerpt for citation
        String excerpt = doc.getText();
        if (excerpt.length() > 300) {
            excerpt = excerpt.substring(0, 300) + "...";
        }

        return new Citation(sourceId, section, chunkIndex, excerpt, score);
    }

    public record RetrievalResult(
        String query,
        String namespace,
        String context,
        List<Citation> citations,
        int totalMatches
    ) {}

    public record Citation(
        String sourceId,
        String section,
        int chunkIndex,
        String excerpt,
        Double similarityScore
    ) {}
}