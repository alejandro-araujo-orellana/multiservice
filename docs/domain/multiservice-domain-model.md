# MultiService — Domain Model

> **Status:** Draft v0.3 · **Date:** 2026-12-13
> **Changelog:** v0.3 — MAT-3 revised (found while designing schema v1); JOB-1 clarified. Backend stack: Java 25 + Spring Boot 4.
> **Purpose:** Single source of truth for the business domain (glossary, bounded contexts, use cases, state machines, policies and invariants) before designing the database schema and code.
> **Scope:** v1 = immediate (non-scheduled) home-service requests in Mexico.

---

## 0. Key business decisions (v1)

| # | Topic | Decision |
|---|---|---|
| D1 | Pricing | **Visit fee + on-site quote.** Visit fee = category base fee × technician tier multiplier. The repair price is quoted on site and approved by the client in the app. |
| D2 | Quote approval | Client approves on **their own device** with step-up authentication (biometric / PIN, password as fallback). The accepted quote is stored as an immutable snapshot. |
| D3 | Matching | **Normal:** sequential, 1 offer at a time, 5-min timeout, max 5 attempts. **Urgent:** rounds of 3 parallel offers, 2-min timeout per round, max 3 rounds. |
| D4 | Timing | Immediate requests only. The system calculates an ETA; no booking of future time slots in v1. |
| D5 | Revenue | Technician **monthly subscription of $50 MXN**, charged after approval. Modeled with a `paidThrough` date + 3-day grace period. |
| D6 | Client ↔ technician payments | Paid directly (cash / transfer). The platform **records** amounts but does not process them in v1. |
| D7 | Completion | Technician marks the job completed → **72-hour dispute window** → auto-close. |
| D8 | Technician verification | Manual admin review in v1, behind an `IdentityVerificationProvider` port for future automation. |

---

## 1. Glossary (Ubiquitous Language)

| Term | Definition |
|---|---|
| **User** | A person with an account on the platform. Has one identity and one or more roles. |
| **Client** | Role of a User who requests services. Represented by a `ClientProfile`. |
| **Technician** | Role of a User who performs services. Represented by a `TechnicianProfile`. A User can be both Client and Technician. |
| **Admin** | Role (permission set) of a User who moderates, verifies technicians and resolves disputes. |
| **TechnicianProfile** | A technician's professional data: categories, skill tags, base location, coverage radius, availability, tier and reputation stats. |
| **Category** | A type of work offered on the platform (plumbing, electrical, AC…). Managed by admins. Has a base visit fee. |
| **Skill Tag** | A specific capability inside a category (e.g. "boiler", "water heater"). Used to score matches. |
| **Onboarding** | Process by which a technician submits documents (INE, CURP, CV, optional cédula profesional) and gets approved. |
| **ServiceRequest** | A client's description of a problem (title, description, category, location, urgency) that needs a technician. |
| **Urgent Request** | A ServiceRequest flagged by the client as urgent; matched with parallel offers. |
| **Offer** | A ServiceRequest presented to one specific technician, with an expiration time. |
| **Round** | A batch of offers sent at the same time (1 offer for normal requests, 3 for urgent ones). |
| **Matching** | Process of selecting eligible technicians, ranking them and sending offers. |
| **Eligible Technician** | A technician who can receive an offer right now (see invariant MAT-5). |
| **Ranking Score** | Number between 0 and 1 used to order eligible technicians. |
| **Job** | The work agreed between one client and one technician, created when an offer is accepted. |
| **ETA** | Estimated time of arrival of the technician, calculated by a routing service. |
| **Visit Fee** | Fixed amount the client pays for the technician's visit and diagnosis. Snapshotted when the job is assigned. |
| **Tier** | Technician level (New, Verified, Expert) derived from jobs closed and adjusted rating. Determines the visit fee multiplier. |
| **Quote** | Price and description of the repair, submitted by the technician on site. Immutable once accepted. |
| **Step-up Authentication** | Re-verifying the user's identity (biometric, PIN or password) before a sensitive action. |
| **Visit-only Job** | A job where the client rejected the quote; only the visit fee is owed. |
| **Dispute Window** | Period (72 h) after a job is marked completed during which the client can open a dispute. |
| **Dispute** | A formal complaint about a job, opened by the client and resolved by an admin. |
| **Review** | A rating (1–5) and comment about a closed job. |
| **Adjusted Rating** | Bayesian average rating that avoids over-valuing technicians with few reviews. |
| **Report** | A complaint about a user's behavior (any user can report any user). |
| **Suspension** | Admin action that blocks a user from operating on the platform, with reason and evidence. |
| **Strike** | A penalty recorded when a technician cancels an assigned job. |
| **Subscription** | Technician's monthly payment to the platform. Valid until `paidThrough` (+ grace period). |
| **Cancellation Policy** | Rules that determine the consequences of cancelling a job, based on who cancels and the job's state. |

