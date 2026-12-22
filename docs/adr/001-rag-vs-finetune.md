# ADR 001: RAG vs Fine-tuning for Runbook Copilot

## Status
Accepted

## Context
We need to provide incident response assistance grounded in organizational runbooks. Two main approaches:

1. **RAG (Retrieval-Augmented Generation)**: Retrieve relevant passages from runbooks, inject as context to LLM
2. **Fine-tuning**: Train a model on runbook corpus to internalize knowledge

## Decision
We chose **RAG** for this POC.

### RAG Approach
- Runbooks chunked and embedded into vector store (pgvector)
- Query embedding retrieves top-K relevant passages
- Passages injected into LLM context with citations
- LLM generates answer grounded in retrieved context

## Consequences

### Positive
- **No training required**: Works with any base model (OpenAI, Ollama, etc.)
- **Always up-to-date**: Runbook changes reflected immediately after re-ingestion
- **Source attribution**: Every answer can cite exact runbook sections
- **Cost-effective**: No GPU training costs, only inference + embedding
- **Auditability**: Clear lineage from answer → retrieved passages → source documents
- **Flexibility**: Easy to swap models, add/remove runbooks

### Negative
- **Context window limits**: Large runbooks may exceed context (mitigated by chunking)
- **Retrieval quality dependent**: Bad retrieval = bad answers (mitigated by hybrid search)
- **Latency**: Two-step process (retrieve + generate) adds ~200-500ms
- **Hallucination risk**: LLM may still hallucinate despite context (mitigated by strict prompting)

## When Fine-tuning Would Be Better
- Need for highly specialized domain language/style
- Very large corpus where retrieval precision is consistently low
- Strict latency requirements (<100ms)
- Model must work offline without vector store

## Implementation Details
- Chunk size: 500 tokens, overlap: 100 tokens
- Embedding model: text-embedding-3-small (1536 dims) or nomic-embed-text
- Top-K retrieval: 5 passages
- Similarity threshold: 0.7 (configurable)
- Citation validation: Post-generation check that citations match retrieved passages

## References
- [RAG vs Fine-tuning - Hugging Face](https://huggingface.co/blog/rag-vs-fine-tuning)
- [Spring AI RAG Documentation](https://docs.spring.io/spring-ai/reference/rag/index.html)
- [Retrieval-Augmented Generation for Knowledge-Intensive NLP Tasks](https://arxiv.org/abs/2005.11401)