# Sample Requests

End-to-end `curl` examples covering every endpoint. Run them in order to
walk through the full Maker–Checker lifecycle from a blank database.

All requests assume the API is running on `http://localhost:8080`.  
Replace the numeric IDs with the values returned by earlier calls.

---

## Header reference

Forge the gateway headers for local testing:

```bash
# ADMIN — can create organisations, policies, audits
ADMIN_HEADERS='-H "X-User-Id: 1" -H "X-User-Role: ADMIN" -H "X-User-Name: alice" -H "X-Organization-Id: 1"'

# AUDITOR — can answer controls and submit for review
AUDITOR_HEADERS='-H "X-User-Id: 2" -H "X-User-Role: AUDITOR" -H "X-User-Name: bob" -H "X-Organization-Id: 1"'

# REVIEWER — can review, bulk-review, return and close
REVIEWER_HEADERS='-H "X-User-Id: 3" -H "X-User-Role: REVIEWER" -H "X-User-Name: carol" -H "X-Organization-Id: 1"'
```

---

## 1. Seed an organisation

The organisation record is the root tenant. Create one before anything else.

```bash
curl -s -X POST http://localhost:8080/api/v1/organizations \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 1" \
  -H "X-User-Role: ADMIN" \
  -H "X-Organization-Id: 1" \
  -d '{
    "name": "Acme Corp",
    "description": "Internal compliance team"
  }'
```

> **Note:** The `/organizations` endpoint is a convenience seed route.
> In the production system the organisation master is managed by a
> separate service; for this prototype you can also insert a row directly:
> `INSERT INTO organizations (name) VALUES ('Acme Corp');`

---

## 2. Create a policy framework

Policies are the reusable templates. Controls defined here are copied into
each audit that selects the policy.

```bash
curl -s -X POST http://localhost:8080/api/v1/policies \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 1" \
  -H "X-User-Role: ADMIN" \
  -H "X-Organization-Id: 1" \
  -d '{
    "organizationId": 1,
    "code": "PM",
    "name": "Patch Management Policy",
    "description": "Ensures all systems receive security patches within defined SLA windows.",
    "frameworkCategory": "ISO 27001",
    "controls": [
      {
        "controlCode": "PM.1.1",
        "assessmentQuestion": "Are automated scanning tools utilised to identify missing patches across all in-scope systems?"
      },
      {
        "controlCode": "PM.1.2",
        "assessmentQuestion": "Is there a documented patch prioritisation process that classifies patches by criticality (Critical / High / Medium / Low)?"
      },
      {
        "controlCode": "PM.1.3",
        "assessmentQuestion": "Are critical patches applied within 72 hours of vendor release for production systems?"
      },
      {
        "controlCode": "PM.2.1",
        "assessmentQuestion": "Is there a rollback procedure documented and tested for failed patch deployments?"
      },
      {
        "controlCode": "PM.2.2",
        "assessmentQuestion": "Are patch deployment activities logged with timestamps, applied-by user, and outcome recorded?"
      }
    ]
  }'
```

**Response (201):**

```json
{
  "id": 1,
  "code": "PM",
  "name": "Patch Management Policy",
  "description": "Ensures all systems receive security patches within defined SLA windows.",
  "frameworkCategory": "ISO 27001",
  "organizationId": 1,
  "controls": [
    { "id": 1, "controlCode": "PM.1.1", "assessmentQuestion": "Are automated scanning tools..." },
    { "id": 2, "controlCode": "PM.1.2", "assessmentQuestion": "Is there a documented patch prioritisation..." },
    { "id": 3, "controlCode": "PM.1.3", "assessmentQuestion": "Are critical patches applied within 72 hours..." },
    { "id": 4, "controlCode": "PM.2.1", "assessmentQuestion": "Is there a rollback procedure..." },
    { "id": 5, "controlCode": "PM.2.2", "assessmentQuestion": "Are patch deployment activities logged..." }
  ]
}
```

Create a second policy for a more realistic demo:

