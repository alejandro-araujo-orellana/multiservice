# Backend Setup Guide: Java + Spring Boot (Senior Approach)

> **Status:** v1 · **Date:** 2026-12-13
> **Goal:** a modular monolith that matches the domain model and schema v1, using the tools most common in enterprise Java teams.

---

## 1. Principles before tools

1. **Modular monolith.** One deployable, ten modules with enforced boundaries (Spring Modulith verifies them in a test).
2. **The domain decides; frameworks serve.** Business rules live in aggregates and policies, not in controllers or SQL scattered around.
3. **The database is the last line of defense.** Invariants that must hold under concurrency are constraints (see `docs/db/schema-v1.md`).
4. **Everything as code, reviewed in PRs:** schema (Flyway), infrastructure (Bicep/Terraform later), pipelines (GitHub Actions), decisions (ADRs).
5. **Boring, standard tools.** Anything a new hire from another Spring shop already knows.

---

## 2. Stack

| Concern | Choice | Notes |
|---|---|---|
| Language | **Java 25** (LTS) | Records, sealed types, pattern matching, virtual threads |
| Framework | **Spring Boot 4.x** (newest GA on start.spring.io; 4.2 at time of writing) | Built on Spring Framework 7 |
| Build | **Maven** (with the Maven Wrapper `./mvnw`) | Still the most common in enterprise; Gradle is fine too, just pick one |
| Web | **Spring Web MVC** + **virtual threads** | Simpler than WebFlux; virtual threads give high concurrency without reactive code |
| Persistence | **Spring Data JPA / Hibernate** + **hibernate-spatial** | Aggregates via JPA; complex reads (ranking) via native SQL |
| Migrations | **Flyway** | SQL-first, `V1__...sql` files in `db/migration`; `ddl-auto=validate` |
| Database | **PostgreSQL 17 + PostGIS** | Same major version locally, in CI and on Azure |
| Modularity | **Spring Modulith** | Boundary verification, module tests, persistent domain events |
| Security | **Spring Security** OAuth2 Resource Server (JWT) | Self-issued JWTs for v1; can move to Entra External ID later |
| Validation | **Jakarta Bean Validation** | On request DTOs only; domain validates itself |
| API docs | **springdoc-openapi** | `/v3/api-docs` + Swagger UI in non-prod |
| Errors | **RFC 9457 Problem Details** (`ProblemDetail`) | One error format for the whole API |
| Mapping | **MapStruct** | Compile-time DTO ↔ domain mapping, no reflection |
| Scheduling | `@Scheduled` + **ShedLock** | Offer expiry, dispute-window closing, subscription evaluation. ShedLock = only one instance runs each job |
| Testing | **JUnit 5, AssertJ, Testcontainers, Spring Modulith test, ArchUnit** | Real PostGIS in tests, never H2 |
| Observability | **Actuator, Micrometer, OpenTelemetry** → Azure Monitor / Application Insights | Health probes, metrics, traces, structured JSON logs |
| Code quality | **Spotless** (formatting), **Error Prone** or **SpotBugs**, **JaCoCo** | Enforced in CI |
| Containers | **Spring Boot Buildpacks** (`spring-boot:build-image`) or **Jib** | No hand-written Dockerfile needed |
| Cloud | **Azure Container Apps**, **Azure Database for PostgreSQL – Flexible Server**, **Blob Storage**, **Key Vault**, **Container Registry** | Managed Identity everywhere (no passwords in config) |

**On Lombok:** many enterprise teams use it; a senior would keep it **out of the domain**. Use Java `record`s for value objects, commands and DTOs, and write aggregate methods by hand. That way an accidental `@Setter` can never bypass an invariant.

---

## 3. Bootstrap (day 1)

### 3.1 Generate the project
On **start.spring.io**: Maven, Java 25, newest Spring Boot 4 GA, group `com.multiservice`, artifact `backend`, packaging Jar.

