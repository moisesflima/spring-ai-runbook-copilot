# ADR 002: Approval Gate for Remediation Actions

## Status
Accepted

## Context
The Runbook Copilot can suggest remediation actions (restart workers, clear caches, scale services). However, **automatic execution is dangerous**:

- LLM may misunderstand context
- Runbook may be outdated
- Action may have unintended side effects
- No human accountability

We need a mechanism to ensure **human-in-the-loop** for any state-changing action.

## Decision
We implement an **approval-gated remediation workflow**:

1. Copilot proposes action → creates `RemediationProposal` (status: PENDING)
2. Operator reviews → approves/rejects with reason
3. Only APPROVED proposals can be executed
4. Execution is simulated (mock) in POC, but would call real APIs in production
5. All steps audited with actor, timestamp, reason

### Allowlisted Actions
Only predefined, safe actions can be proposed:
- `RESTART_MOCK_WORKER` - Restart a worker process
- `CLEAR_MOCK_CACHE` - Clear a cache
- `SCALE_MOCK_SERVICE` - Scale a service horizontally

No arbitrary commands, shell access, or database mutations allowed.

## Consequences

### Positive
- **Safety**: No action executes without human approval
- **Auditability**: Complete trail of who proposed/approved/executed what and why
- **Control**: Easy to add/remove allowed actions via configuration
- **Compliance**: Meets SOC2, PCI-DSS requirements for change control
- **Learning**: Rejected proposals provide feedback for improving suggestions

### Negative
- **Latency**: Human approval adds minutes to remediation
- **Operational burden**: Requires on-call operator availability
- **Not fully autonomous**: Can't auto-remediate known-safe patterns

## Alternative Approaches Considered

### 1. Confidence-based Auto-execution
- Execute automatically if confidence > 95%
- **Rejected**: Confidence scores are unreliable; false positives dangerous

### 2. Time-based Auto-approval
- Auto-approve if no response within 10 minutes
- **Rejected**: Defeats purpose of human review

### 3. Tiered Approval
- Low-risk actions (cache clear) auto-execute, high-risk require approval
- **Considered for future**: Current POC treats all equally for simplicity

### 4. No Approval (Fully Autonomous)
- **Rejected**: Unacceptable risk for production systems

## Implementation Details
- Proposal stored in PostgreSQL with status state machine
- Audit log captures all transitions
- JWT-based authentication with OPERATOR role required
- API endpoints: POST /proposals, POST /proposals/{id}/approve, POST /proposals/{id}/execute
- Mock execution returns simulated success message

## Threat Model
| Threat | Mitigation |
|--------|------------|
| LLM proposes malicious action | Allowlist validation rejects unknown actions |
| Operator auto-approves without review | Audit log captures approval timing; policy can enforce minimum review time |
| Compromised operator account | JWT with short expiry; MFA in production |
| Proposal tampering | Immutable audit log; database constraints |

## References
- [Human-in-the-loop AI - Google Cloud](https://cloud.google.com/architecture/human-in-the-loop-ai)
- [Approval Gates in CI/CD - GitLab](https://docs.gitlab.com/ee/ci/approvals/)
- [NIST AI Risk Management Framework](https://www.nist.gov/itl/ai-risk-management-framework)