---

## 2. Bounded Contexts (modules)

| Context | Responsibility | Type |
|---|---|---|
| **Identity & Access** | Accounts, authentication, roles, step-up auth, account deletion | Generic |
| **Moderation** | Reports, suspensions | Supporting |
| **Technician Onboarding** | Documents, verification, approval / rejection | Supporting |
| **Catalog** | Categories, skill tags, base visit fees | Supporting |
| **Matching** | ServiceRequests, offers, ranking, rounds | **Core** |
| **Jobs** | Job lifecycle, quotes, job log, cancellation | **Core** |
| **Billing** | Technician subscriptions, record of job payments | Supporting |
| **Reputation** | Reviews, rating aggregates, tiers | **Core** |
| **Disputes** | Disputes and resolutions | Supporting |
| **Notifications** | Push / email / in-app messages (reacts to events) | Generic |

**Communication rules**
- Modules expose a public application API; no module reads another module's tables.
- Cross-module side effects happen through **domain events** (in-process in v1).

---

## 3. Use Cases

Format: **Actor · Preconditions · Effect · Events · Failures**

### 3.1 Identity & Access

| Use case | Actor | Preconditions | Effect | Failures |
|---|---|---|---|---|
| **RegisterUser** | Visitor | Email not registered | User created with `ClientProfile`. Event `UserRegistered`. | Email taken; invalid data |
| **Login** | User | Account active, not suspended | Issues access token + refresh token | Wrong credentials (rate-limited); suspended |
| **RefreshSession** | User | Valid, non-revoked refresh token | New access token (refresh-token rotation) | Token revoked/expired |
| **Logout** | User | — | Revokes the refresh token | — |
| **RequestPasswordReset** | Visitor | — | Sends a single-use, expiring reset link (same response whether the email exists or not) | — |
| **ResetPassword** | Visitor | Valid reset token | Password changed; all refresh tokens revoked | Token invalid/expired |
| **StepUpAuthenticate** | User | Logged in | Issues a short-lived proof (e.g. 2 min) for a sensitive action | Failed attempts (rate-limited) |
| **RequestAccountDeletion** | User | No active job, open dispute or pending financial item | Account → `PENDING_DELETION`; 30-day recovery period | Active job / open dispute |
| **RecoverAccount** | User | Within 30 days of deletion request | Account → `ACTIVE` | Period expired |
| **PurgeAccount** | System | 30 days passed | Personal data anonymized; financial records kept as legally required | — |
| **GrantRole / RevokeRole** | Admin | — | Adds/removes the Admin role | Cannot revoke own last admin role |

### 3.2 Moderation

| Use case | Actor | Preconditions | Effect | Events |
|---|---|---|---|---|
| **ReportUser** | Any user | Reporter and reported had a job together (v1) | Report created (`OPEN`) with reason and evidence | `UserReported` |
| **ReviewReport** | Admin | Report `OPEN` | Report → `DISMISSED` or `ACTIONED` | — |
| **SuspendUser** | Admin | — | User suspended with reason, evidence and resolution procedure | `UserSuspended` |
| **LiftSuspension** | Admin | User suspended | User reactivated | `SuspensionLifted` |

### 3.3 Technician Onboarding

