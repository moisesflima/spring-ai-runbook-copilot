package com.example.runbookcopilot.approvals;

import com.example.runbookcopilot.adapters.out.persistence.RemediationProposalRepository;
import com.example.runbookcopilot.audit.AuditService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Service for managing remediation proposals with approval gating.
 */
@Service
@Transactional
public class RemediationService {

    private static final Logger log = LoggerFactory.getLogger(RemediationService.class);

    // Allowlisted actions that can be proposed
    private static final Set<String> ALLOWED_ACTIONS = Set.of(
        "RESTART_MOCK_WORKER",
        "CLEAR_MOCK_CACHE",
        "SCALE_MOCK_SERVICE"
    );

    private final RemediationProposalRepository proposalRepository;
    private final AuditService auditService;

    public RemediationService(RemediationProposalRepository proposalRepository,
                              AuditService auditService) {
        this.proposalRepository = proposalRepository;
        this.auditService = auditService;
    }

    /**
     * Creates a remediation proposal.
     */
    public RemediationProposal createProposal(String incidentId, String actionType,
                                              Map<String, Object> parameters, String requestedBy) {
        // Validate action type
        if (!ALLOWED_ACTIONS.contains(actionType)) {
            throw new IllegalArgumentException("Action not allowed: " + actionType +
                ". Allowed actions: " + ALLOWED_ACTIONS);
        }

        // Check for existing pending proposal for same incident/action
        var existing = proposalRepository.findPendingByIncidentId(incidentId, ProposalStatus.PENDING);
        if (existing.isPresent()) {
            throw new IllegalStateException("Pending proposal already exists for incident: " + incidentId);
        }

        // Serialize parameters to JSON
        String paramsJson = toJson(parameters);

        RemediationProposal proposal = new RemediationProposal(incidentId, actionType, paramsJson, requestedBy);
        proposal = proposalRepository.save(proposal);

        auditService.logAction("REMEDIATION_PROPOSED", incidentId, requestedBy,
            Map.of("proposalId", proposal.getId().toString(), "actionType", actionType));

        log.info("Created remediation proposal {} for incident {}: {}", proposal.getId(), incidentId, actionType);
        return proposal;
    }

    /**
     * Approves a remediation proposal.
     */
    public RemediationProposal approve(UUID proposalId, String approvedBy, String reason) {
        RemediationProposal proposal = proposalRepository.findById(proposalId)
            .orElseThrow(() -> new IllegalArgumentException("Proposal not found: " + proposalId));

        if (proposal.getStatus() != ProposalStatus.PENDING) {
            throw new IllegalStateException("Proposal is not pending: " + proposal.getStatus());
        }

        proposal.approve(approvedBy, reason);
        proposal = proposalRepository.save(proposal);

        auditService.logAction("REMEDIATION_APPROVED", proposal.getIncidentId(), approvedBy,
            Map.of("proposalId", proposalId.toString(), "reason", reason));

        log.info("Approved remediation proposal {} by {}", proposalId, approvedBy);
        return proposal;
    }

    /**
     * Rejects a remediation proposal.
     */
    public RemediationProposal reject(UUID proposalId, String rejectedBy, String reason) {
        RemediationProposal proposal = proposalRepository.findById(proposalId)
            .orElseThrow(() -> new IllegalArgumentException("Proposal not found: " + proposalId));

        if (proposal.getStatus() != ProposalStatus.PENDING) {
            throw new IllegalStateException("Proposal is not pending: " + proposal.getStatus());
        }

        proposal.reject(rejectedBy, reason);
        proposal = proposalRepository.save(proposal);

        auditService.logAction("REMEDIATION_REJECTED", proposal.getIncidentId(), rejectedBy,
            Map.of("proposalId", proposalId.toString(), "reason", reason));

        log.info("Rejected remediation proposal {} by {}", proposalId, rejectedBy);
        return proposal;
    }

    /**
     * Executes an approved remediation proposal (simulated).
     */
    public RemediationProposal execute(UUID proposalId) {
        RemediationProposal proposal = proposalRepository.findById(proposalId)
            .orElseThrow(() -> new IllegalArgumentException("Proposal not found: " + proposalId));

        if (proposal.getStatus() != ProposalStatus.APPROVED) {
            throw new IllegalStateException("Proposal must be approved before execution: " + proposal.getStatus());
        }

        // Simulate execution - in real app, would call actual remediation API
        String result = simulateExecution(proposal.getActionType(), proposal.getParameters());
        proposal.execute(result);
        proposal = proposalRepository.save(proposal);

        auditService.logAction("REMEDIATION_EXECUTED", proposal.getIncidentId(), "system",
            Map.of("proposalId", proposalId.toString(), "result", result));

        log.info("Executed remediation proposal {}: {}", proposalId, result);
        return proposal;
    }

    /**
     * Gets proposals for an incident.
     */
    @Transactional(readOnly = true)
    public List<RemediationProposal> getProposalsForIncident(String incidentId) {
        return proposalRepository.findByIncidentId(incidentId);
    }

    /**
     * Gets all pending proposals.
     */
    @Transactional(readOnly = true)
    public List<RemediationProposal> getPendingProposals() {
        return proposalRepository.findByStatus(ProposalStatus.PENDING);
    }

    private String simulateExecution(String actionType, String parameters) {
        // Simulate execution with a delay
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        return switch (actionType) {
            case "RESTART_MOCK_WORKER" -> "Successfully restarted mock worker (simulated)";
            case "CLEAR_MOCK_CACHE" -> "Successfully cleared mock cache (simulated)";
            case "SCALE_MOCK_SERVICE" -> "Successfully scaled mock service (simulated)";
            default -> "Unknown action: " + actionType;
        };
    }

    private String toJson(Map<String, Object> map) {
        // Simple JSON serialization - in production use Jackson
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (!first) sb.append(",");
            sb.append("\"").append(entry.getKey()).append("\":");
            Object value = entry.getValue();
            if (value instanceof String) {
                sb.append("\"").append(value).append("\"");
            } else if (value instanceof Number || value instanceof Boolean) {
                sb.append(value);
            } else {
                sb.append("\"").append(value.toString()).append("\"");
            }
            first = false;
        }
        sb.append("}");
        return sb.toString();
    }
}