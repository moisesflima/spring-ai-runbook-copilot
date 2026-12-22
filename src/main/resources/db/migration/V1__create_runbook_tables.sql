-- V1__create_runbook_tables.sql
-- Creates the runbook copilot tables

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS vector;

-- Runbook documents table
CREATE TABLE runbook_documents (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    source_id VARCHAR(100) NOT NULL,
    doc_version INTEGER NOT NULL,
    namespace VARCHAR(100) NOT NULL,
    section VARCHAR(200) NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    content TEXT NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ingested_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (source_id, doc_version, namespace, section)
);

CREATE INDEX idx_runbook_source_version ON runbook_documents(source_id, doc_version);
CREATE INDEX idx_runbook_namespace ON runbook_documents(namespace);
CREATE INDEX idx_runbook_updated ON runbook_documents(updated_at);
CREATE INDEX idx_runbook_content_hash ON runbook_documents(content_hash);

-- Runbook chunks table
CREATE TABLE runbook_chunks (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    document_id UUID NOT NULL REFERENCES runbook_documents(id) ON DELETE CASCADE,
    source_id VARCHAR(100) NOT NULL,
    namespace VARCHAR(100) NOT NULL,
    section VARCHAR(200) NOT NULL,
    chunk_index INTEGER NOT NULL,
    content TEXT NOT NULL,
    embedding vector(1536),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (document_id, chunk_index)
);

CREATE INDEX idx_chunk_document ON runbook_chunks(document_id);
CREATE INDEX idx_chunk_namespace ON runbook_chunks(namespace);
CREATE INDEX idx_chunk_source ON runbook_chunks(source_id);
-- Vector similarity index (requires pgvector)
CREATE INDEX idx_chunk_embedding ON runbook_chunks USING hnsw (embedding vector_cosine_ops);

-- Remediation proposals table
CREATE TABLE remediation_proposals (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    incident_id VARCHAR(100) NOT NULL,
    action_type VARCHAR(50) NOT NULL,
    parameters JSONB NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'EXECUTED', 'FAILED')),
    requested_by VARCHAR(100),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at TIMESTAMP WITH TIME ZONE,
    approved_by VARCHAR(100),
    approval_reason VARCHAR(500),
    executed_at TIMESTAMP WITH TIME ZONE,
    execution_result TEXT
);

CREATE INDEX idx_proposal_incident ON remediation_proposals(incident_id);
CREATE INDEX idx_proposal_status ON remediation_proposals(status);
CREATE INDEX idx_proposal_created ON remediation_proposals(created_at);

-- Audit logs table
CREATE TABLE audit_logs (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    action VARCHAR(50) NOT NULL,
    incident_id VARCHAR(100) NOT NULL,
    actor VARCHAR(100) NOT NULL,
    details JSONB NOT NULL,
    timestamp TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_audit_incident ON audit_logs(incident_id);
CREATE INDEX idx_audit_actor ON audit_logs(actor);
CREATE INDEX idx_audit_action ON audit_logs(action);
CREATE INDEX idx_audit_timestamp ON audit_logs(timestamp);

-- Seed demo runbook data
INSERT INTO runbook_documents (source_id, doc_version, namespace, section, content_hash, content, updated_at) VALUES
('high-latency', 1, 'incidents', 'diagnosis',
 'a1b2c3d4e5f6',
 '# High Latency Incident Runbook

 ## Symptoms
 - API response times > 2s (p99)
 - Increased queue depths
 - Timeout errors in downstream services

 ## Diagnosis Steps
 1. Check CPU and memory utilization on application servers
 2. Verify database connection pool saturation
 3. Check for garbage collection pauses
 4. Review recent deployments

 ## Common Causes
 - Database connection pool exhaustion
 - Inefficient queries
 - Downstream service degradation
 - Resource contention

 ## Remediation
 - Scale application horizontally
 - Optimize slow queries
 - Increase connection pool size
 - Restart affected workers',
 '2024-01-15T10:00:00Z'),

('connection-pool-exhaustion', 1, 'incidents', 'diagnosis',
 'b2c3d4e5f6a7',
 '# Connection Pool Exhaustion Runbook

 ## Symptoms
 - "Connection pool exhausted" errors
 - Requests timing out waiting for connections
 - Database showing max connections reached

 ## Diagnosis Steps
 1. Check current connection count vs max pool size
 2. Identify long-running queries holding connections
 3. Check for connection leaks in application code
 3. Verify pool configuration

 ## Common Causes
 - Connection leaks (not returning connections)
 - Long-running transactions
 - Pool size too small for load
 - Database max_connections limit reached

 ## Remediation
 - Restart application to clear leaked connections
 - Increase pool size if resources allow
 - Fix connection leak in code
 - Enable connection timeout',
 '2024-01-15T10:00:00Z'),

('deployment-rollback', 1, 'incidents', 'procedures',
 'c3d4e5f6a7b8',
 '# Deployment Rollback Procedure

 ## When to Rollback
 - Critical bug in production
 - Performance regression
 - Data corruption

 ## Rollback Steps
 1. Identify last known good version
 2. Notify stakeholders
 3. Execute rollback deployment
 4. Verify health checks pass
 5. Monitor for 15 minutes
 6. Communicate status

 ## Pre-requisites
 - Rollback script tested in staging
 - Database migrations are backward compatible
 - Feature flags for quick disable',
 '2024-01-15T10:00:00Z'),

('queue-backlog', 1, 'incidents', 'diagnosis',
 'd4e5f6a7b8c9',
 '# Queue Backlog Incident Runbook

 ## Symptoms
 - Message queue depth growing
 - Increased processing latency
 - Consumer lag alerts

 ## Diagnosis Steps
 1. Check consumer health and count
 2. Identify poison messages
 3. Check for downstream service issues
 4. Verify processing capacity

 ## Common Causes
 - Consumer crashes/restarts
 - Downstream service unavailable
 - Message processing errors
 - Insufficient consumer instances

 ## Remediation
 - Restart consumers
 - Scale consumer horizontally
 - Process dead letter queue
 - Fix processing errors',
 '2024-01-15T10:00:00Z'),

('rollback-checklist', 1, 'incidents', 'procedures',
 'e5f6a7b8c9d0',
 '# Rollback Checklist

 ## Pre-Rollback
 ☐ Identify target version
 ☐ Verify database compatibility
 ☐ Notify on-call and stakeholders
 ☐ Prepare rollback command

 ## During Rollback
 ☐ Execute rollback deployment
 ☐ Monitor deployment progress
 ☐ Run smoke tests

 ## Post-Rollback
 ☐ Verify all health checks pass
 ☐ Monitor error rates for 15 min
 ☐ Confirm user-facing functionality
 ☐ Update incident timeline
 ☐ Schedule post-mortem',
 '2024-01-15T10:00:00Z');