package com.example.runbookcopilot.ingestion;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Runbook chunk entity for vector storage with embeddings.
 */
@Entity
@Table(name = "runbook_chunks", indexes = {
    @Index(name = "idx_chunk_document", columnList = "document_id"),
    @Index(name = "idx_chunk_namespace", columnList = "namespace"),
    @Index(name = "idx_chunk_source", columnList = "source_id")
})
public class RunbookChunk {

    @Id
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID id;

    @NotNull
    @Column(name = "document_id", nullable = false, columnDefinition = "uuid")
    private UUID documentId;

    @NotBlank
    @Column(name = "source_id", nullable = false, length = 100)
    private String sourceId;

    @NotBlank
    @Column(name = "namespace", nullable = false, length = 100)
    private String namespace;

    @NotBlank
    @Column(name = "section", nullable = false, length = 200)
    private String section;

    @NotNull
    @Column(name = "chunk_index", nullable = false)
    private int chunkIndex;

    @NotNull
    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "embedding", columnDefinition = "vector(1536)")
    private float[] embedding;

    @NotNull
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RunbookChunk() {
        // JPA required
    }

    public RunbookChunk(UUID documentId, String sourceId, String namespace,
                        String section, int chunkIndex, String content) {
        this.id = UUID.randomUUID();
        this.documentId = documentId;
        this.sourceId = sourceId;
        this.namespace = namespace;
        this.section = section;
        this.chunkIndex = chunkIndex;
        this.content = content;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getDocumentId() {
        return documentId;
    }

    public String getSourceId() {
        return sourceId;
    }

    public String getNamespace() {
        return namespace;
    }

    public String getSection() {
        return section;
    }

    public int getChunkIndex() {
        return chunkIndex;
    }

    public String getContent() {
        return content;
    }

    public float[] getEmbedding() {
        return embedding;
    }

    public void setEmbedding(float[] embedding) {
        this.embedding = embedding;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RunbookChunk that = (RunbookChunk) o;
        return Objects.equals(documentId, that.documentId) && chunkIndex == that.chunkIndex;
    }

    @Override
    public int hashCode() {
        return Objects.hash(documentId, chunkIndex);
    }

    @Override
    public String toString() {
        return "RunbookChunk{" +
               "id=" + id +
               ", documentId=" + documentId +
               ", sourceId='" + sourceId + '\'' +
               ", chunkIndex=" + chunkIndex +
               '}';
    }
}