| Use case | Actor | Preconditions | Effect | Events |
|---|---|---|---|---|
| **BecomeTechnician** | User | No `TechnicianProfile` yet | Profile created in `DRAFT` | — |
| **SubmitOnboardingDocuments** | Technician | Profile `DRAFT` or `REJECTED`; INE, CURP, CV uploaded; ≥1 category | Profile → `SUBMITTED` | `OnboardingSubmitted` |
| **StartVerification** | Admin | `SUBMITTED` | → `UNDER_REVIEW` | — |
| **ApproveTechnician** | Admin | `UNDER_REVIEW` | → `APPROVED`; subscription trial/first charge starts | `TechnicianApproved` |
| **RejectTechnician** | Admin | `UNDER_REVIEW` | → `REJECTED` with reason; may resubmit | `TechnicianRejected` |

### 3.4 Catalog

| Use case | Actor | Effect |
|---|---|---|
| **CreateCategory** | Admin | New category with base visit fee and skill tags |
| **UpdateCategoryBaseFee** | Admin | New base fee applies to **future** jobs only |
| **DeactivateCategory** | Admin | No new requests in this category; existing jobs unaffected |

### 3.5 Matching

#### RequestService
- **Actor:** Client
- **Preconditions:** Client active; category active; location inside a covered area; client has no other request in `SEARCHING`.
- **Effect:** ServiceRequest created in `SEARCHING` with `isUrgent`; visit-fee range for the category shown to the client; first round dispatched.
- **Events:** `ServiceRequestCreated`
- **Failures:** Category inactive; location not covered.

#### DispatchRound (System)
- **Trigger:** `ServiceRequestCreated`, or the previous round ended without acceptance.
- **Effect:** Ranks eligible technicians not offered before; creates 1 offer (normal) or 3 offers (urgent) in `PENDING` with `expiresAt`; notifies technicians.
- **If no candidates or attempt limit reached:** request → `NO_TECHNICIAN_AVAILABLE`; client notified.
- **Events:** `OffersDispatched`, `NoTechnicianAvailable`

#### AcceptOffer
- **Actor:** Technician
- **Preconditions:** Offer `PENDING`, not expired, belongs to the technician; request `SEARCHING`; technician still eligible and has no active job.
- **Effect (single transaction):** request → `MATCHED`; offer → `ACCEPTED`; other pending offers → `WITHDRAWN`; Job created in `ASSIGNED` with visit fee, tier and ETA snapshotted.
- **Events:** `OfferAccepted`, `JobAssigned`
- **Failures:** Already taken → `409 Conflict` (no strike); expired → `410 Gone`; not eligible → `403`.

#### DeclineOffer
- **Actor:** Technician · **Effect:** offer → `DECLINED`; if no pending offers remain in the round, the next round starts.

#### ExpireOffers (System worker)
- **Effect:** offers with `expiresAt <= now()` → `EXPIRED`; next round when the round has no pending offers left.

#### CancelServiceRequest
- **Actor:** Client · **Preconditions:** request `SEARCHING` · **Effect:** request → `CANCELLED`; pending offers → `WITHDRAWN`.

### 3.6 Jobs

| Use case | Actor | Preconditions | Effect | Events |
|---|---|---|---|---|
| **StartTrip** | Technician (assigned) | `ASSIGNED` | → `EN_ROUTE`; live location sharing starts | `TechnicianEnRoute` |
| **ArriveOnSite** | Technician | `EN_ROUTE` | → `ON_SITE` | `TechnicianArrived` |
| **SubmitQuote** | Technician | `ON_SITE` or `IN_PROGRESS` (extra work) | Quote created (`PENDING`); previous pending quote superseded; job → `QUOTE_PENDING` | `QuoteSubmitted` |
| **AcceptQuote** | Client | Job `QUOTE_PENDING`; valid step-up proof | Quote → `ACCEPTED` (immutable snapshot); job → `IN_PROGRESS` | `QuoteAccepted` |
| **RejectQuote** | Client | Job `QUOTE_PENDING` (first quote) | Quote → `REJECTED`; job → `COMPLETED` as visit-only | `QuoteRejected`, `JobCompleted` |
| **AddJobLogEntry** | Technician / Client | Job active | Append-only note/photo added | — |
| **CompleteJob** | Technician | `IN_PROGRESS`; before/after photos (recommended) | → `COMPLETED`; `disputeWindowEndsAt = now + 72h`; final amount calculated | `JobCompleted` |
| **RecordJobPayment** | Technician | `COMPLETED` or `CLOSED` | Payment record (method, amount) stored | `JobPaymentRecorded` |
| **CloseJob** | System | `COMPLETED` and window passed, no dispute | → `CLOSED` | `JobClosed` |
| **CancelJob** | Client or Technician | `ASSIGNED` or `EN_ROUTE` (client also `ON_SITE`) | → `CANCELLED`; consequences per Cancellation Policy; if technician cancels, request → `SEARCHING` | `JobCancelled` |

