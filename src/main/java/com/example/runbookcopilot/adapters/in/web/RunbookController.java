package com.example.runbookcopilot.adapters.in.web;

import com.example.runbookcopilot.approvals.RemediationProposal;
import com.example.runbookcopilot.approvals.RemediationService;
import com.example.runbookcopilot.assistant.RunbookAssistant;
import com.example.runbookcopilot.ingestion.RunbookIngestionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST controller for runbook copilot operations.
 */
@RestController
@RequestMapping("/api")
public class RunbookController {

    private static final Logger log = LoggerFactory.getLogger(RunbookController.class);

    private final RunbookIngestionService ingestionService;
    private final RunbookAssistant assistant;
    private final RemediationService remediationService;

    public RunbookController(RunbookIngestionService ingestionService,
                             RunbookAssistant assistant,
                             RemediationService remediationService) {
        this.ingestionService = ingestionService;
        this.assistant = assistant;
        this.remediationService = remediationService;
    }

    /**
     * Ingests runbook documents from sample data directory.
     */
    @PostMapping("/knowledge/ingest")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RunbookIngestionService.IngestionResult> ingestKnowledge() {
        log.info("Starting knowledge ingestion");
        var result = ingestionService.ingestSampleData();
        log.info("Ingestion completed: {} documents, {} chunks created, {} chunks updated",
            result.documentsProcessed(), result.chunksCreated(), result.chunksUpdated());
        return ResponseEntity.ok(result);
    }

    /**
     * Asks a question about an incident.
     */
    @PostMapping("/chat")
    public ResponseEntity<RunbookAssistant.AssistantResponse> chat(
            @Valid @RequestBody ChatRequest request) {
        log.info("Chat request for incident {}: {}", request.incidentId(), request.question());

        var response = assistant.answerQuestion(
            request.question(),
            request.incidentId(),
            request.namespace() != null ? request.namespace() : "default"
        );

        return ResponseEntity.ok(response);
    }

    /**
     * Gets incident metrics (read-only tool).
     */
    @GetMapping("/incidents/{incidentId}/metrics")
    public ResponseEntity<IncidentMetricsTool.Metrics> getIncidentMetrics(
            @PathVariable @NotBlank String incidentId) {
        var metrics = assistant.getIncidentMetrics(incidentId);
        return ResponseEntity.ok(metrics);
    }

    /**
     * Creates a remediation proposal.
     */
    @PostMapping("/remediation/proposals")
    @PreAuthorize("hasRole('OPERATOR')")
    public ResponseEntity<RemediationProposal> createProposal(
            @Valid @RequestBody CreateProposalRequest request) {
        log.info("Creating remediation proposal for incident {}: {}", request.incidentId(), request.actionType());

        var proposal = remediationService.createProposal(
            request.incidentId(),
            request.actionType(),
            request.parameters(),
            request.requestedBy()
        );

        return ResponseEntity.ok(proposal);
    }

    /**
     * Approves a remediation proposal.
     */
    @PostMapping("/remediation/proposals/{proposalId}/approve")
    @PreAuthorize("hasRole('OPERATOR')")
    public ResponseEntity<RemediationProposal> approveProposal(
            @PathVariable java.util.UUID proposalId,
            @Valid @RequestBody ApprovalRequest request) {
        log.info("Approving remediation proposal {} by {}", proposalId, request.approvedBy());

        var proposal = remediationService.approve(proposalId, request.approvedBy(), request.reason());
        return ResponseEntity.ok(proposal);
    }

    /**
     * Rejects a remediation proposal.
     */
    @PostMapping("/remediation/proposals/{proposalId}/reject")
    @PreAuthorize("hasRole('OPERATOR')")
    public ResponseEntity<RemediationProposal> rejectProposal(
            @PathVariable java.util.UUID proposalId,
            @Valid @RequestBody ApprovalRequest request) {
        log.info("Rejecting remediation proposal {} by {}", proposalId, request.approvedBy());

        var proposal = remediationService.reject(proposalId, request.approvedBy(), request.reason());
        return ResponseEntity.ok(proposal);
    }

    /**
     * Executes an approved remediation proposal.
     */
    @PostMapping("/remediation/proposals/{proposalId}/execute")
    @PreAuthorize("hasRole('OPERATOR')")
    public ResponseEntity<RemediationProposal> executeProposal(
            @PathVariable java.util.UUID proposalId) {
        log.info("Executing remediation proposal {}", proposalId);

        var proposal = remediationService.execute(proposalId);
        return ResponseEntity.ok(proposal);
    }

    /**
     * Gets proposals for an incident.
     */
    @GetMapping("/incidents/{incidentId}/proposals")
    public ResponseEntity<List<RemediationProposal>> getProposals(
            @PathVariable @NotBlank String incidentId) {
        var proposals = remediationService.getProposalsForIncident(incidentId);
        return ResponseEntity.ok(proposals);
    }

    // Request DTOs

    public record ChatRequest(
        @NotBlank String question,
        @NotBlank String incidentId,
        String namespace
    ) {}

    public record CreateProposalRequest(
        @NotBlank String incidentId,
        @NotBlank String actionType,
        Map<String, Object> parameters,
        @NotBlank String requestedBy
    ) {}

    public record ApprovalRequest(
        @NotBlank String approvedBy,
        @NotBlank String reason
    ) {}
}