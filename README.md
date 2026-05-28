# Compliance & Audit Management System

A backend prototype that reproduces the core domain and API design of an
internal compliance dashboard I built as part of a freelance engagement.

> **What this repository is.**  
> The actual production system is a multi-module, on-premise enterprise
> application. This repo is a clean, self-contained slice of the backend —
> same domain model, same workflow rules, same API contract — built to
> demonstrate the architecture and the business logic to collaborators and
> prospective clients. Think of it as one layer of the cake, not the whole
> bakery.

---

## Background

During the freelance engagement, I worked as the **backend Java engineer** on
a three-person delivery team:

| Role | Responsibility |
|---|---|
| **Me — Backend Engineer** | Spring Boot REST API, domain model, workflow engine, database design, Docker packaging. Also provided technical guidance on API contracts and data shapes to unblock the frontend. |
| **UI/UX Designer** | Wireframes, the audit/review stepper flow, status-badge language, the inline assessment drawer. |
| **Frontend Developer** | React application consuming this API. |

The client needed an internal tool for their compliance team — a structured
way to run periodic audits against their own organisation, track every
control assessment, and enforce a reviewer sign-off before an audit could
be officially closed. Everything runs on-premise behind the company's
existing enterprise API gateway; there is no public internet exposure.

The real system covered more surface area (CAPA register, ticketing,
reporting, organisation management). This prototype covers the two modules
that carry the most interesting backend work: **Policy management** and
the **Audit lifecycle engine**.

---

## What it does

An **Audit** binds an organisation to one or more **Policy Frameworks**
(e.g. *Patch Management Policy*, *Remote Access Policy*). Each policy is
made up of **Control Assessments** — granular questions an auditor must
answer with an observation and a compliance verdict.

The workflow enforces a strict **Maker–Checker** pattern:

```
Auditor answers all controls
        │
        ▼  POST /submit-for-review  (gate: every control must be answered)
   IN_REVIEW
        │
   Reviewer evaluates each control
        │
        ├─ return individual assessment (returnAuditFlag = true)
        │         └── Audit flips back to RETURN → auditor corrects
        │
        └─ POST /close  (gate: every control must be REVIEWED)
              └── CLOSED  (immutable)
```

Key rules enforced in the service layer:

- A `NON_COMPLIANT` verdict **requires** audit findings, a findings
  category, and a risk rating — the API rejects the request otherwise.
- A `COMPLIANT` verdict **wipes** any previously saved findings — no
  stale risk data can follow a cleared control.
- The submit-for-review gate counts unanswered controls and returns a
  structured error with `(total, audited, pending)` so the UI can
  surface a precise tooltip.
- Reviewers can bulk-mark an entire policy section as reviewed in a
  single request.
- A `RETURN` on any individual assessment immediately shifts the whole
  audit back into the auditor's queue.

---

## Tech stack

| Concern | Choice |
|---|---|
| Language / Runtime | Java 17, Spring Boot 3.2 |
| Web | Spring MVC (Tomcat) |
| Persistence | Spring Data JPA + Hibernate 6 + PostgreSQL 16 |
| Schema | `ddl-auto=update` (prototype) |
| Cache | Caffeine (in-process, `policyById`) |
| Validation | Jakarta Bean Validation |
| Auth | Gateway-proxy header interception (no JWT, no Spring Security) |
| Tests | JUnit 5 + Mockito (28 tests) |
| Packaging | Multi-stage Dockerfile + Docker Compose |

---

## Architecture

```
Enterprise API Gateway
  │  (authenticates users, injects X-User-Id / X-User-Role / X-User-Name)
  │
  ▼
GatewayHeaderInterceptor   ←─ parses headers into ThreadLocal<UserContext>
  │
  ▼
Controller  →  Service  →  Repository  →  PostgreSQL
               (rules,       (Spring
               role gates)    Data JPA)
                   │
               Caffeine cache
               (policyById)
```

Authentication is handled entirely by the upstream gateway. The application
never sees credentials — it only reads the signed headers the gateway
injects. A custom `HandlerInterceptor` parses those headers and populates a
request-scoped `UserContext`. Role gates (`ADMIN`, `AUDITOR`, `REVIEWER`)
are checked in the service layer, right next to the business rules they
protect.

Long-text columns (`observation`, `auditFindings`, `returnReason`, etc.) are
mapped with `@Column(columnDefinition = "TEXT")` so PostgreSQL uses TOAST
out-of-line storage, keeping row pages compact. `@Version` fields on `Audit`
and `ControlAssessment` guard against lost-update races between concurrent
auditor edits and reviewer actions.

---

## Project structure