### 3.7 Billing

| Use case | Actor | Effect | Events |
|---|---|---|---|
| **StartSubscription** | System (on `TechnicianApproved`) | Subscription created; `paidThrough` set (trial or first payment) | `SubscriptionStarted` |
| **RecordSubscriptionPayment** | System (payment webhook) | Idempotent by provider event ID; extends `paidThrough` by one month; status → `ACTIVE` | `SubscriptionRenewed` |
| **EvaluateSubscriptions** | System (daily) | `ACTIVE` → `GRACE_PERIOD` → `INACTIVE` based on dates | `SubscriptionLapsed` |

### 3.8 Reputation

| Use case | Actor | Preconditions | Effect | Events |
|---|---|---|---|---|
| **SubmitReview** | Client (of the job) | Job `CLOSED`; no review yet; within 14 days of closing | Review stored; technician aggregates updated | `ReviewSubmitted` |
| **RecalculateTier** | System (on `JobClosed`, `ReviewSubmitted`) | — | Updates `jobsClosedCount`, rating aggregates and tier | `TechnicianTierChanged` |

### 3.9 Disputes

| Use case | Actor | Preconditions | Effect | Events |
|---|---|---|---|---|
| **OpenDispute** | Client (of the job) | Job `COMPLETED`; before `disputeWindowEndsAt` | Dispute `OPEN` with reason and evidence; job → `DISPUTED` | `DisputeOpened` |
| **AssignDispute** | Admin | `OPEN` | → `UNDER_REVIEW`, admin assigned | — |
| **ResolveDispute** | Admin (assigned) | `UNDER_REVIEW` | → `RESOLVED` with outcome; job → `CLOSED` | `DisputeResolved` |

Dispute outcomes: `NO_ACTION`, `REWORK` (technician returns), `PARTIAL_REFUND`, `FULL_REFUND`, `TECHNICIAN_SANCTIONED`. Refunds are recorded; v1 payments happen outside the platform.

---

## 4. State Machines

### 4.1 TechnicianProfile (onboarding)
```
DRAFT → SUBMITTED → UNDER_REVIEW → APPROVED
                          ↓             ↓
                       REJECTED     SUSPENDED → APPROVED (lifted)
                          ↓
                      SUBMITTED (resubmit)
```

### 4.2 ServiceRequest
| From | To | Trigger |
|---|---|---|
| — | `SEARCHING` | RequestService |
| `SEARCHING` | `MATCHED` | AcceptOffer |
| `SEARCHING` | `NO_TECHNICIAN_AVAILABLE` | Attempt limit reached / no candidates |
| `SEARCHING` | `CANCELLED` | CancelServiceRequest |
| `MATCHED` | `SEARCHING` | Technician cancels the job |

### 4.3 Offer
| From | To | Trigger |
|---|---|---|
| — | `PENDING` | DispatchRound |
| `PENDING` | `ACCEPTED` | AcceptOffer |
| `PENDING` | `DECLINED` | DeclineOffer |
| `PENDING` | `EXPIRED` | ExpireOffers |
| `PENDING` | `WITHDRAWN` | Another offer accepted / request cancelled |

### 4.4 Job
```
ASSIGNED → EN_ROUTE → ON_SITE → QUOTE_PENDING → IN_PROGRESS → COMPLETED → CLOSED
   │          │          │            │    ↑          │             │
   │          │          │            │    └──────────┘ (extra work) │
   │          │          │            └→ COMPLETED (visit-only)      └→ DISPUTED → CLOSED
   └──────────┴──────────┴→ CANCELLED
```

