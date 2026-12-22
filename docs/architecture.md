# Architecture Documentation

## C4 Context Diagram

```mermaid
C4Context
title System Context - Spring AI Runbook Copilot

Person(operator, "On-Call Operator", "Asks questions, approves remediations")
Person(admin, "Admin", "Manages runbook ingestion")
System(runbookCopilot, "Runbook Copilot", "RAG-based incident assistant with approval-gated remediation")
System_Ext(llm, "LLM Provider", "OpenAI / Ollama (local)")
System_Ext(vectorDB, "PostgreSQL + pgvector", "Runbook storage + vector embeddings")
System_Ext(monitoring, "Monitoring Stack", "Prometheus + Grafana")

Rel(operator, runbookCopilot, "Asks questions, approves actions", "HTTPS/JSON + JWT")
Rel(admin, runbookCopilot, "Triggers ingestion", "HTTPS/JSON + JWT")
Rel(runbookCopilot, llm, "Generates embeddings & answers", "HTTPS/API")
Rel(runbookCopilot, vectorDB, "Stores/retrieves runbooks", "JDBC + pgvector")
Rel(runbookCopilot, monitoring, "Exports metrics", "Prometheus")
```

## C4 Container Diagram

```mermaid
C4Container
title Container Diagram - Spring AI Runbook Copilot

Container_Boundary(appBoundary, "Runbook Copilot (Monolithic Modular)") {
    Container(webApi, "Web API", "Spring Boot WebMVC", "REST endpoints: /chat, /ingest, /remediation")
    Container(ingestion, "Ingestion Module", "Spring Boot", "Document parsing, chunking, embedding")
    Container(retrieval, "Retrieval Module", "Spring Boot", "Vector similarity search with namespace filter")
    Container(assistant, "Assistant Module", "Spring Boot", "RAG orchestration, citation validation")
    Container(tools, "Tools Module", "Spring Boot", "Read-only incident metrics tool")
    Container(approvals, "Approvals Module", "Spring Boot", "Proposal lifecycle, execution simulation")
    Container(audit, "Audit Module", "Spring Boot", "Immutable audit logging")
    ContainerDb(db, "PostgreSQL + pgvector", "Relational + Vector", "Runbooks, chunks, proposals, audit logs")
    Container(vectorStore, "Vector Store Adapter", "Spring AI", "pgvector integration for embeddings")
}

Container(llm, "LLM Provider", "OpenAI/Ollama", "Chat + Embedding models")
Container(monitoring, "Monitoring", "Prometheus/Grafana", "Metrics, dashboards")

Rel(webApi, ingestion, "Calls", "In-process")
Rel(webApi, retrieval, "Calls", "In-process")
Rel(webApi, assistant, "Calls", "In-process")
Rel(webApi, tools, "Calls", "In-process")
Rel(webApi, approvals, "Calls", "In-process")
Rel(webApi, audit, "Calls", "In-process")
Rel(ingestion, db, "Reads/Writes", "JDBC/JPA")
Rel(ingestion, vectorStore, "Generates embeddings", "In-process")
Rel(retrieval, vectorStore, "Similarity search", "In-process")
Rel(assistant, retrieval, "Retrieves passages", "In-process")
Rel(assistant, tools, "Calls metrics tool", "In-process")
Rel(approvals, db, "Reads/Writes proposals", "JDBC/JPA")
Rel(audit, db, "Writes audit logs", "JDBC/JPA")
Rel(vectorStore, db, "Vector operations", "pgvector SQL")
Rel(vectorStore, llm, "Embedding generation", "HTTPS/API")
Rel(assistant, llm, "Answer generation", "HTTPS/API")
```

## Sequence Diagram: Chat with RAG

```mermaid
sequenceDiagram
    participant Operator
    participant WebAPI
    participant Assistant
    participant Retrieval
    participant VectorStore
    participant LLM

    Operator->>WebAPI: POST /api/chat {question, incidentId}
    WebAPI->>Assistant: answerQuestion(question, incidentId)
    Assistant->>Retrieval: retrieve(question, namespace)
    Retrieval->>VectorStore: similaritySearch(query, topK, namespace)
    VectorStore->>VectorStore: Embed query + cosine similarity
    VectorStore-->>Retrieval: Top-K documents with metadata
    Retrieval-->>Assistant: RetrievalResult(context, citations)
    alt No citations found
        Assistant-->>WebAPI: "No evidence in runbooks"
    else Citations found
        Assistant->>Assistant: Build prompt with context + citations
        Assistant->>LLM: Generate answer (ChatClient)
        LLM-->>Assistant: Answer with citations
        Assistant->>Assistant: Validate citations match retrieved
        Assistant->>Assistant: Determine confidence policy
        Assistant-->>WebAPI: AssistantResponse(answer, citations, policy)
    end
    WebAPI-->>Operator: 200 OK {answer, citations, confidencePolicy}
```

## Sequence Diagram: Remediation Approval Flow

