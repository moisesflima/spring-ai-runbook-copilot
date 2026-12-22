package com.example.runbookcopilot.adapters.out.persistence;

import com.example.runbookcopilot.approvals.RemediationProposal;
import com.example.runbookcopilot.approvals.ProposalStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for remediation proposals.
 */
@Repository
public interface RemediationProposalRepository extends JpaRepository<RemediationProposal, UUID> {

    List<RemediationProposal> findByIncidentId(String incidentId);

    List<RemediationProposal> findByStatus(ProposalStatus status);

    @Query("SELECT p FROM RemediationProposal p WHERE p.incidentId = :incidentId AND p.status = :status")
    Optional<RemediationProposal> findPendingByIncidentId(@Param("incidentId") String incidentId, @Param("status") ProposalStatus status);
}