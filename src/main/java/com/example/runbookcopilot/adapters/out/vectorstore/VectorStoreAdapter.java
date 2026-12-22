package com.example.runbookcopilot.adapters.out.vectorstore;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Adapter for vector store operations.
 * Abstracts the underlying vector store implementation (pgvector, etc.)
 */
@Component
public class VectorStoreAdapter {

    private static final Logger log = LoggerFactory.getLogger(VectorStoreAdapter.class);

    private final EmbeddingModel embeddingModel;
    private final VectorStore vectorStore;

    public VectorStoreAdapter(EmbeddingModel embeddingModel,
                              @Qualifier("pgvectorVectorStore") VectorStore vectorStore) {
        this.embeddingModel = embeddingModel;
        this.vectorStore = vectorStore;
    }

    /**
     * Generates embedding for a text.
     */
    public float[] generateEmbedding(String text) {
        return embeddingModel.embed(text);
    }

    /**
     * Adds documents to the vector store.
     */
    public void addDocuments(List<Document> documents) {
        if (documents.isEmpty()) {
            return;
        }
        log.debug("Adding {} documents to vector store", documents.size());
        vectorStore.add(documents);
    }

    /**
     * Performs similarity search with namespace filtering.
     */
    public List<Document> similaritySearch(String query, int k, String namespace) {
        log.debug("Similarity search for query: '{}' in namespace: '{}'", query, namespace);

        // Build filter expression for namespace
        Map<String, Object> filter = Map.of("namespace", namespace);

        // Note: Spring AI VectorStore doesn't have a standard filter API yet
        // This is a simplified implementation - in production, use the specific vector store's filter API
        return vectorStore.similaritySearch(query, k, filter);
    }

    /**
     * Performs similarity search without namespace filter.
     */
    public List<Document> similaritySearch(String query, int k) {
        return vectorStore.similaritySearch(query, k);
    }

    /**
     * Deletes documents by source ID.
     */
    public void deleteBySourceId(String sourceId) {
        // Implementation depends on vector store capabilities
        log.warn("Delete by sourceId not fully implemented for: {}", sourceId);
    }
}