```mermaid
sequenceDiagram
    participant Operator
    participant WebAPI
    participant Approvals
    participant Audit
    participant DB

    Operator->>WebAPI: POST /api/remediation/proposals {incidentId, actionType}
    WebAPI->>Approvals: createProposal(...)
    Approvals->>Approvals: Validate actionType in allowlist
    Approvals->>DB: INSERT proposal (PENDING)
    Approvals->>Audit: logAction(REMEDIATION_PROPOSED)
    Approvals-->>WebAPI: Proposal{id, status=PENDING}
    WebAPI-->>Operator: 200 OK {proposalId}

    Operator->>WebAPI: POST /api/remediation/proposals/{id}/approve {reason}
    WebAPI->>Approvals: approve(proposalId, operator, reason)
    Approvals->>DB: UPDATE proposal SET status=APPROVED, approvedBy, reason
    Approvals->>Audit: logAction(REMEDIATION_APPROVED)
    Approvals-->>WebAPI: Proposal{status=APPROVED}
    WebAPI-->>Operator: 200 OK

    Operator->>WebAPI: POST /api/remediation/proposals/{id}/execute
    WebAPI->>Approvals: execute(proposalId)
    Approvals->>DB: Check status=APPROVED
    Approvals->>Approvals: simulateExecution(actionType)
    Approvals->>DB: UPDATE proposal SET status=EXECUTED, result
    Approvals->>Audit: logAction(REMEDIATION_EXECUTED)
    Approvals-->>WebAPI: Proposal{status=EXECUTED, result}
    WebAPI-->>Operator: 200 OK {result}
```

## Data Flow: Ingestion Pipeline

```mermaid
flowchart TD
    A[Markdown Files<br/>sample-data/runbooks/] --> B[TextReader]
    B --> C[TokenTextSplitter<br/>500 tokens / 100 overlap]
    C --> D[RunbookDocument<br/>Metadata + Content Hash]
    C --> E[RunbookChunk[]<br/>Chunked Content]
    D --> F[PostgreSQL<br/>runbook_documents]
    E --> G[EmbeddingModel<br/>generateEmbedding()]
    G --> H[float[] embedding]
    H --> E
    E --> I[PostgreSQL<br/>runbook_chunks + pgvector]
    E --> J[VectorStoreAdapter<br/>addDocuments()]
    J --> K[pgvector Vector Store]
```

## Key Design Decisions

### 1. Monolithic Modular over Microservices
- Single deployable unit with clear module boundaries
- Modules: ingestion, retrieval, assistant, tools, approvals, audit
- Shared database with separate schemas/tables per module
- Easier local development, testing, deployment for POC

### 2. RAG with Spring AI Abstractions
- `ChatClient` for LLM interaction (provider-agnostic)
- `EmbeddingModel` for embeddings (OpenAI/Ollama)
- `VectorStore` interface with pgvector implementation
- Advisors for retrieval augmentation (future enhancement)

### 3. Namespace-based Multi-tenancy
- Runbooks organized by namespace (e.g., "incidents", "procedures")
- Retrieval filtered by namespace for isolation
- Simple alternative to full multi-tenant architecture

### 4. Citation Validation
- Post-generation check that answer citations match retrieved passages
- Prevents hallucinated citations
- Confidence policy based on citation count/quality

### 5. Approval Gate with Allowlist
- Only predefined actions can be proposed
- State machine: PENDING → APPROVED/REJECTED → EXECUTED/FAILED
- Full audit trail with actor, timestamp, reason

## Observability

### Metrics (Prometheus)
- `http_server_requests_seconds{uri="/api/chat"}` - Chat latency
- `runbook_retrieval_duration_seconds` - Retrieval latency
- `runbook_ingestion_total` - Ingestion job count
- `runbook_proposals_total{status="PENDING|APPROVED|REJECTED"}` - Proposal funnel
- `runbook_confidence_policy_total{policy="HIGH|MEDIUM|LOW|NO_EVIDENCE"}` - Answer quality

### Health Checks
- `/actuator/health` - Liveness (DB, LLM connectivity)
- `/actuator/health/readiness` - Readiness (vector store ready)

### Tracing
- Correlation IDs propagated via MDC
- Spring AI ChatClient spans (if OpenTelemetry configured)

## Security

### Authentication
- JWT-based (demo) / OAuth2/OIDC (production)
- Roles: ADMIN (ingestion), OPERATOR (chat, remediation)

### Authorization
- Method-level `@PreAuthorize` on endpoints
- Namespace isolation via retrieval filter

### Input Validation
- Request DTOs with Jakarta Validation
- Allowlist for remediation actions
- Prompt injection mitigation: strict system prompt, no user input in system message

## Trade-offs Summary

| Decision | Trade-off |
|----------|-----------|
| Monolithic Modular | Simpler ops, but less isolation than microservices |
| Spring AI Abstractions | Provider flexibility, but abstraction leaks possible |
| pgvector | PostgreSQL-native, but less scalable than dedicated vector DBs |
| Namespace filtering | Simple isolation, but no row-level security |
| Approval Gate | Safety, but adds latency to remediation |
| Citation Validation | Reduces hallucinations, but adds processing time |

## Future Evolution
- [ ] Hybrid search (BM25 + vector)
- [ ] Query rewriting for better retrieval
- [ ] Evaluation harness with labeled dataset
- [ ] Streaming responses for better UX
- [ ] Multi-modal runbooks (diagrams, images)
- [ ] Integration with incident management (PagerDuty, etc.)
- [ ] Fine-tuned embedding model for domain
- [ ] Automated runbook updates from post-mortems