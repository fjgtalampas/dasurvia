# Dasurvia — Independent Software Team Panel Review

**Verdict — Go with conditions for local implementation. Hold for public deployment.**

The plan is comprehensive enough to move toward development. The panel identified **10 remaining gaps**. Three affect the first booking design directly. The story dependencies and completion criteria also need correction before the first implementation handoff. The greatest risks concern concurrent transactions, tenant isolation and how the system behaves when something goes wrong.

Retain the proposed architecture, technology stack, MVP scope and phased delivery strategy.

| Review baseline | Detail |
|---|---|
| Plan | [Dasurvia implementation plan](dasurvia-implementation-plan.md), revision r4, 31 December 2026 |
| Repository revision reviewed | `36c74ed` on `main`. The working tree was clean and one commit ahead of the locally recorded remote branch at review time. |
| Method | Software Team Panel, review mode, simulated roles |
| Status | Owner responses recorded in §10. The r4 plan is unchanged. Implementation, deployment and spending remain unauthorized. |
| Owner decisions | [Decisions and considerations](#10-decisions-and-considerations) |

> **Reading this review** — Sections 1–9 preserve the original panel review of r4. [Section 10](#10-decisions-and-considerations) records the subsequent owner responses and takes precedence over earlier recommendations for the next revision.

## 1. Review coverage

| Material | Coverage |
|---|---|
| Implementation plan | All 17 sections of r4 |
| Original master plan | Historical Git revision `49ce504`, `docs/dasurvia_draft_master_plan.md` |
| Current repository | README, tracked files and Git state |
| Functional requirements | All 18 |
| Business rules and invariants | All 14 rules and 11 invariants |
| Quality requirements and test plan | All 8 NFRs and 11 test categories |
| Implementation roadmap | All 37 stories, including deferred features |
| Architecture and dependencies | Decisions, diagrams, database design and sequencing |
| Greenfield software engineering playbook | Readiness and authorization gates |
| External technical documentation | Targeted verification of consequential technical assumptions |

The review used `projects/jittoku-naifu/software/software-team-panel-prompt.md` and consulted `greenfield-software-engineering-playbook.md` from the same directory in the website checkout.

The repository contained no application implementation or executable test suite at the reviewed revision. This is a design and implementation-readiness review. The experimental results recorded in plan §7.4 were reviewed but were not independently reproduced. The plan reports DDL checks on PostgreSQL 19 through PGlite and race experiments on a simplified PostgreSQL 16.2 table. The full PostgreSQL 18 design still needs to be exercised.

### Simulated panel

| Role | Responsibility |
|---|---|
| Business analyst | Scheduling rules, exceptional cases and clinic workflows |
| Software architect | Architecture, database integrity and concurrency |
| QA lead | Acceptance criteria, test coverage and release readiness |
| Privacy officer | Tenant isolation, access control and data lifecycle |
| Release engineer | Deployment, rollback, recovery and operational readiness |
| Skeptic | Scope, feasibility, unnecessary complexity and portfolio value |

These are simulated perspectives. Their agreement does not constitute independent empirical evidence.

## 2. Ranked findings

**Source-confirmed** means the condition appears in the plan. **Inferred** means the risk follows from the design and needs implementation testing. The impacts below are possible outcomes. Section references in the findings refer to the r4 plan.

| # | Finding | Raised by | Evidence | Potential impact | Suggested action | Priority |
|---|---|---|---|---|---|---|
| 1 | Concurrent request retries are incompletely handled | Architect, QA | Source-confirmed, §§7.3–7.5 | Successful bookings reported as failures | Define atomic request-key handling and replay behavior | **Now** |
| 2 | Tenant isolation has unresolved access paths | Privacy, Architect | Source-confirmed, §§7.1, 9.2 | Cross-clinic data exposure or incorrect access | Complete the tenant-context and membership design | **Now** |
| 3 | Appointment time boundaries are underspecified | Analyst, QA | Source-confirmed, §§5.2, 6.4 | Incorrect availability and inconsistent appointment states | Establish explicit time and date rules | **Now** |
| 4 | Administrative changes can race against bookings | Architect, Analyst | Inferred, §10.3 | Bookings against unavailable resources | Define transaction rules for administrative changes | **Next** |
| 5 | Room eligibility and assignment remain ambiguous | Analyst, Architect | Source-confirmed, US-011 | Operationally invalid appointments | Define resource eligibility and allocation rules | **Next** |
| 6 | Staff onboarding and account recovery are incomplete | Privacy, QA | Source-confirmed, US-012–013 | Unusable clinics or inappropriate access | Define invitation, activation and recovery lifecycle | **Next** |
| 7 | Session expiry and browser state may expose information | Privacy, QA | Inferred, US-002 | Previous user's information remains visible | Define browser-state isolation and cleanup | **Next** |
| 8 | Deployment safety arrives after the first deployment | Release engineer | Source-confirmed, US-003, US-017 | Failed releases cannot safely roll back | Bring minimum deployment safeguards into US-003 | **Now for cloud** |
| 9 | Demo deletion and recovery can contradict each other | Privacy, Release | Inferred, US-016, US-019 | Expired clinics or revoked access reappear | Define cleanup and post-restore reconciliation | **Now for public demo** |
| 10 | Story dependencies do not fully enforce approved sequencing | QA, Skeptic | Source-confirmed, §§10.4, 14 | Premature releases or incomplete milestones | Correct dependencies and introduce milestone gates | **Now** |

## 3. Detailed findings and recommendations

### 01. Concurrent retries need stronger guarantees

**Affected sections** — INV-06, §§7.3–7.5, US-001.

The current sequence checks whether a request key exists **before** locking the practitioner and client. Two identical requests can arrive simultaneously.

| Step | Request A | Request B |
|---|---|---|
| 1 | Checks request key. Missing. | Checks request key. Missing. |
| 2 | Acquires resource locks. | Waits for locks. |
| 3 | Creates appointment and commits. | Acquires locks. |
| 4 | Returns success. | Attempts the same insertion. |

The second request can encounter a uniqueness or booking-conflict error even though its original operation succeeded.

PostgreSQL distinguishes unique violations (`23505`) from exclusion violations (`23P01`). Both require deliberate handling in this flow. See [PostgreSQL error codes](https://www.postgresql.org/docs/18/errcodes-appendix.html).

**Recommended additions**

- Atomically claim the request key or recheck it after acquiring the appropriate locks. Handle a concurrent key collision even when the requests lock different resources.
- Associate each key with the original request's normalized contents and authorized scope.
- Return the existing appointment for identical authorized retries.
- Reject reuse of the same key with different booking details.
- Define behavior when the original appointment has subsequently moved or been cancelled. A retry must never recreate it.

**Additional acceptance criteria**

| Scenario | Expected result |
|---|---|
| 20 simultaneous requests with different keys for one slot | One booking, 19 conflicts |
| 20 simultaneous identical requests with the same key | One booking, all callers receive its identity |
| Same key with different appointment details | Explicit key-reuse error |
| Connection lost after commit | Retry retrieves the existing appointment |
| Original transaction rolls back | A legitimate retry can succeed |

Every successful creation must produce exactly one booking audit event. A replay adds none.

**Recommendation** — Resolve before US-001. Keep the existing exclusion constraints.

### 02. Tenant isolation needs an explicit transaction lifecycle

**Affected sections** — INV-01, INV-10, DEC-03, §7.4, US-002.

The isolation model is a strong foundation. Three ambiguities remain.

#### A. Resolving the clinic before tenant context exists

The application needs to translate an organization slug into an organization ID before setting the database's tenant context. The organization table itself falls under the tenant isolation rules.

Define a narrowly scoped way to resolve the authenticated user's permitted clinics, including their IDs and slugs, without exposing a global clinic directory.

#### B. Membership policies

US-002 introduces a second read-only policy allowing users to retrieve their own memberships.

PostgreSQL combines applicable permissive policies using `OR` by default. The exact conditions of the additional policy matter. See [PostgreSQL CREATE POLICY](https://www.postgresql.org/docs/18/sql-createpolicy.html).

Distinguish membership discovery from ordinary clinic-scoped queries. Test both modes with users who belong to several clinics.

#### C. Reused database connections

The plan recognizes transaction-scoped settings. Make their lifecycle explicit.

```text
Authenticate user
        ↓
Resolve permitted clinic through scoped membership discovery
        ↓
Begin business transaction
        ↓
Set transaction-local user and clinic context
        ↓
Validate active membership and permission
        ↓
Execute business operation
        ↓
Commit or roll back
        ↓
Return connection to pool
```

PostgreSQL documents that transaction-local settings end on commit or rollback. See [PostgreSQL SET](https://www.postgresql.org/docs/18/sql-set.html).

**Additional acceptance criteria**

- Reuse the same physical database connection across two clinics.
- Repeat after successful commits, failed transactions and rollbacks.
- Test a person who belongs to both clinics.
- Test a removed membership during an active session.
- Verify background jobs and operator commands have separately defined permissions.
- Verify missing tenant context denies access to clinic data.

**Recommendation** — Establish the database context contract during US-001 and complete authenticated discovery in US-002.

### 03. Scheduling needs explicit time-boundary rules

**Affected sections** — BR-01–09, BR-13, §6.4, US-001, US-005–007.

**Owner update** — D2 replaces the proposed start-time intervals below. D3 leaves separate actual-time tracking optional, and D5 specifies early check-in and manual no-show handling. See [§10](#10-decisions-and-considerations).

The existing rules accommodate variable visit lengths, walk-ins and outside-hours bookings. Several combinations still lack an unambiguous outcome.

| Scenario | Recommended MVP behavior |
|---|---|
| Appointment starts at 11:30 PM and lasts 90 minutes | Reject cross-midnight visits initially |
| Booking at 9:07 AM | Require five-minute start increments for manual entry |
| Suggested appointments | Retain the existing 15-minute interval |
| Staff enter an earlier appointment today | Allow under BR-05 and record the actual creation time |
| Staff attempt to check in several hours early | Apply an explicit early-check-in rule |
| Staff mark a no-show immediately after the start | Define whether a grace period applies |
| A checked-in appointment remains unfinished overnight | Display it as unresolved for staff review |
| Appointment extends beyond closing time | Require an additional outside-hours confirmation |
| Branch changes time zone | Preserve existing appointment instants and define display behavior |
| Booking exactly 12 months ahead | Define the inclusive boundary using the branch's calendar |

**Scheduled versus actual visit time**

An appointment scheduled for 9:00–10:00 may begin at 9:20 and finish at 10:15. The current model does not explicitly distinguish those events.

Retain the scheduled interval and record actual check-in and completion timestamps separately. Do not automatically shift subsequent appointments.

**Recommendation** — Resolve the date boundary, permitted start times and timestamp semantics before US-001. Finalize the remaining status rules before US-006.

### 04. Administrative changes can race against bookings

**Affected sections** — BR-10, BR-11, US-009, US-010, US-011.

The plan handles simultaneous booking attempts carefully. The same protection needs to extend to administrative changes.

1. An administrator checks whether Ana has future appointments.
2. The front desk books Ana for tomorrow.
3. The administrator deactivates Ana based on the earlier check.

Both operations could succeed unless they participate in a coordinated transaction strategy.

Equivalent cases include a service becoming inactive during booking, a practitioner losing eligibility for a service, a room becoming unavailable during assignment, a branch closing while an appointment is submitted, and a practitioner being reassigned between branches.

**Recommended rule**

> Booking, rescheduling and administrative changes must validate the relevant resource state within coordinated transactions. The final database state must satisfy the same rules regardless of which request arrives first.

Define a consistent locking order across affected operations and revalidate eligibility after obtaining locks. PostgreSQL recommends consistent lock ordering to reduce deadlock risks. See [PostgreSQL explicit locking](https://www.postgresql.org/docs/18/explicit-locking.html).

Distinguish deactivation from schedule changes. Existing appointments may survive changed hours under BR-11, but staff must reliably see every affected appointment.

### 05. Room and cubicle eligibility needs clarification

**Affected sections** — BR-14, INV-04, US-011.

The current model establishes exclusive occupancy. It leaves open whether every available room is appropriate for every service.

Consider this hypothetical clinic.

| Resource | Capacity | Suitable service |
|---|---:|---|
| Consultation room | 1 | Assessment |
| Treatment bed | 1 | Physical therapy |
| Massage cubicle | 1 | Massage |

An available consultation room should not necessarily satisfy a treatment-bed requirement.

**Decisions to add**

- Whether services require particular resource types.
- Whether practitioners have resource restrictions.
- Whether an appointment may use only resources belonging to its branch.
- What happens when a booking moves to another practitioner or branch.
- Whether automatic allocation retries another eligible room when the first becomes unavailable.
- What happens to future bookings when an existing service starts requiring a room.

Use a simple eligibility model supporting **zero or one eligible resource per appointment** for the MVP. Multiple simultaneous resources, equipment inventory and hierarchical room booking can remain deferred.

### 06. Staff onboarding and account recovery have a contradiction

**Affected sections** — INV-08, US-012, US-013.

INV-08 states that every clinic always has an active administrator. US-013 creates a clinic and prints an invitation for its first administrator. Until that invitation is accepted, the clinic has no active administrator.

**Recommended clinic lifecycle**

```text
PENDING_SETUP
      │
      ├── First administrator accepts → ACTIVE
      │
      └── Invitation expires → Await replacement or cleanup

ACTIVE → SUSPENDED → ACTIVE
```

Revise INV-08 to apply to active clinics.

**Additional requirements**

- Expired first-administrator invitations.
- Invitation cancellation and reissuance.
- Two simultaneous attempts to accept the same invitation.
- Verification that the intended recipient receives the role.
- Demoting the last administrator.
- An administrator losing access to their identity-provider account.
- Removing staff who still have future practitioner bookings.
- Recovering access without granting the operator unrestricted client access.

Keep authentication recovery with the identity provider wherever possible. The application still needs a documented membership recovery procedure.

### 07. Preserving a form after session expiry requires privacy rules

**Affected sections** — US-002, DEC-06, §13.1.

US-002 promises that an expired session will preserve an unfinished form. At a shared front desk this can conflict with confidentiality.

1. Staff member A registers a client.
2. Their session expires.
3. Staff member B signs in on the same computer.
4. The previous form remains populated.

A similar issue can occur with cached day views, browser history, multiple tabs and client-side query caches.

OWASP recommends removing sensitive browser state when a session ends and preventing inappropriate caching. See the [OWASP Session Management Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html).

**Recommended policy**

- Restore an unfinished form only after confirming the same user and clinic.
- Clear sensitive state upon explicit sign-out or account change.
- Include clinic and user scope in client-side cache keys.
- Prevent sensitive API responses from being retained improperly.
- Synchronize sign-out across open tabs.
- Test browser back navigation after sign-out.

This preserves the front desk's workflow while protecting other users of the device.

### 08. Minimum deployment safety should begin with US-003

**Affected sections** — §8.4, US-003, US-011, US-017–019.

The plan introduces several protections after the first online deployment.

| Capability | Currently introduced | Recommended introduction |
|---|---|---|
| Deployment smoke tests | US-003 | Keep |
| Application rollback | US-003 | Keep |
| Failed migration runbook | US-011 | **US-003** |
| Previous application compatibility test | US-017 | **US-003** |
| Basic backup and recovery verification | US-019 | **US-003, minimum check** |
| Comprehensive restore drill | US-019 | Keep |
| Signed artifact promotion | US-017 | Keep |
| Full monitoring dashboards | US-018 | Keep |

A practical example is introducing mandatory room assignment in US-011. An older application revision may still create appointments without specifying rooms. Rolling back to that revision could violate the new business rule even if the database remains technically compatible.

**Recommended deployment rule**

> Every deployed schema or business-rule change must define whether the previous application version can continue reading and writing valid data.

Also address the following cases.

- Two successful merges deploying out of order.
- Concurrent migration jobs.
- Interrupted deployments.
- Verification that the candidate revision receives smoke-test traffic.
- Rebuilding the cloud environment without accidentally losing the ability to restore its database.

The complete Phase 4 reliability showcase can remain after Phase 3. These minimum protections belong with the first live deployment.

### 09. Demo expiry, deletion and recovery must work together

**Affected sections** — US-016, US-019, §13.1.

US-016 promises that temporary clinics disappear after 24 hours. There are three implementation gaps.

#### Scheduled deletion

The application can scale to zero, so an in-process cleanup task may not run on time. A scheduled Azure Container Apps Job is a suitable option that does not require introducing a message broker. See [Azure Container Apps Jobs](https://learn.microsoft.com/en-us/azure/container-apps/jobs).

#### Immediate expiry

An expired clinic should become inaccessible even if the physical cleanup process is delayed.

#### Restored data

A database restore could reintroduce expired demo clinics, previously revoked memberships, old sign-in sessions and previously consumed invitation links.

Azure's restoration process also requires attention to the replacement server's configuration and application connection settings. See [Azure PostgreSQL backup and restore](https://learn.microsoft.com/en-us/azure/postgresql/backup-restore/concepts-backup-restore).

**Recommended additions**

- Enforce expiry during authorization.
- Run a separately scheduled, repeatable cleanup process.
- Define deletion permissions for protected audit records.
- Invalidate restored sessions and reconcile invitations, memberships and expired clinics before reopening access.
- Prefer generated client identities and sample contact details in the public demo.

A banner asking visitors to avoid real information is useful, but it cannot guarantee that visitors will comply.

### 10. Story dependencies need correction

**Affected sections** — §§10.4, 14, 17.

The static review found that all 18 functional requirements have corresponding stories. The dependency structure has no circular dependency among the 23 detailed stories. However, the current diagram permits this path.

```text
US-001 → US-006 → US-008 → SPK-01 → US-003
```

This path skips US-002 (authentication), US-004 (client registration), US-005 (availability) and US-007 (moving and cancelling). It permits going online before the approved happy path is complete.

US-008 also requires a practitioner-to-member relationship, although its documented dependency excludes the story that creates memberships.

**Recommended dependency corrections**

| Story | Additional prerequisite |
|---|---|
| US-008 | US-002 |
| US-003 | Completed M2, SPK-01 and spending approval |
| US-016 | US-002 and the required demo workflow stories |
| US-017–019 | Completed M2 for local work |
| REL-001 | All required MVP stories and applicable release checks |

**Revised milestone structure**

```text
US-001 → US-002
             │
             ▼
        US-004–008
             │
             ▼
       M2: Happy path
             │
      ┌──────┴────────┐
      ▼               ▼
  Budget approved   No budget
      │               │
   SPK-01             │
      │               │
   US-003             │
      └──────┬────────┘
             ▼
        US-009–016
             │
             ▼
        M3 / REL-001
             │
             ▼
        US-017–020
```

US-003 can still be revisited after Phase 3 if spending is approved later. Opening the demo to visitors requires the live deployment.

There is another delivery inconsistency. Plan §14 defines completion as merged and green in CI. The US-001 implementation prompt explicitly prohibits pushing.

Distinguish **locally implemented**, **verified**, **merged**, **deployed** and **activated** as separate completion states.

## 4. QA team deliverable — Additional test plan

Keep TC-01–TC-11. The following proposed test categories extend them. The existing coverage column describes the plan only. No executable tests were present at the reviewed revision.

| ID | Risk or behavior | Test approach | Level | Existing coverage | Priority |
|---|---|---|---|---|---|
| TC-12 | Concurrent identical requests and lost responses | Automated synchronization and retries | Integration | Partial specification | Now |
| TC-13 | Tenant context leaking across pooled connections | Automated connection reuse | Database | Partial specification | Now |
| TC-14 | Midnight, calendar boundaries and irregular durations | Automated controllable-clock tests | Domain | Partial specification | Now |
| TC-15 | Booking versus resource deactivation or closure | Automated simultaneous transactions | Integration | None | Next |
| TC-16 | Room eligibility and competing assignments | Automated resource scenarios | Integration | Partial specification | Next |
| TC-17 | Invitation lifecycle and administrator recovery | Automated permission and lifecycle tests | API | Partial specification | Next |
| TC-18 | Shared computer, expired sessions and multiple tabs | Automated browser tests plus manual exploration | Browser | Partial specification | Next |
| TC-19 | Failed migrations and rollback compatibility | Automated previous-version verification | Deployment | Deferred to US-017 | Before cloud |
| TC-20 | Demo expiry during inactivity and after restoration | Automated clock and cleanup verification | Integration | Partial specification | Before public demo |
| TC-21 | Partial failures and dependency outages | Controlled recovery exercises | System | Partial specification | Before relevant release |

### Exploratory testing charters

**Charter A — A busy front desk**

Explore registration, duplicate clients, walk-ins, simultaneous bookings, late arrivals and appointment extensions while two staff members work on the same schedule.

**Charter B — An interrupted clinic day**

Explore network loss, browser refresh, repeated submissions, session expiry, abandoned check-ins and reopening the application the following morning.

**Charter C — A shared clinic workstation**

Explore switching clinics, signing out, signing in as another user, browser history, multiple tabs and permission removal during active work.

### Release assessment

| Milestone | Panel assessment |
|---|---|
| Architecture direction | **Go with conditions** |
| US-001 implementation readiness | **Go after findings 1–3 and applicable dependency corrections are reconciled** |
| M1 local signed-in booking | Conditional on authentication and isolation evidence |
| M2 clinic workflow | Conditional on workflow and concurrency evidence |
| US-003 Azure deployment | **Hold** |
| REL-001 public demonstration | **Hold** |
| Real clinic or client data | **No-go** under current scope |

These are readiness recommendations. Implementation and spending remain unauthorized.

## 5. Original engineering and product recommendations

| Decision | Competing concerns | Recommendation |
|---|---|---|
| Preserve unfinished forms | Front desk convenience versus shared-device privacy | Restore only after the same user and clinic are confirmed |
| Allow overnight appointments | Flexibility versus scheduling complexity | Exclude from MVP |
| Handle appointment overruns | Accurate clinic operations versus automatic schedule disruption | Record actual timestamps and require explicit extensions |
| Room assignment | Flexible inventory versus predictable scheduling | One eligible resource per appointment |
| Introduce reliability safeguards earlier | Portfolio sequencing versus safe deployment | Bring minimum safeguards into US-003 and retain Phase 4 |
| Public visitor input | Realistic demonstration versus personal-data collection | Default to generated identities and controlled sample data |

### Three original questions addressed in §10

1. **Should appointments ever cross midnight?** Recommended default — No for the MVP.
2. **Should the system track scheduled appointment times separately from actual check-in and completion times?** Recommended default — Yes.
3. **Can every room or cubicle accommodate every service, or must services specify compatible resource types?** Recommended default — Allow services to specify eligible resource types.

The third question can wait until US-011 if the data model accommodates that choice.

## 6. Technology and architecture assessment

The review found no compelling reason to replace the proposed technical direction.

| Decision | Assessment |
|---|---|
| Modular monolith | Retain |
| Java 25 | Retain |
| Spring Boot 4.2 and Spring Modulith 2.2 | Retain |
| PostgreSQL 18 | Retain |
| Database exclusion constraints | Retain |
| Shared tables with row-level security | Retain with strengthened acceptance criteria |
| React, TypeScript and Vite | Retain |
| Server-managed authentication sessions | Retain |
| Keycloak locally, Entra External ID online | Retain subject to SPK-01 |
| Azure Container Apps before AKS | Retain |
| Terraform and GitHub Actions | Retain |
| No message broker initially | Retain |
| Kubernetes as a later portfolio demonstration | Retain |

EVD-04 currently relies partly on an unrelated issue comment. Spring's [official Spring Modulith 2.2 release announcement](https://spring.io/blog/2026/11/19/spring-modulith-2-2-ga-2-1-3-and-2-0-10-released/) confirms that Spring Modulith 2.2 was built against Spring Boot 4.2 and Spring Framework 7.1.

The [Spring Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html) also support the proposed Java version.

Actual dependency compatibility, build reproducibility and PostgreSQL 18 concurrency behavior still need implementation evidence.

## 7. Skeptic's assessment

Assume the project is abandoned six months after implementation begins. The following are plausible causes to watch for.

| Potential failure | Earliest warning sign | Cheapest preventive action |
|---|---|---|
| US-001 becomes too large | Multiple sessions spent configuring tools without demonstrating a booking | Divide US-001 into internal checkpoints |
| The application becomes an endless clinic management project | More features enter the MVP before M2 | Freeze the existing MVP feature list |
| Delivery evidence arrives too late | Working screens accumulate without deployment evidence | Preserve automated build and test evidence from the first card |
| Cloud operations become expensive | Infrastructure remains running outside demonstration periods | Retain spending approval and teardown requirements |
| The technical showcase lacks credibility | Case study lists tools without measured experiments | Record actual results and failure demonstrations as each card finishes |

### Recommended internal breakdown of US-001

Keep it as one user story with four reviewable checkpoints.

1. **Foundation** — Reproducible build, application startup, database and CI configuration.
2. **Database correctness** — Migrations, isolation, exclusion constraints and concurrency tests.
3. **Booking API** — Transaction handling, request retries, validation and audit records.
4. **End-to-end flow** — Booking form, day view, browser tests and documentation.

This preserves the approved vertical slice while making progress easier to review.

## 8. What should remain deferred

Keep the following outside the current MVP.

- Recurring appointment series.
- Automated reminders.
- Treatment packages.
- Payments and financial records.
- HMO processing.
- Clinical session notes.
- Client self-booking.
- Inventory management.
- Microservices.
- Distributed caching.
- Message brokers.
- Multi-region disaster recovery.
- Real-client compliance implementation.

The existing separation between portfolio use and real clinic use is appropriate. The legal and privacy requirements in plan §13.4 should remain pending professional verification before that boundary changes.

## 9. Final readiness assessment

| Gate | Assessment |
|---|---|
| G0 — Direction and constraints | Ready for approval |
| G1 — Product and MVP scope | Ready for approval |
| G2 — Requirements and business rules | Reconciliation required |
| G3 — Architecture and technology | Conditional approval recommended |
| G4 — Delivery and sequencing | Dependency and release corrections required |
| G5 — Implementation authorization | Pending explicit authorization |

### Recommended next step

Prepare **revision r5** of the existing implementation plan, incorporating the findings into the corresponding business rules, invariants, diagrams, stories, acceptance criteria and tests.

Prioritize the following before US-001.

- [ ] Concurrent request-key handling.
- [ ] Tenant context and database connection lifecycle.
- [ ] Appointment time-boundary rules.
- [ ] Corrected story dependencies.
- [ ] Explicit local implementation and merge completion states.
- [ ] Additional Phase 1 acceptance tests.

**Recommendation** — Reconcile these gaps, then seek authorization for the first local implementation slice. Another broad planning cycle would have diminishing returns. The next valuable evidence should come from building and testing that slice.

The review left the implementation plan unchanged. No application was built, deployed or provisioned. No spending was initiated.

## 10. Decisions and considerations

The table records the owner's responses to D1–D10. **Working interpretations** and examples explain how to apply those responses. They remain open to correction. These IDs belong to this review. Plan §2.1 retains the original CLR decisions.

### Before the first booking implementation

| ID | Topic | Owner response | Implication for the next plan revision |
|---|---|---|---|
| D1 | Overnight appointments | **Agreed** | Keep visits within one branch-local day. An end exactly at midnight fits the exclusive-end rule in BR-02. Retain the proposed inclusive 12-calendar-month horizon, using the final valid day of the month when necessary. |
| D2 | Appointment starts | **Agreed** — All bookings, including walk-ins, start on the hour or half hour. Clients commonly arrive 10–15 minutes early. | Use `:00` and `:30` for manual and suggested starts in branch time. Replace the earlier five-minute manual and 15-minute suggested start rules. Keep visit lengths in five-minute steps under BR-03. See the walk-in case below. |
| D3 | Separate actual times | **“Not necessarily”** | Working interpretation — Defer dedicated actual check-in and completion fields for the MVP. Keep scheduled times and the existing timestamped status history. Do not infer treatment duration from staff actions. |

### Before the affected feature or release

| ID | When | Owner response | Implication for the next plan revision |
|---|---|---|---|
| D4 | US-002 | **Agreed** | Restore an expired-session draft only for the same user and clinic after checking access again. Clear it on sign-out or account change. Discard it if safe recovery is unavailable. |
| D5 | US-005–007 | **Revised** — Follow the early-arrival practice in D2. Staff record no-shows manually. | Working interpretation — Permit same-day check-in from 15 minutes before the scheduled start, including arrivals closer to the start. Retain BR-08 for manual no-shows after the start. No automatic no-show or additional grace period. |
| D6 | US-011 | **Agreed** — Use room eligibility for fixed equipment. Keep separate equipment inventory outside the MVP. | A service can require one compatible resource at the same branch or none. Try another eligible resource if the first is taken. Recheck on moves and flag existing visits for review when requirements change. Defer practitioner-specific restrictions. |
| D7 | US-012–013 | **Agreed** — Require an active administrator for each active clinic and verified operator assistance for exceptional recovery. | Keep the clinic pending until the first admin accepts. Allow replacement invitations. Protect the last active admin from removal and demotion. Separate sign-in recovery from clinic membership recovery. |
| D8 | Before US-003 | **Agreed** | Include failed-migration recovery, previous-version compatibility and a basic backup check in the first live release. Keep full drills, dashboards and signing in Phase 4. |
| D9 | Before public US-016 | **Agreed** | Use generated names and controlled sample contacts. Retain 24-hour expiry, deny access on expiry and reconcile restored data before reopening. |
| D10 | Before SPK-01 and US-003 | **Agreed** — No Azure spending for now. | Stay local. Before cloud work, check prior account eligibility, regional availability and cost. Record a monthly limit and overrun response. Tenant creation, deployment and later AKS spending require their respective approvals. |

### D2, D3 and D5 — How a clinic day would work

These examples use the proposed 15-minute check-in window. The half-hour rule applies to scheduled starts. Staff can record a check-in when the client arrives.

| Scenario | Expected behavior under the working interpretation |
|---|---|
| A 9:30 AM booking arrives at 9:14 AM | Check-in opens at 9:15 AM. The staff member can still view the booking. |
| That client arrives at 9:15, 9:20 or 9:28 AM | Allow check-in at the actual time of the action. Keep the scheduled start at 9:30 AM. |
| Nobody arrives by 9:30 AM | The booking remains booked. After 9:30 AM, staff can mark a no-show manually. A clock change alone never releases the slot. |
| A 45-minute visit starts at 9:30 AM | It ends at 10:15 AM. The next regular start for that practitioner is 10:30 AM if the full visit fits. |
| The front desk records completion late | The history records when staff pressed Complete. That timestamp does not establish the precise treatment end time. |

**Accepted walk-in rule for US-001** — Walk-ins follow the same `:00` and `:30` start times as other bookings. A 9:07 AM arrival cannot be booked for 9:07 AM. Under BR-05, staff could choose 9:00 AM if the full slot is eligible, or choose the next available half-hour. The form should let staff select the slot explicitly and preserve the chosen duration.

For the next revision, align BR-05, BR-13, US-001, US-005, US-006, US-007 and TC-04/TC-14. Keep explicit extensions subject to conflict checks. The earlier suggestions on overnight follow-up and extensions beyond closing remain recommendations.

### D6 — When a particular room matters

Suppose only Cubicle A has a fixed piece of equipment. A service that depends on that equipment can use Cubicle A only. If A is occupied, an empty Cubicle B does not make the service available. For an ordinary service that works in either cubicle, both remain eligible.

Represent that distinction through service-to-room eligibility in US-011. A portable machine shared across several rooms would raise a separate scheduling question. Leave independent equipment tracking outside the MVP unless that need is confirmed.

### D7 — Why a clinic can exist before it has an administrator

US-013 creates the clinic and produces the first invitation link before anyone has accepted the admin role. Applying INV-08 to every clinic immediately would make that first step impossible. The owner accepted the rule that **every active clinic must have at least one active administrator**.

| Situation | Handling under the accepted policy |
|---|---|
| The operator creates the clinic | Keep it in `PENDING_SETUP`. Normal clinic operations stay unavailable until the first admin accepts. |
| The first invitation expires | Invalidate the old link and issue a replacement for the same clinic. No duplicate clinic is needed. |
| The first admin accepts | Activate the membership and clinic together. Reject any second use of the invitation. |
| The only admin wants to leave | Require another active admin before removal or demotion. A pending invitation alone is insufficient. |
| The only admin cannot sign in | Start with the identity provider's account recovery. If clinic access itself must be reassigned, use a verified, recorded operator process without granting access to client records. |

**Recovery procedure for US-012–013** — Exceptional reassignment requires verified operator assistance. Document who can authorize a replacement and what evidence the operator must check before enabling this process. Those verification details remain to be defined.

### Engineering considerations and separate approvals

The following items can be reviewed together as an engineering package. The owner can accept the intended outcomes without selecting database lock mechanics or implementation libraries.

- [ ] **Correctness** — Require safe retries, tenant isolation under connection reuse and coordinated administrative changes. Add TC-12–TC-18 as their features arrive.
- [ ] **Sequencing** — Require M2 before going online, fix missing prerequisites, keep the no-budget route through Phase 3 and split US-001 into four internal checkpoints.
- [ ] **Release evidence** — Distinguish local verification, merge, deployment and activation. Add TC-19–TC-21 before the applicable releases.
- [ ] **Plan revision** — Decide which recommendations to incorporate into r5. Record any changes to the defaults above.
- [ ] **Implementation authorization** — After reviewing the revised baseline, explicitly decide whether to authorize US-001 locally. Pushing, deploying, spending and further stories remain outside that decision.

The responses above cover D1–D10. The separate engineering package and implementation authorization remain unconfirmed.
