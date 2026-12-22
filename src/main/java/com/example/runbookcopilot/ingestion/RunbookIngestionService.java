package com.example.runbookcopilot.ingestion;

import com.example.runbookcopilot.adapters.out.persistence.RunbookChunkRepository;
import com.example.runbookcopilot.adapters.out.persistence.RunbookDocumentRepository;
import com.example.runbookcopilot.adapters.out.vectorstore.VectorStoreAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.transformers.splitter.TokenTextSplitter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Service for ingesting runbook documents.
 * Handles chunking, embedding generation, and persistence.
 */
@Service
@Transactional
public class RunbookIngestionService {

    private static final Logger log = LoggerFactory.getLogger(RunbookIngestionService.class);

    private final RunbookDocumentRepository documentRepository;
    private final RunbookChunkRepository chunkRepository;
    private final VectorStoreAdapter vectorStoreAdapter;
    private final TokenTextSplitter textSplitter;

    public RunbookIngestionService(RunbookDocumentRepository documentRepository,
                                   RunbookChunkRepository chunkRepository,
                                   VectorStoreAdapter vectorStoreAdapter) {
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
        this.vectorStoreAdapter = vectorStoreAdapter;
        this.textSplitter = new TokenTextSplitter(500, 100, 10); // chunk size, overlap, min chunk size
    }

    /**
     * Ingests all markdown files from the sample data directory.
     */
    public IngestionResult ingestSampleData() {
        Path sampleDir = Paths.get("src/main/resources/sample-data/runbooks");
        if (!Files.exists(sampleDir)) {
            log.warn("Sample data directory not found: {}", sampleDir);
            return new IngestionResult(0, 0, 0, List.of("Sample directory not found"));
        }

        List<String> errors = new ArrayList<>();
        int documentsProcessed = 0;
        int chunksCreated = 0;
        int chunksUpdated = 0;

        try (var stream = Files.walk(sampleDir)) {
            for (Path path : stream.filter(p -> p.toString().endsWith(".md")).toList()) {
                try {
                    var result = ingestFile(path);
                    documentsProcessed++;
                    chunksCreated += result.chunksCreated();
                    chunksUpdated += result.chunksUpdated();
                } catch (Exception e) {
                    log.error("Failed to ingest {}: {}", path, e.getMessage(), e);
                    errors.add(path + ": " + e.getMessage());
                }
            }
        } catch (Exception e) {
            log.error("Error walking sample directory: {}", e.getMessage(), e);
            errors.add("Directory walk error: " + e.getMessage());
        }

        return new IngestionResult(documentsProcessed, chunksCreated, chunksUpdated, errors);
    }

    /**
     * Ingests a single markdown file.
     */
    public IngestionResult ingestFile(Path filePath) {
        String content;
        try {
            content = Files.readString(filePath, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IngestionException("Failed to read file: " + filePath, e);
        }

        // Extract metadata from path/filename
        String relativePath = filePath.toString()
            .replace("src/main/resources/sample-data/runbooks/", "")
            .replace(".md", "");
        String[] parts = relativePath.split("/");
        String namespace = parts.length > 1 ? parts[0] : "default";
        String sourceId = parts[parts.length - 1];
        String section = parts.length > 1 ? parts[parts.length - 1] : "main";

        // Compute content hash
        String contentHash = computeHash(content);

        // Check if document already exists with same hash
        var existingDoc = documentRepository.findByContentHash(contentHash);
        if (existingDoc.isPresent()) {
            var doc = existingDoc.get();
            if (doc.getSourceId().equals(sourceId) && doc.getNamespace().equals(namespace) && doc.getSection().equals(section)) {
                log.debug("Document unchanged, skipping: {}", sourceId);
                return new IngestionResult(0, 0, 0, List.of());
            }
        }

        // Create or update document
        int newVersion = getNextVersion(sourceId, namespace, section);
        RunbookDocument document = new RunbookDocument(sourceId, newVersion, namespace, section, contentHash, content, Instant.now());
        document = documentRepository.save(document);

        // Delete old chunks
        chunkRepository.deleteByDocumentId(document.getId());

        // Split content into chunks
        List<String> chunks = textSplitter.split(content);
        log.debug("Split {} into {} chunks", sourceId, chunks.size());

        int chunksCreated = 0;
        int chunksUpdated = 0;

        for (int i = 0; i < chunks.size(); i++) {
            String chunkContent = chunks.get(i);
            RunbookChunk chunk = new RunbookChunk(document.getId(), sourceId, namespace, section, i, chunkContent);
            chunk = chunkRepository.save(chunk);
            chunksCreated++;

            // Generate embedding asynchronously (in real app, would use async)
            try {
                float[] embedding = vectorStoreAdapter.generateEmbedding(chunkContent);
                chunk.setEmbedding(embedding);
                chunkRepository.save(chunk);
                chunksUpdated++;
            } catch (Exception e) {
                log.warn("Failed to generate embedding for chunk {} of {}: {}", i, sourceId, e.getMessage());
            }
        }

        // Add to vector store
        try {
            List<Document> docs = chunks.stream()
                .map(c -> new Document(c, java.util.Map.of(
                    "sourceId", sourceId,
                    "namespace", namespace,
                    "section", section,
                    "chunkIndex", c.chunkIndex)))
                .toList();
            vectorStoreAdapter.addDocuments(docs);
        } catch (Exception e) {
            log.warn("Failed to add chunks to vector store: {}", e.getMessage());
        }

        return new IngestionResult(1, chunksCreated, chunksUpdated, List.of());
    }

    private int getNextVersion(String sourceId, String namespace, String section) {
        return documentRepository.findBySourceIdAndDocVersionAndNamespaceAndSection(
            sourceId, 1, namespace, section) // dummy call to check existence
            .map(d -> {
                // Find max version for this source/namespace/section
                return documentRepository.findBySourceId(sourceId).stream()
                    .filter(d2 -> d2.getNamespace().equals(namespace) && d2.getSection().equals(section))
                    .mapToInt(RunbookDocument::getDocVersion)
                    .max()
                    .orElse(0) + 1;
            })
            .orElse(1);
    }

    private String computeHash(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new IngestionException("Failed to compute hash", e);
        }
    }

    public record IngestionResult(
        int documentsProcessed,
        int chunksCreated,
        int chunksUpdated,
        List<String> errors
    ) {}

    public static class IngestionException extends RuntimeException {
        public IngestionException(String message) {
            super(message);
        }
        public IngestionException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}