```bash
curl -s -X POST http://localhost:8080/api/v1/policies \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 1" \
  -H "X-User-Role: ADMIN" \
  -H "X-Organization-Id: 1" \
  -d '{
    "organizationId": 1,
    "code": "AX",
    "name": "Remote Access Policy",
    "description": "Governs secure remote access to corporate systems.",
    "frameworkCategory": "ISO 27001",
    "controls": [
      {
        "controlCode": "AX.1.1",
        "assessmentQuestion": "Is multi-factor authentication enforced for all remote access sessions?"
      },
      {
        "controlCode": "AX.1.2",
        "assessmentQuestion": "Are VPN configurations reviewed and updated at least annually?"
      },
      {
        "controlCode": "AX.2.1",
        "assessmentQuestion": "Are remote access session logs retained for a minimum of 90 days?"
      }
    ]
  }'
```

---

## 3. List policies

```bash
curl -s "http://localhost:8080/api/v1/policies?page=0&size=10" \
  -H "X-User-Id: 1" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1"
```

Filter by framework category:

```bash
curl -s "http://localhost:8080/api/v1/policies?framework=ISO%2027001&page=0&size=10" \
  -H "X-User-Id: 1" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1"
```

---

## 4. Get a single policy (cached after first call)

```bash
curl -s http://localhost:8080/api/v1/policies/1 \
  -H "X-User-Id: 1" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1"
```

---

## 5. Create a user-generated audit

The audit is created in `IN_PROGRESS` status with ControlAssessment rows
automatically seeded for every control in the selected policies.

```bash
curl -s -X POST http://localhost:8080/api/v1/audits/user-generated \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 1" \
  -H "X-User-Role: ADMIN" \
  -H "X-Organization-Id: 1" \
  -d '{
    "organizationId": 1,
    "name": "Q2 2026 Internal Compliance Audit",
    "scheduledStartDate": "2026-06-01",
    "scheduledEndDate": "2026-06-30",
    "auditorName": "Bob Auditor",
    "reviewerName": "Carol Reviewer",
    "policyIds": [1, 2]
  }'
```

**Response (201):**

```json
{
  "id": 1,
  "name": "Q2 2026 Internal Compliance Audit",
  "type": "USER_GENERATED",
  "status": "IN_PROGRESS",
  "scheduledStartDate": "2026-06-01",
  "scheduledEndDate": "2026-06-30",
  "auditorName": "Bob Auditor",
  "reviewerName": "Carol Reviewer"
}
```

Create an external (retrospective) audit:

```bash
curl -s -X POST http://localhost:8080/api/v1/audits/external \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 1" \
  -H "X-User-Role: ADMIN" \
  -H "X-Organization-Id: 1" \
  -d '{
    "organizationId": 1,
    "name": "2025 External ISO Audit",
    "scheduledStartDate": "2025-11-01",
    "scheduledEndDate": "2025-11-30",
    "auditorName": "External Firm Ltd",
    "reviewerName": "Carol Reviewer",
    "policyIds": [1]
  }'
```

---

## 6. Audit dashboard list

```bash
# All audits for the organisation
curl -s "http://localhost:8080/api/v1/audits?page=0&size=20" \
  -H "X-User-Id: 2" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1"

# Filter by status
curl -s "http://localhost:8080/api/v1/audits?status=IN_PROGRESS&page=0&size=20" \
  -H "X-User-Id: 2" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1"

# Filter by type + free-text search
curl -s "http://localhost:8080/api/v1/audits?auditType=USER_GENERATED&search=Q2&page=0&size=20" \
  -H "X-User-Id: 2" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1"
```

---

## 7. Audit detail with completion counters

```bash
curl -s http://localhost:8080/api/v1/audits/1 \
  -H "X-User-Id: 2" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1"
```

**Response (200):**

```json
{
  "id": 1,
  "name": "Q2 2026 Internal Compliance Audit",
  "type": "USER_GENERATED",
  "status": "IN_PROGRESS",
  "scheduledStartDate": "2026-06-01",
  "scheduledEndDate": "2026-06-30",
  "auditorName": "Bob Auditor",
  "reviewerName": "Carol Reviewer",
  "policies": [ ... ],
  "auditCompletion": { "audited": 0, "total": 8 },
  "reviewCompletion": { "audited": 0, "total": 8 }
}
```

---

## 8. Get assessments for a policy in the audit

This is the call that powers the inline policy drawer in the UI.

