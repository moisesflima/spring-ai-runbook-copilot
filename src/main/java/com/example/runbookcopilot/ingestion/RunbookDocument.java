package com.example.runbookcopilot.ingestion;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Runbook document entity for persistence.
 */
@Entity
@Table(name = "runbook_documents", indexes = {
    @Index(name = "idx_runbook_source_version", columnList = "source_id, doc_version"),
    @Index(name = "idx_runbook_namespace", columnList = "namespace"),
    @Index(name = "idx_runbook_updated", columnList = "updated_at")
})
public class RunbookDocument {

    @Id
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID id;

    @NotBlank
    @Column(name = "source_id", nullable = false, length = 100)
    private String sourceId;

    @NotNull
    @Column(name = "doc_version", nullable = false)
    private int docVersion;

    @NotBlank
    @Column(name = "namespace", nullable = false, length = 100)
    private String namespace;

    @NotBlank
    @Column(name = "section", nullable = false, length = 200)
    private String section;

    @NotNull
    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @NotNull
    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @NotNull
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @NotNull
    @Column(name = "ingested_at", nullable = false)
    private Instant ingestedAt;

    protected RunbookDocument() {
        // JPA required
    }

    public RunbookDocument(String sourceId, int docVersion, String namespace,
                           String section, String contentHash, String content,
                           Instant updatedAt) {
        this.id = UUID.randomUUID();
        this.sourceId = sourceId;
        this.docVersion = docVersion;
        this.namespace = namespace;
        this.section = section;
        this.contentHash = contentHash;
        this.content = content;
        this.updatedAt = updatedAt;
        this.ingestedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getSourceId() {
        return sourceId;
    }

    public int getDocVersion() {
        return docVersion;
    }

    public String getNamespace() {
        return namespace;
    }

    public String getSection() {
        return section;
    }

    public String getContentHash() {
        return contentHash;
    }

    public String getContent() {
        return content;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getIngestedAt() {
        return ingestedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RunbookDocument that = (RunbookDocument) o;
        return Objects.equals(sourceId, that.sourceId) &&
               docVersion == that.docVersion &&
               Objects.equals(namespace, that.namespace) &&
               Objects.equals(section, that.section);
    }

    @Override
    public int hashCode() {
        return Objects.hash(sourceId, docVersion, namespace, section);
    }

    @Override
    public String toString() {
        return "RunbookDocument{" +
               "id=" + id +
               ", sourceId='" + sourceId + '\'' +
               ", docVersion=" + docVersion +
               ", namespace='" + namespace + '\'' +
               ", section='" + section + '\'' +
               '}';
    }
}