package com.example.runbookcopilot.adapters.out.persistence;

import com.example.runbookcopilot.ingestion.RunbookChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for runbook chunks.
 */
@Repository
public interface RunbookChunkRepository extends JpaRepository<RunbookChunk, UUID> {

    List<RunbookChunk> findByDocumentId(UUID documentId);

    List<RunbookChunk> findByNamespace(String namespace);

    List<RunbookChunk> findBySourceId(String sourceId);

    @Query("DELETE FROM RunbookChunk c WHERE c.documentId = :docId")
    void deleteByDocumentId(@Param("docId") UUID docId);

    @Query("SELECT c FROM RunbookChunk c WHERE c.namespace = :namespace ORDER BY c.sourceId, c.section, c.chunkIndex")
    List<RunbookChunk> findByNamespaceOrdered(@Param("namespace") String namespace);
}