Dependencies:
- Spring Web
- Spring Data JPA
- PostgreSQL Driver
- Flyway Migration
- Validation
- Spring Security
- OAuth2 Resource Server
- Spring Boot Actuator
- Spring Modulith
- Docker Compose Support
- Testcontainers
- Spring Boot DevTools (optional)

Then add manually in `pom.xml`:
- `org.flywaydb:flyway-database-postgresql` (Flyway's PostgreSQL support module)
- `org.hibernate.orm:hibernate-spatial` (PostGIS types)
- `org.springframework.modulith:spring-modulith-starter-jpa` (persistent event publication registry)
- `org.springdoc:springdoc-openapi-starter-webmvc-ui`
- `org.mapstruct:mapstruct` + annotation processor
- `net.javacrumbs.shedlock:shedlock-spring` + `shedlock-provider-jdbc-template`

Let Spring Boot's BOM manage versions wherever it can; pin only what it doesn't manage, as Maven properties.

### 3.2 Repository layout (monorepo)
```
multiservice/
├── backend/                  # Spring Boot app
├── mobile/                   # React Native (Expo) — later
├── admin-web/                # React admin panel — later
├── infra/                    # Bicep/Terraform — later
├── docs/
│   ├── domain/multiservice-domain-model.md
│   ├── db/schema-v1.md
│   ├── adr/                  # ADR-001, ADR-002, ...
│   └── backend-setup-guide.md
├── .github/workflows/
└── README.md
```

### 3.3 Local environment
`backend/compose.yaml`:
```yaml
services:
  postgres:
    image: postgis/postgis:17-3.5
    environment:
      POSTGRES_DB: multiservice
      POSTGRES_USER: multiservice
      POSTGRES_PASSWORD: local-only-password
    ports:
      - "5432:5432"
```
With **Docker Compose Support**, `./mvnw spring-boot:run` starts this container and wires the datasource automatically. Flyway then applies `V1__initial_schema.sql`.

### 3.4 Configuration
`src/main/resources/application.yaml`:
```yaml
spring:
  application:
    name: multiservice
  threads:
    virtual:
      enabled: true
  jpa:
    open-in-view: false            # never lazy-load in the web layer
    hibernate:
      ddl-auto: validate           # Flyway owns the schema; Hibernate only checks it
    properties:
      hibernate.jdbc.time_zone: UTC
  flyway:
    locations: classpath:db/migration
  mvc:
    problemdetails:
      enabled: true

server:
  shutdown: graceful

management:
  endpoints:
    web:
      exposure:
        include: health, info, prometheus
  endpoint:
    health:
      probes:
        enabled: true             # /actuator/health/liveness and /readiness for Container Apps

multiservice:                     # our own typed config (@ConfigurationProperties)
  matching:
    normal:  { offers-per-round: 1, offer-timeout: 5m, max-rounds: 5 }
    urgent:  { offers-per-round: 3, offer-timeout: 2m, max-rounds: 3 }
    ranking: { distance-weight: 0.4, match-weight: 0.3, rating-weight: 0.3 }
  jobs:
    dispute-window: 72h
  billing:
    grace-period: 3d
```
Profiles: `local` (default), `test`, `prod`. **No secret ever goes in these files.** In `prod`, secrets come from Key Vault via Spring Cloud Azure, and the database uses **passwordless authentication with Managed Identity**.

Bind the `multiservice.*` tree to records:
```java
@ConfigurationProperties("multiservice.matching")
public record MatchingProperties(RoundConfig normal, RoundConfig urgent, RankingWeights ranking) {
    public record RoundConfig(int offersPerRound, Duration offerTimeout, int maxRounds) {}
    public record RankingWeights(double distanceWeight, double matchWeight, double ratingWeight) {}
}
```
This is how the domain doc's **policies** stay configurable without code changes.

---

## 4. Code architecture

### 4.1 Package structure (Spring Modulith conventions)
Each direct sub-package of `com.multiservice` is a **module**. A module's root package is its **public API**; sub-packages are **internal** and other modules can't touch them. Modulith fails a test if they do.

```
com.multiservice
├── MultiServiceApplication.java
├── shared/                         # Money, GeoPoint, ids, base exceptions (open module)
├── identity/
├── moderation/
├── catalog/
├── onboarding/
├── matching/
├── jobs/
│   ├── JobsApi.java                # public: what other modules may call
│   ├── JobCompleted.java           # public: events other modules may listen to
│   ├── JobClosed.java
│   ├── domain/                     # internal: Job, Quote, JobStatus, CancellationPolicy
│   ├── application/                # internal: use cases (CompleteJob, AcceptQuote, ...)
│   ├── infrastructure/             # internal: repositories, native queries, blob adapter
│   └── web/                        # internal: controllers, request/response DTOs
├── billing/
├── reputation/
├── disputes/
└── notifications/
```

**Dependency rule inside a module:** `web → application → domain`. `infrastructure` implements interfaces declared in `domain` or `application`.

Verify boundaries on every build:
```java
class ModularityTest {
    @Test
    void modulesRespectBoundaries() {
        ApplicationModules.of(MultiServiceApplication.class).verify();
    }
}
```

### 4.2 Domain model and JPA (ADR-002 candidate)
Two legitimate options:

| | **A. Pure domain + separate JPA entities** | **B. JPA-annotated aggregates** |
|---|---|---|
| Domain imports | Nothing from JPA | `jakarta.persistence` annotations only |
| Code | Domain class + entity + mapper per aggregate | One class per aggregate |
| Risk | Boilerplate and mapping bugs | JPA concerns leaking into the domain |

**Recommendation: B, with strict rules.** It's what most enterprise Spring teams do, and the annotations are metadata, not behavior:
- Field access, no public setters, a `protected` no-arg constructor only for JPA
- State changes only through intention-revealing methods (`startTrip`, `complete`, ...)
- Value objects as `@Embeddable` records
- No JPA relationships across aggregates: reference other aggregates **by ID** (`UUID technicianId`), never by `@ManyToOne Technician`

Example aggregate:
```java
@Entity
@Table(schema = "jobs", name = "jobs")
public class Job extends AbstractAggregateRoot<Job> {

    @Id private UUID id;
    private UUID serviceRequestId;
    private UUID offerId;
    private UUID clientId;
    private UUID technicianId;

    @Enumerated(EnumType.STRING) private JobStatus status;
    @Enumerated(EnumType.STRING) private JobOutcome outcome;

    @Embedded
    @AttributeOverride(name = "cents", column = @Column(name = "visit_fee_cents"))
    private Money visitFee;                       // JOB-5: no setter, ever

    @Enumerated(EnumType.STRING) @Column(name = "tier_snapshot")
    private Tier tier;

    private Instant completedAt;
    private Instant disputeWindowEndsAt;

    @Version private long version;

    protected Job() {}                            // for JPA only

    public static Job assign(UUID requestId, UUID offerId, UUID clientId, UUID technicianId,
                             Money visitFee, Tier tier) {
        if (clientId.equals(technicianId)) throw new ClientCannotHireThemselves();
        var job = new Job();
        job.id = Ids.newV7();
        job.serviceRequestId = requestId;
        job.offerId = offerId;
        job.clientId = clientId;
        job.technicianId = technicianId;
        job.visitFee = visitFee;
        job.tier = tier;
        job.status = JobStatus.ASSIGNED;
        job.registerEvent(new JobAssigned(job.id, clientId, technicianId));
        return job;
    }

    public void startTrip(UUID actorId) {
        requireTechnician(actorId);               // JOB-3
        transitionTo(JobStatus.EN_ROUTE);         // JOB-4
    }

    public void complete(UUID actorId, Money acceptedQuotesTotal, Instant now, Duration disputeWindow) {
        requireTechnician(actorId);
        transitionTo(JobStatus.COMPLETED);
        this.outcome = JobOutcome.FULL_SERVICE;
        this.completedAt = now;
        this.disputeWindowEndsAt = now.plus(disputeWindow);
        registerEvent(new JobCompleted(id, clientId, technicianId, visitFee.plus(acceptedQuotesTotal)));
    }

    private void requireTechnician(UUID actorId) {
        if (!technicianId.equals(actorId)) throw new NotAssignedTechnician(id, actorId);
    }

    private void transitionTo(JobStatus next) {
        if (!status.canTransitionTo(next)) throw new InvalidJobTransition(status, next);
        this.status = next;
    }
}
```
```java
public enum JobStatus {
    ASSIGNED, EN_ROUTE, ON_SITE, QUOTE_PENDING, IN_PROGRESS, COMPLETED, DISPUTED, CLOSED, CANCELLED;

    private static final Map<JobStatus, Set<JobStatus>> ALLOWED = Map.of(
        ASSIGNED,      Set.of(EN_ROUTE, CANCELLED),
        EN_ROUTE,      Set.of(ON_SITE, CANCELLED),
        ON_SITE,       Set.of(QUOTE_PENDING, CANCELLED),
        QUOTE_PENDING, Set.of(IN_PROGRESS, COMPLETED),
        IN_PROGRESS,   Set.of(QUOTE_PENDING, COMPLETED),
        COMPLETED,     Set.of(DISPUTED, CLOSED),
        DISPUTED,      Set.of(CLOSED),
        CLOSED,        Set.of(),
        CANCELLED,     Set.of());

    public boolean canTransitionTo(JobStatus next) { return ALLOWED.get(this).contains(next); }
}
```
The state machine from the domain doc is now one readable table, and it's trivial to unit-test.

### 4.3 Use cases (application layer)
One class per use case, one public method, `@Transactional` at this layer only:
```java
@Service
class CompleteJob {
    private final JobRepository jobs;
    private final QuoteRepository quotes;
    private final Clock clock;                     // inject a Clock: tests control time
    private final JobsProperties props;

    @Transactional
    public void handle(CompleteJobCommand cmd) {
        Job job = jobs.findById(cmd.jobId()).orElseThrow(() -> new JobNotFound(cmd.jobId()));
        Money quotesTotal = quotes.sumAccepted(cmd.jobId());
        job.complete(cmd.actorId(), quotesTotal, clock.instant(), props.disputeWindow());
        jobs.save(job);                            // events published on save
    }
}
```

### 4.4 The hot path: accepting an offer under concurrency
For urgent requests, three technicians may tap "accept" at the same instant. Claim the request with a **conditional update** in one transaction:
```java
@Modifying
@Query(value = """
    UPDATE matching.service_requests
       SET status = 'MATCHED', version = version + 1, updated_at = now()
     WHERE id = :requestId AND status = 'SEARCHING'
    """, nativeQuery = true)
int claim(UUID requestId);
```
```java
@Transactional
public UUID handle(AcceptOfferCommand cmd) {
    if (requests.claim(cmd.requestId()) == 0) throw new OfferNoLongerAvailable();          // lost the race → 409
    if (offers.accept(cmd.offerId(), cmd.technicianId()) == 0) throw new OfferExpired();  // MAT-6 → 410, rolls back the claim
    offers.withdrawPending(cmd.requestId());
    Job job = Job.assign(...);                     // fee + tier snapshot (JOB-5)
    jobs.save(job);                                // JOB-2 / MAT-3 unique indexes are the safety net
    return job.id();
}
```
Document this as a deliberate exception to "always go through the aggregate": on this path, a single SQL statement is the most reliable lock.

### 4.5 Domain events between modules
- Aggregates register events (`registerEvent`); Spring Data publishes them on `save`.
- Other modules react with `@ApplicationModuleListener`. It runs **after the transaction commits**, in its own transaction, and asynchronously.
- With `spring-modulith-starter-jpa`, every event publication is **stored in the database** until its listener succeeds. If the app crashes mid-way, incomplete publications are retried. This gives you the transactional outbox pattern without building it yourself.
```java
@Component
class ReputationOnJobClosed {
    @ApplicationModuleListener
    void on(JobClosed event) { /* increment jobs_closed_count, recalculate tier */ }
}
```

### 4.6 Errors: one format everywhere
Map domain exceptions and DB constraint violations to RFC 9457 Problem Details in one `@RestControllerAdvice`:

| Exception | HTTP |
|---|---|
| `InvalidJobTransition`, `OfferNoLongerAvailable`, `OptimisticLockingFailureException` | 409 Conflict |
| `OfferExpired` | 410 Gone |
| `NotAssignedTechnician`, `AccessDeniedException` | 403 Forbidden |
| `*NotFound` | 404 |
| `MethodArgumentNotValidException` | 400 with field errors |
| `DataIntegrityViolationException` | 409, translated by **constraint name** (e.g. `jobs_one_active_per_technician` → "You already have an active job") |

This is why every constraint in V1 has a meaningful name.

### 4.7 Security
- **Passwords:** `PasswordEncoderFactories.createDelegatingPasswordEncoder()` (BCrypt by default; the stored prefix lets you migrate to Argon2 later without forcing resets).
- **Tokens:** short-lived access JWT (~15 min) signed with an RSA key from Key Vault; refresh tokens with rotation and reuse detection (`identity.refresh_tokens`).
- **Authorization in two layers:** roles at the endpoint (`@PreAuthorize("hasRole('TECHNICIAN')")`) and ownership in the domain (`job.startTrip(actorId)`). Never trust IDs from the request body for "who am I"; take them from the token.
- **Step-up for quotes:** `POST /api/v1/auth/step-up` returns a proof ID valid for ~2 minutes; `AcceptQuote` consumes it (single use is enforced by the unique `step_up_proof_id`). For biometrics, the phone's secure hardware signs a server challenge; the server never sees a fingerprint.
- **Rate limiting** on login, step-up and password reset (e.g. Bucket4j, or at the gateway).
- **CORS** restricted to the admin web origin; mobile apps don't need CORS.

### 4.8 API conventions
- Base path `/api/v1/...`; resource names plural (`/service-requests`, `/jobs/{id}/quotes`)
- Commands as explicit sub-resources: `POST /jobs/{id}/start-trip`, `POST /jobs/{id}/complete` (clearer than PATCHing a status field)
- Request/response DTOs are records in `web/`; never return entities
- Cursor pagination for lists that grow (offers, job history)
- `Idempotency-Key` header on POSTs that create things (avoids duplicate requests on flaky mobile networks)

### 4.9 Background jobs
| Job | Schedule | Index it uses |
|---|---|---|
| Expire offers & dispatch next round | every 15 s | `offers_pending_expiry_idx` |
| Close jobs after dispute window | every 5 min | `jobs_dispute_window_idx` |
| Evaluate subscriptions | daily | `subscriptions_paid_through_idx` |
| Purge deleted accounts | daily | `users_pending_deletion_idx` |

Each runs with `@Scheduled` + `@SchedulerLock`, so with 3 API replicas only one executes it. If they ever get heavy, move them to Azure Container Apps jobs; the use-case classes don't change.

---

## 5. Testing strategy

| Level | What | Tools | Speed |
|---|---|---|---|
| **Domain unit** | Aggregates, policies, state machines | JUnit + AssertJ, no Spring | ms, the most tests |
| **Persistence** | Repositories, native queries, **constraint behavior** | `@DataJpaTest` + Testcontainers **PostGIS** image | seconds |
| **Module** | One module with its events | `@ApplicationModuleTest`, `Scenario` API | seconds |
| **API** | Controllers, security, error mapping | `@WebMvcTest` / MockMvc | seconds |
| **End-to-end** | Full flow: request → offer → accept → complete → close | `@SpringBootTest` + Testcontainers | slowest, few |
| **Architecture** | Module boundaries, layer rules | Modulith `verify()`, ArchUnit | ms |

Must-have tests from day one:
- Every Job transition, allowed and forbidden (parameterized test over the `ALLOWED` table)
- The concurrent accept race: 3 threads accept 3 offers of the same urgent request → exactly one job
- Each named constraint returns the right HTTP error

**Never use H2 for tests:** it has no PostGIS, partial indexes behave differently, and you'd be testing a database you don't deploy. Use the `postgis/postgis` image with `@ServiceConnection`.

---

## 6. CI/CD (GitHub Actions)

**On every pull request:**
1. `./mvnw verify`: compile, Spotless check, unit + Testcontainers tests, Modulith verification, JaCoCo report
2. Flyway `validate` against a fresh PostGIS container
3. Dependency vulnerability scan (Dependabot / OWASP dependency-check)

**On merge to `main`:**
4. Build the image (`./mvnw spring-boot:build-image`), tag it with the commit SHA, push to Azure Container Registry
5. Deploy to **staging** Container App → smoke test `/actuator/health/readiness`
6. Manual approval → deploy the same image to **production**

Flyway runs at application startup in v1. Because migrations are forward-only and follow **expand → migrate → contract**, the old and new app versions can both run against the new schema during a rolling deployment.

Authenticate GitHub Actions to Azure with **OIDC federated credentials** (no long-lived secrets in GitHub).

---

## 7. Azure target (v1)

| Resource | Purpose |
|---|---|
| Azure Container Apps (environment + app) | Runs the backend; scale 1–3 replicas; liveness/readiness probes |
| Azure Database for PostgreSQL – Flexible Server | PostgreSQL 17; allowlist `POSTGIS` in the `azure.extensions` server parameter before running V1; Entra (Managed Identity) authentication |
| Azure Blob Storage | Private containers: `technician-documents`, `job-photos`, `dispute-evidence`; access via short-lived SAS |
| Azure Key Vault | JWT signing key, payment provider secrets |
| Azure Container Registry | Images |
| Application Insights / Azure Monitor | Logs, metrics, traces (OpenTelemetry) |
| Azure Maps | Routing for ETA (behind a `RoutingService` port) |

Set a **budget alert** before creating anything. Use the smallest SKUs (burstable PostgreSQL, Container Apps consumption plan) until there's real traffic.

---

## 8. Observability checklist
- Structured JSON logs (Spring Boot's built-in structured logging), with `traceId` on every line
- Never log tokens, passwords, CURP or document URLs
- Business metrics with Micrometer: `offers.sent`, `offers.accepted`, `match.time` (request → accept), `jobs.cancelled{by}`, `disputes.opened`
- Alerts: error rate, p95 latency, `NO_TECHNICIAN_AVAILABLE` rate (a business alarm, not only a technical one)

---

## 9. Build order (suggested milestones)

| # | Milestone | Done when |
|---|---|---|
| 0 | Skeleton | App boots locally with Docker Compose, Flyway applies V1, Modulith verify passes, CI green |
| 1 | Identity | Register, login, refresh, logout, roles; Problem Details errors |
| 2 | Catalog + Onboarding | Admin creates categories; technician submits documents; admin approves/rejects |
| 3 | Matching | Request service, eligibility query, ranking, rounds, expiry worker, accept race test |
| 4 | Jobs | Full lifecycle, quotes with step-up, cancellation policy, auto-close |
| 5 | Reputation + Billing | Reviews, tiers, subscription with webhook idempotency |
| 6 | Disputes + Moderation | Admin flows |
| 7 | Azure | Staging + production deployed through the pipeline |

Each milestone ships behind its own PR(s), with ADRs for any decision that changes the domain doc or the schema.
