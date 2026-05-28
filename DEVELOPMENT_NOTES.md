# Development Notes — Compliance and Audit Management System

This document captures the design decisions, trade-offs, and assumptions that
shaped the backend implementation. It is intended to be read by the next
engineer picking up the codebase.

## 1. Scope

The service is the backend for a continuous compliance platform. It tracks
audits run against an organization, the policy frameworks bound to that
organization, and the individual control assessments inside each policy. The
service exposes a REST API consumed by a web UI; identity is provided by an
upstream gateway, so there is no login/JWT logic here.

## 2. Architectural Style

* **Layered architecture** — Controller → Service → Repository → Entity.
  Chosen for clarity and for matching the team's existing services.
  Vertical slicing was considered but rejected as overkill for the volume of
  endpoints and the small domain.
* **DTOs at the boundary** — entities are never returned directly to clients.
  This keeps JPA-managed graphs out of the JSON layer and lets request and
  response shapes evolve independently of the schema.
* **Stateless services** — every service method derives the caller from the
  per-request security context; no per-instance state.

## 3. Persistence

* **PostgreSQL + Spring Data JPA.** Schema is managed via
  `spring.jpa.hibernate.ddl-auto=update`. A real production deployment would
  prefer Flyway/Liquibase, but the spec deliberately scopes that out.
* **TEXT columns.** Long fields (observation, findings, return reason) use
  `@Column(columnDefinition = "TEXT")` so PostgreSQL offloads them to TOAST
  storage and keeps row pages narrow.
* **Optimistic locking.** `Audit` and `ControlAssessment` carry a `@Version`
  field — both are subject to concurrent edits (auditor vs. reviewer) and a
  lost-update there would silently corrupt state.
* **Batch updates.** Hibernate is configured with `jdbc.batch_size=50` and
  ordered inserts/updates so the bulk-review endpoint can flush in one round
  trip.

## 4. Security

The deployment topology is **gateway-proxied**: an upstream API gateway
authenticates the user, then forwards the request with three signed headers:

* `X-User-Id`
* `X-User-Role`
* `X-User-Name`

There is **no JWT parsing, no login controller, no Spring Security filter
chain config**. A single `HandlerInterceptor` reads the headers, builds a
small `UserContext` object, and stores it in a `ThreadLocal`. Service methods
read from the context to enforce role gates and tenant scoping. The
interceptor clears the thread-local on response — important because Tomcat
re-uses request threads.

Role enforcement is done **in the service layer**, not via Spring Security
annotations, so the rules stay co-located with the business logic they
protect.

## 5. Business Rules (Where They Live)

All non-trivial rules live in the service layer:

| Rule | Service |
| ---- | ------- |
| Compliance-status conditional fields (`NON_COMPLIANT` requires findings/category/risk; `COMPLIANT` wipes them) | `AssessmentService.updateAssessment` |
| Submission gate: every control must be answered before `IN_PROGRESS → IN_REVIEW` | `AuditService.submitForReview` |
| Bulk review batch | `AssessmentService.bulkReview` |
| Return loop: requires non-empty reason; flips audit back to `RETURN` | `AssessmentService.reviewAssessment` + `AuditService.returnAudit` |
| Audit close immutability | `AuditService.closeAudit` |

Controllers stay thin — they validate request shape, delegate, and map
results to DTOs.

## 6. Caching

Caffeine, local single-node, configured via `spring.cache.caffeine.spec`. The
caches in use are:

* `policies` — the paginated policy list (filterable by framework)
* `policyById` — full policy + controls payload
* `policyControls` — control list per policy

These are read-heavy and rarely mutated. Writes through `PolicyService`
evict the relevant entries. Audit data is never cached — it changes on every
keystroke during execution.

## 7. Validation Strategy

* **Bean Validation** (`@NotBlank`, `@NotNull`, `@Size`, custom annotations)
  on request DTOs catches shape errors before the service is invoked.
* **Domain validation** (the conditional findings rule, the submission gate,
  the return-reason check) lives in the service because it depends on
  related entities, not on a single payload field.
* **Global exception handler** (`@RestControllerAdvice`) maps domain
  exceptions to consistent error envelopes.

## 8. Testing

Stage 5 adds focused unit tests around the service layer — the place where
the rules live. The choice not to use Testcontainers is deliberate: the spec
explicitly excludes them, and the rules in question are pure-Java logic over
mock repositories. Repository-level tests would primarily exercise Spring
Data, which is already well-tested upstream.

## 9. Trade-offs and Assumptions

* **No tenant column in the URL.** The current spec scopes everything by the
  organization a user belongs to, surfaced via headers. If multi-tenancy
  becomes explicit (a user spans several orgs), the URL will need to carry
  the org id and the security check needs to widen.
* **`ddl-auto=update`** — fine for the demo; *not* fine for a real
  production rollout. Marked as a known migration target in the README.
* **Role names are strings.** Spec defines three (`ADMIN`, `AUDITOR`,
  `REVIEWER`). They are checked as constants. If the gateway later issues a
  scoped permission set, a small AuthZ helper can replace the constant
  checks without touching call sites.
* **Bulk review** uses an `@Modifying` JPQL update rather than loading and
  saving N entities. Trades a small loss of audit-log fidelity for a large
  win in DB round trips when reviewers confirm a policy at a time.

## 10. Future Work

* Flyway-managed schema migrations.
* Asynchronous notification on status transitions.
* A read-model projection for the dashboard so the `/audits` list does not
  recompute completion counters per request.
* Per-org rate limiting at the gateway layer.