```
src/main/java/com/example/cams/
├── ComplianceAuditApplication.java
├── config/              # WebMvcConfig — interceptor registration
├── security/            # GatewayHeaderInterceptor, UserContext, SecurityContextHolder
├── domain/
│   ├── entity/          # Organization, PolicyFramework, PolicyControl, Audit, ControlAssessment
│   └── enums/           # AuditStatus, AuditType, ComplianceStatus, ReviewStatus, RiskRating
├── repository/          # 5 Spring Data JPA repositories
├── service/             # PolicyService, AuditService, AssessmentService + mappers
├── dto/                 # Request / response records per domain area
├── controller/          # PolicyController, AuditController, AssessmentController
└── exception/           # Domain exceptions + GlobalExceptionHandler
```

---

## Running locally

### Prerequisites

- Docker Desktop (running)

### Start

```bash
docker compose up --build
```

This starts:

| Container | Image | Port |
|---|---|---|
| `cams-db` | `postgres:16-alpine` | `5432` |
| `cams-api` | Built from `Dockerfile` | `8080` |

The API is ready when you see:

```
cams-api | Started ComplianceAuditApplication in X seconds
```

### Stop

```bash
docker compose down          # keep the database volume
docker compose down -v       # also wipe the database
```

### Run tests only (no database needed)

```bash
docker run --rm \
  -v "$(pwd):/work" -w /work \
  -v cams-m2:/root/.m2 \
  maven:3.9-eclipse-temurin-17 \
  mvn -B test
```

Expected output:

```
Tests run: 28, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

---

## Authentication headers

Every request to `/api/v1/**` must carry the three headers the gateway
would normally inject. For local testing, forge them manually:

| Header | Example value | Required |
|---|---|---|
| `X-User-Id` | `1` | Yes |
| `X-User-Role` | `ADMIN` \| `AUDITOR` \| `REVIEWER` | Yes |
| `X-User-Name` | `dileep` | No (logged only) |
| `X-Organization-Id` | `1` | No (defaults to global scope) |

Missing `X-User-Id` or `X-User-Role` → `403 Forbidden`.

---

## API overview

| Method | Path | Role | Summary |
|---|---|---|---|
| `POST` | `/api/v1/policies` | ADMIN | Create policy + controls |
| `GET` | `/api/v1/policies` | any | Paginated list, filter by `framework` |
| `GET` | `/api/v1/policies/{id}` | any | Full policy + controls (cached) |
| `POST` | `/api/v1/audits/user-generated` | ADMIN | Forward-looking audit |
| `POST` | `/api/v1/audits/external` | ADMIN | Retrospective audit |
| `GET` | `/api/v1/audits` | any | Dashboard list — filter `status`, `auditType`, `search` |
| `GET` | `/api/v1/audits/{id}` | any | Detail with `auditCompletion` + `reviewCompletion` |
| `GET` | `/api/v1/audits/{id}/policies/{policyId}/assessments` | any | Control rows for inline drawer |
| `PUT` | `/api/v1/audits/{id}/assessments/{aId}` | AUDITOR | Answer a control |
| `POST` | `/api/v1/audits/{id}/submit-for-review` | AUDITOR | Elevate to review (gate enforced) |
| `PUT` | `/api/v1/audits/{id}/assessments/{aId}/review` | REVIEWER | Mark reviewed / return |
| `POST` | `/api/v1/audits/{id}/assessments/bulk-review` | REVIEWER | Bulk mark reviewed |
| `POST` | `/api/v1/audits/{id}/return` | REVIEWER | Return audit with reason |
| `POST` | `/api/v1/audits/{id}/close` | REVIEWER | Close audit (gate enforced) |

See [`SAMPLE_REQUESTS.md`](SAMPLE_REQUESTS.md) for ready-to-run `curl`
examples covering the happy path, business-rule rejections, and the full
Maker–Checker flow end-to-end.

---

## Error responses

All errors follow a consistent envelope:

```json
{
  "timestamp": "2026-05-28T12:00:00Z",
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Non-compliant assessments require auditFindings, findingsCategory and riskRating",
  "path": "/api/v1/audits/1/assessments/5"
}
```

The submission-gate error additionally carries a `submissionGate` object:

```json
{
  "timestamp": "2026-05-28T12:00:00Z",
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Audit cannot be submitted for review: 18 of 24 controls have been answered. 6 remain.",
  "path": "/api/v1/audits/1/submit-for-review",
  "submissionGate": {
    "total": 24,
    "audited": 18,
    "pending": 6
  }
}
```

---

## Development notes

See [`DEVELOPMENT_NOTES.md`](DEVELOPMENT_NOTES.md) for a full write-up of
architectural decisions, trade-offs, and known gaps (e.g. `ddl-auto=update`
vs Flyway, single-node Caffeine vs Redis, optimistic vs pessimistic locking).

---

## Disclaimer

This repository is a **portfolio prototype**. It demonstrates the domain
model, API design, and workflow engine of a real engagement but is not the
production codebase. The production system is proprietary to the client.
Sensitive data, client branding, and non-public business logic have been
excluded.