| From | To | Trigger |
|---|---|---|
| `ASSIGNED` | `EN_ROUTE` | StartTrip |
| `EN_ROUTE` | `ON_SITE` | ArriveOnSite |
| `ON_SITE` | `QUOTE_PENDING` | SubmitQuote |
| `QUOTE_PENDING` | `IN_PROGRESS` | AcceptQuote |
| `QUOTE_PENDING` | `COMPLETED` (visit-only) | RejectQuote |
| `IN_PROGRESS` | `QUOTE_PENDING` | SubmitQuote (extra work) |
| `IN_PROGRESS` | `COMPLETED` | CompleteJob |
| `COMPLETED` | `DISPUTED` | OpenDispute |
| `COMPLETED` | `CLOSED` | CloseJob (window passed) |
| `DISPUTED` | `CLOSED` | ResolveDispute |
| `ASSIGNED`, `EN_ROUTE`, `ON_SITE` | `CANCELLED` | CancelJob |

### 4.5 Quote
`PENDING → ACCEPTED | REJECTED | SUPERSEDED`

### 4.6 Subscription
`ACTIVE → GRACE_PERIOD (paidThrough passed) → INACTIVE (grace ended)`; any state → `ACTIVE` on payment.

### 4.7 Dispute
`OPEN → UNDER_REVIEW → RESOLVED`

---

## 5. Policies (rules that may change; kept outside entities)

### 5.1 Visit Fee Policy
```
visitFee = category.baseVisitFee × tierMultiplier
```
| Tier | Condition | Multiplier |
|---|---|---|
| New | < 10 jobs closed | 1.0 |
| Verified | ≥ 10 jobs and adjusted rating ≥ 4.0 | 1.2 |
| Expert | ≥ 50 jobs and adjusted rating ≥ 4.5 | 1.5 |

Fee range shown to the client at request time: `[base × 1.0, base × 1.5]`.

### 5.2 Adjusted Rating
```
adjustedRating = (C × m + ratingSum) / (C + ratingCount)
  m = platform average rating, C = 10 (trust threshold)
```

### 5.3 Matching Policy
| Parameter | Normal | Urgent |
|---|---|---|
| Offers per round | 1 | 3 |
| Offer timeout | 5 min | 2 min |
| Max rounds | 5 | 3 |

### 5.4 Ranking Policy
```
distanceScore = 1 − min(distanceKm, radiusKm) / radiusKm
ratingScore   = (adjustedRating − 1) / 4
matchScore    = overlap(request keywords, technician skill tags) ∈ [0, 1]

score = 0.4·distanceScore + 0.3·matchScore + 0.3·ratingScore + newTechnicianBoost
```
- Category is a hard filter, not a score.
- Weights are configuration and can be tuned (e.g. higher distance weight for urgent requests).