```bash
# Policy 1 (Patch Management — 5 controls)
curl -s http://localhost:8080/api/v1/audits/1/policies/1/assessments \
  -H "X-User-Id: 2" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1"
```

**Response (200):**

```json
[
  {
    "id": 1,
    "auditId": 1,
    "policyId": 1,
    "controlCode": "PM.1.1",
    "assessmentQuestion": "Are automated scanning tools utilised...",
    "observation": null,
    "complianceStatus": null,
    "auditFindings": null,
    "findingsCategory": null,
    "riskRating": null,
    "reviewStatus": "PENDING",
    "returnAuditFlag": false,
    "returnReason": null
  }
]
```

---

## 9. Answer a control — COMPLIANT

```bash
curl -s -X PUT http://localhost:8080/api/v1/audits/1/assessments/1 \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 2" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1" \
  -d '{
    "observation": "Reviewed the Nessus scan configuration. Automated scanning runs nightly across all 247 production hosts. Scan coverage is 100%.",
    "complianceStatus": "COMPLIANT"
  }'
```

**Response (200):**

```json
{
  "id": 1,
  "controlCode": "PM.1.1",
  "observation": "Reviewed the Nessus scan configuration...",
  "complianceStatus": "COMPLIANT",
  "auditFindings": null,
  "findingsCategory": null,
  "riskRating": null,
  "reviewStatus": "PENDING"
}
```

> `auditFindings`, `findingsCategory`, and `riskRating` are **wiped to
> null** even if the client sent values — the compliance rule is enforced
> server-side.

---

## 10. Answer a control — NON_COMPLIANT

Non-compliant controls require `auditFindings`, `findingsCategory`, and
`riskRating`. The API rejects the request if any are missing.

```bash
curl -s -X PUT http://localhost:8080/api/v1/audits/1/assessments/2 \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 2" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1" \
  -d '{
    "observation": "Reviewed the patch prioritisation runbook. No formal classification tier exists; patches are applied on a best-effort basis without documented priority levels.",
    "complianceStatus": "NON_COMPLIANT",
    "auditFindings": "No documented patch prioritisation policy exists. Critical and high-severity patches are not consistently differentiated from informational findings.",
    "findingsCategory": "Process Gap",
    "riskRating": "HIGH"
  }'
```

**Response (200):**

```json
{
  "id": 2,
  "controlCode": "PM.1.2",
  "observation": "Reviewed the patch prioritisation runbook...",
  "complianceStatus": "NON_COMPLIANT",
  "auditFindings": "No documented patch prioritisation policy exists...",
  "findingsCategory": "Process Gap",
  "riskRating": "HIGH",
  "reviewStatus": "PENDING"
}
```

---

## 11. NON_COMPLIANT with missing fields — 422 error

```bash
curl -s -X PUT http://localhost:8080/api/v1/audits/1/assessments/3 \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 2" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1" \
  -d '{
    "observation": "Patches are not applied within 72 hours.",
    "complianceStatus": "NON_COMPLIANT"
  }'
```

**Response (422):**

```json
{
  "timestamp": "2026-05-28T12:00:00Z",
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Non-compliant assessments require auditFindings, findingsCategory and riskRating",
  "path": "/api/v1/audits/1/assessments/3"
}
```

---

## 12. Answer all remaining controls

Answer the rest so the audit can be submitted. Replace assessment IDs with
the values returned by the `GET /assessments` call in step 8.

