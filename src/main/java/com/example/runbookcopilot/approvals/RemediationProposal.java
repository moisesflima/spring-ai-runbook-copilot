package com.example.runbookcopilot.approvals;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Remediation proposal requiring operator approval.
 */
@Entity
@Table(name = "remediation_proposals", indexes = {
    @Index(name = "idx_proposal_incident", columnList = "incident_id"),
    @Index(name = "idx_proposal_status", columnList = "status"),
    @Index(name = "idx_proposal_created", columnList = "created_at")
})
public class RemediationProposal {

    @Id
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID id;

    @NotBlank
    @Column(name = "incident_id", nullable = false, length = 100)
    private String incidentId;

    @NotBlank
    @Column(name = "action_type", nullable = false, length = 50)
    private String actionType;

    @NotNull
    @Column(name = "parameters", nullable = false, columnDefinition = "jsonb")
    private String parameters;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ProposalStatus status = ProposalStatus.PENDING;

    @Column(name = "requested_by", length = 100)
    private String requestedBy;

    @NotNull
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "approved_by", length = 100)
    private String approvedBy;

    @Column(name = "approval_reason", length = 500)
    private String approvalReason;

    @Column(name = "executed_at")
    private Instant executedAt;

    @Column(name = "execution_result", columnDefinition = "TEXT")
    private String executionResult;

    protected RemediationProposal() {
        // JPA required
    }

    public RemediationProposal(String incidentId, String actionType, String parameters, String requestedBy) {
        this.id = UUID.randomUUID();
        this.incidentId = incidentId;
        this.actionType = actionType;
        this.parameters = parameters;
        this.requestedBy = requestedBy;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getIncidentId() {
        return incidentId;
    }

    public String getActionType() {
        return actionType;
    }

    public String getParameters() {
        return parameters;
    }

    public ProposalStatus getStatus() {
        return status;
    }

    public void setStatus(ProposalStatus status) {
        this.status = status;
    }

    public String getRequestedBy() {
        return requestedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public String getApprovedBy() {
        return approvedBy;
    }

    public String getApprovalReason() {
        return approvalReason;
    }

    public Instant getExecutedAt() {
        return executedAt;
    }

    public String getExecutionResult() {
        return executionResult;
    }

    public void approve(String approvedBy, String reason) {
        this.status = ProposalStatus.APPROVED;
        this.approvedAt = Instant.now();
        this.approvedBy = approvedBy;
        this.approvalReason = reason;
    }

    public void reject(String approvedBy, String reason) {
        this.status = ProposalStatus.REJECTED;
        this.approvedAt = Instant.now();
        this.approvedBy = approvedBy;
        this.approvalReason = reason;
    }

    public void execute(String result) {
        this.status = ProposalStatus.EXECUTED;
        this.executedAt = Instant.now();
        this.executionResult = result;
    }

    public void failExecution(String error) {
        this.status = ProposalStatus.FAILED;
        this.executedAt = Instant.now();
        this.executionResult = "FAILED: " + error;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RemediationProposal that = (RemediationProposal) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "RemediationProposal{" +
               "id=" + id +
               ", incidentId='" + incidentId + '\'' +
               ", actionType='" + actionType + '\'' +
               ", status=" + status +
               '}';
    }
}