### 5.5 Availability Policy ("online")
A technician is online when **all** hold:
- `isAvailable = true` (manual toggle)
- `lastSeenAt` within the last 60 min (written at most every 5 min)
- Current time (in the technician's time zone) is inside their weekly availability

### 5.6 Cancellation Policy
| Who | Job state | Consequence |
|---|---|---|
| Client | `ASSIGNED` | Free |
| Client | `EN_ROUTE`, `ON_SITE` | Client owes the visit fee |
| Technician | `ASSIGNED`, `EN_ROUTE` | 1 strike; request back to `SEARCHING` |

Strike thresholds (e.g. 3 in 30 days → ranking penalty; 5 → review for suspension) are configuration.

### 5.7 Subscription Policy
- Price: $50 MXN / month. First month free (proposed).
- Charged only after `TechnicianApproved`.
- Grace period: 3 days after `paidThrough`.
- Supports automatic card renewal and manual payment (OXXO / SPEI) through the same `paidThrough` model.

---

## 6. Invariants

### Identity & Access
- **IAM-1** Email is unique among non-purged users.
- **IAM-2** A suspended or `PENDING_DELETION` user cannot log in to operate (except to recover the account).
- **IAM-3** Account deletion is refused while the user has an active job, an open dispute or a pending financial item.
- **IAM-4** At least one admin must always exist.

### Technician Onboarding
- **ONB-1** Only `APPROVED` technicians can receive offers or own jobs.
- **ONB-2** A rejection always has a reason.
- **ONB-3** Identity documents are stored privately (encrypted, never public URLs) and every access is logged.

### Catalog
- **CAT-1** A base visit fee is always > 0.
- **CAT-2** Changing a base fee never changes the fee of an existing job.

### Matching
- **MAT-1** A client has at most one request in `SEARCHING`.
- **MAT-2** Pending offers per request ≤ 1 (normal) or ≤ 3 (urgent).
- **MAT-3** A request has at most one non-cancelled job. *(v0.3: was "at most one ACCEPTED offer, ever", which contradicted re-matching after a technician cancels.)*
- **MAT-4** A technician never receives an offer for the same request twice.
- **MAT-5** An offer is only sent to an eligible technician: `APPROVED`, subscription `ACTIVE` or `GRACE_PERIOD`, online (5.5), no active job, category matches, client location within coverage radius, not suspended.
- **MAT-6** An offer cannot be accepted after `expiresAt`.
- **MAT-7** Losing an accept race never produces a strike.

### Jobs
- **JOB-1** Every job comes from exactly one accepted offer, and an offer produces at most one job.
- **JOB-2** A technician has at most one active job (`ASSIGNED` → `IN_PROGRESS`).
- **JOB-3** Only the assigned technician moves the job forward; only the job's client accepts/rejects quotes or opens disputes.
- **JOB-4** State changes follow the Job state machine only.
- **JOB-5** Visit fee and tier are snapshotted at assignment and never change.
- **JOB-6** A job has at most one `PENDING` quote at a time.
- **JOB-7** An accepted quote is immutable; a change requires a new quote.
- **JOB-8** Accepting a quote requires a valid step-up authentication proof from the client.
- **JOB-9** Final amount = visit fee + sum of accepted quotes (visit fee only for visit-only jobs).
- **JOB-10** The job log is append-only.

### Billing
- **BIL-1** Subscription charging starts only after approval.
- **BIL-2** Each payment-provider event is processed at most once (idempotency).
- **BIL-3** A lapsed subscription never interrupts a job in progress; it only blocks new offers.

### Reputation
- **REP-1** One review per job, only by the job's client.
- **REP-2** Reviews only for `CLOSED` jobs and within 14 days of closing.
- **REP-3** Rating aggregates and tier are derived data and can always be recalculated from jobs and reviews.

### Disputes
- **DIS-1** A dispute can only be opened by the job's client, on a `COMPLETED` job, before `disputeWindowEndsAt`.
- **DIS-2** At most one open dispute per job.
- **DIS-3** Only the assigned admin resolves a dispute, and a resolution always records an outcome.

---

## 7. Domain Events (v1)

`UserRegistered` · `UserReported` · `UserSuspended` · `SuspensionLifted` · `OnboardingSubmitted` · `TechnicianApproved` · `TechnicianRejected` · `ServiceRequestCreated` · `OffersDispatched` · `OfferAccepted` · `NoTechnicianAvailable` · `JobAssigned` · `TechnicianEnRoute` · `TechnicianArrived` · `QuoteSubmitted` · `QuoteAccepted` · `QuoteRejected` · `JobCompleted` · `JobPaymentRecorded` · `JobClosed` · `JobCancelled` · `SubscriptionStarted` · `SubscriptionRenewed` · `SubscriptionLapsed` · `ReviewSubmitted` · `TechnicianTierChanged` · `DisputeOpened` · `DisputeResolved`

---

## 8. Value Objects

`Money` (integer cents + currency MXN) · `GeoPoint` (lat, lng) · `Address` · `Rating` (1–5) · `PhoneNumber` (MX format) · `CURP` (format-validated) · `TimeZone` (IANA) · `WeeklyAvailability` · `CoverageRadius` · `TimeWindow`

---

## 9. Open Questions / Future (v2+)

- **Warranty:** `ClaimWarranty` — technician must return if the repair fails within X days. Separate from disputes.
- **Two-way reviews:** technicians rating clients.
- **Scheduled visits:** booking future time slots.
- **Online payments for jobs:** marketplace split payments (Stripe Connect / Mercado Pago), refunds processed by the platform.
- **Automated identity verification:** KYC provider behind `IdentityVerificationProvider`.
- **Electronic invoicing (CFDI).**
- **Companies with multiple technicians** (multi-tenant part).
- **Automatic category classification** from the request description.