```bash
# PM.1.3 — NON_COMPLIANT
curl -s -X PUT http://localhost:8080/api/v1/audits/1/assessments/3 \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 2" -H "X-User-Role: AUDITOR" -H "X-Organization-Id: 1" \
  -d '{
    "observation": "Sampled 30 patches from the last quarter. 12 of 30 critical patches were applied more than 72 hours after vendor release.",
    "complianceStatus": "NON_COMPLIANT",
    "auditFindings": "40% of critical patches missed the 72-hour SLA in Q1 2026.",
    "findingsCategory": "SLA Breach",
    "riskRating": "HIGH"
  }'

# PM.2.1 — COMPLIANT
curl -s -X PUT http://localhost:8080/api/v1/audits/1/assessments/4 \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 2" -H "X-User-Role: AUDITOR" -H "X-Organization-Id: 1" \
  -d '{
    "observation": "Rollback procedure document (v2.3) reviewed. Last tested in September 2025 with successful outcome recorded.",
    "complianceStatus": "COMPLIANT"
  }'

# PM.2.2 — COMPLIANT
curl -s -X PUT http://localhost:8080/api/v1/audits/1/assessments/5 \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 2" -H "X-User-Role: AUDITOR" -H "X-Organization-Id: 1" \
  -d '{
    "observation": "Patch deployment logs reviewed in ServiceNow. All fields (timestamp, user, outcome) are consistently populated.",
    "complianceStatus": "COMPLIANT"
  }'

# AX.1.1 — COMPLIANT
curl -s -X PUT http://localhost:8080/api/v1/audits/1/assessments/6 \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 2" -H "X-User-Role: AUDITOR" -H "X-Organization-Id: 1" \
  -d '{
    "observation": "MFA is enforced via Okta for all VPN and RDP sessions. Okta policy reviewed; no bypass rules found.",
    "complianceStatus": "COMPLIANT"
  }'

# AX.1.2 — NOT_APPLICABLE
curl -s -X PUT http://localhost:8080/api/v1/audits/1/assessments/7 \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 2" -H "X-User-Role: AUDITOR" -H "X-Organization-Id: 1" \
  -d '{
    "observation": "Organisation migrated to a zero-trust model in 2025; traditional VPN is no longer used.",
    "complianceStatus": "NOT_APPLICABLE"
  }'

# AX.2.1 — COMPLIANT
curl -s -X PUT http://localhost:8080/api/v1/audits/1/assessments/8 \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 2" -H "X-User-Role: AUDITOR" -H "X-Organization-Id: 1" \
  -d '{
    "observation": "Splunk retention policy reviewed. Remote access logs are retained for 180 days, exceeding the 90-day requirement.",
    "complianceStatus": "COMPLIANT"
  }'
```

---

## 13. Submit for review — gate blocked (not all answered yet)

If you attempt to submit before answering every control, the API returns a
structured error explaining the shortfall:

```bash
# Simulate by removing one answer first (reset one assessment):
# Then try to submit:
curl -s -X POST http://localhost:8080/api/v1/audits/1/submit-for-review \
  -H "X-User-Id: 2" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1"
```

**Response (422) when not all controls answered:**

```json
{
  "timestamp": "2026-05-28T12:00:00Z",
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Audit cannot be submitted for review: 7 of 8 controls have been answered. 1 remain.",
  "path": "/api/v1/audits/1/submit-for-review",
  "submissionGate": {
    "total": 8,
    "audited": 7,
    "pending": 1
  }
}
```

---

## 14. Submit for review — success

Once every control has a `complianceStatus`:

```bash
curl -s -X POST http://localhost:8080/api/v1/audits/1/submit-for-review \
  -H "X-User-Id: 2" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1"
```

**Response (200):**

```json
{
  "id": 1,
  "name": "Q2 2026 Internal Compliance Audit",
  "status": "IN_REVIEW",
  ...
}
```

---

## 15. Bulk-review an entire policy section

The reviewer marks all five Patch Management controls as reviewed in a single
request:

```bash
curl -s -X POST http://localhost:8080/api/v1/audits/1/assessments/bulk-review \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 3" \
  -H "X-User-Role: REVIEWER" \
  -H "X-Organization-Id: 1" \
  -d '{
    "assessmentIds": [1, 2, 3, 4, 5]
  }'
```

**Response (200):**

```json
{
  "updated": 5
}
```

---

## 16. Review individual assessment — mark reviewed

```bash
curl -s -X PUT http://localhost:8080/api/v1/audits/1/assessments/6/review \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 3" \
  -H "X-User-Role: REVIEWER" \
  -H "X-Organization-Id: 1" \
  -d '{
    "returnAuditFlag": false
  }'
```

**Response (200):**

```json
{
  "id": 6,
  "controlCode": "AX.1.1",
  "reviewStatus": "REVIEWED",
  "returnAuditFlag": false,
  "returnReason": null
}
```

---

## 17. Review individual assessment — return to auditor

The reviewer finds the observation for `AX.2.1` insufficient and returns it
with a reason. This **immediately flips the entire audit back to `RETURN`**:

