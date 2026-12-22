package com.example.runbookcopilot.adapters.out.persistence;

import com.example.runbookcopilot.ingestion.RunbookDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for runbook documents.
 */
@Repository
public interface RunbookDocumentRepository extends JpaRepository<RunbookDocument, UUID> {

    Optional<RunbookDocument> findBySourceIdAndDocVersionAndNamespaceAndSection(
        String sourceId, int docVersion, String namespace, String section);

    List<RunbookDocument> findByNamespace(String namespace);

    List<RunbookDocument> findBySourceId(String sourceId);

    @Query("SELECT d FROM RunbookDocument d WHERE d.contentHash = :hash")
    Optional<RunbookDocument> findByContentHash(@Param("hash") String hash);

    boolean existsBySourceIdAndDocVersionAndNamespaceAndSection(
        String sourceId, int docVersion, String namespace, String section);
}