```bash
curl -s -X PUT http://localhost:8080/api/v1/audits/1/assessments/8/review \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 3" \
  -H "X-User-Role: REVIEWER" \
  -H "X-Organization-Id: 1" \
  -d '{
    "returnAuditFlag": true,
    "returnReason": "The observation does not include a screenshot or log excerpt from Splunk to evidence the 180-day retention policy. Please attach supporting evidence."
  }'
```

**Response (200):**

```json
{
  "id": 8,
  "controlCode": "AX.2.1",
  "reviewStatus": "PENDING",
  "returnAuditFlag": true,
  "returnReason": "The observation does not include a screenshot or log excerpt..."
}
```

> The parent audit is now in `RETURN` status. The auditor can see the return
> reason and correct the assessment. After correction the auditor re-submits
> (step 14) and the review cycle restarts.

---

## 18. Return flag — missing reason (422 error)

```bash
curl -s -X PUT http://localhost:8080/api/v1/audits/1/assessments/8/review \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 3" \
  -H "X-User-Role: REVIEWER" \
  -H "X-Organization-Id: 1" \
  -d '{
    "returnAuditFlag": true,
    "returnReason": ""
  }'
```

**Response (422):**

```json
{
  "timestamp": "2026-05-28T12:00:00Z",
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Return reason is required when returnAuditFlag is true",
  "path": "/api/v1/audits/1/assessments/8/review"
}
```

---

## 19. Return audit at audit level

A reviewer can also return the whole audit in one step with a consolidated
reason (without targeting a specific assessment):

```bash
curl -s -X POST http://localhost:8080/api/v1/audits/1/return \
  -H "Content-Type: application/json" \
  -H "X-User-Id: 3" \
  -H "X-User-Role: REVIEWER" \
  -H "X-Organization-Id: 1" \
  -d '{
    "reason": "Multiple observations are insufficient. Please revisit PM.1.2 and AX.2.1 findings and provide supporting evidence."
  }'
```

**Response (200):**

```json
{
  "id": 1,
  "status": "RETURN",
  ...
}
```

---

## 20. Close the audit

Once the auditor has corrected and re-submitted, and the reviewer has marked
every assessment as `REVIEWED`:

```bash
curl -s -X POST http://localhost:8080/api/v1/audits/1/close \
  -H "X-User-Id: 3" \
  -H "X-User-Role: REVIEWER" \
  -H "X-Organization-Id: 1"
```

**Response (200):**

```json
{
  "id": 1,
  "name": "Q2 2026 Internal Compliance Audit",
  "status": "CLOSED",
  "scheduledStartDate": "2026-06-01",
  "scheduledEndDate": "2026-06-30",
  "auditorName": "Bob Auditor",
  "reviewerName": "Carol Reviewer"
}
```

Any subsequent mutating request to a `CLOSED` audit returns:

```json
{
  "status": 422,
  "message": "Audit is CLOSED and immutable"
}
```

---

## 21. Role enforcement — wrong role

Attempting a reviewer action with an AUDITOR token:

```bash
curl -s -X POST http://localhost:8080/api/v1/audits/1/close \
  -H "X-User-Id: 2" \
  -H "X-User-Role: AUDITOR" \
  -H "X-Organization-Id: 1"
```

**Response (403):**

```json
{
  "status": 403,
  "error": "Forbidden",
  "message": "Required role: REVIEWER, caller role: AUDITOR",
  "path": "/api/v1/audits/1/close"
}
```

---

## 22. Missing gateway headers

```bash
curl -s http://localhost:8080/api/v1/audits
```

**Response (403):**

```json
{
  "status": 403,
  "error": "Forbidden",
  "message": "Gateway identity headers missing: X-User-Id and X-User-Role are required",
  "path": "/api/v1/audits"
}
```

---

## Quick summary of status codes

| Code | When |
|---|---|
| `200` | Successful read or update |
| `201` | Successful creation |
| `400` | Malformed JSON or bean-validation failure |
| `403` | Missing/invalid gateway headers or wrong role |
| `404` | Resource not found |
| `422` | Business rule violation (conditional fields, submission gate, state checks) |
| `500` | Unexpected error (including optimistic lock conflict) |
