# Dasurvia — Master Project Plan

**Reconstructed:** 22 December 2026  
**Original planning:** 30 November–5 December 2026  
**Former working name:** CareOS  
**Repository:** `dasurvia` (private development repository)  
**Status:** Reconstructed planning baseline, not an implementation report.

## 1. Background and purpose

Dasurvia is a cloud-native, multi-tenant healthcare and wellness operations SaaS intended to complement TropaTyme in a software engineering portfolio. The initial domain is physical therapy clinic scheduling and operations; the longer-term domain covers appointment-based wellness providers, rehabilitation centers, massage/therapy practices, and similar businesses.

The goal is not to build an entire hospital information system (HIS), electronic medical record (EMR), or clinical diagnosis system. The application should have sufficient business complexity to demonstrate sound engineering while placing particular emphasis on cloud architecture, CI/CD, DevSecOps, infrastructure automation, Kubernetes, GitOps, reliability, and operational maturity.

### Branding

- **Dasurvia:** originally proposed as “Dasurv + Via,” suggesting a pathway to deserved care.
- **Proposed tagline:** Care worth your time.
- **Proposed product description:** Dasurvia — Simplifying appointment scheduling and day-to-day operations for healthcare and wellness providers.
- Potential long-term product names: Dasurvia Book, Clinic, Care, Queue, Pay, Insights, Connect, Wellness. These are brand ideas, not eight required applications.

## 2. Portfolio rationale

| Dimension | TropaTyme | Dasurvia |
| --- | --- | --- |
| Domain | Shared expenses, group finances, settlements | Healthcare and wellness scheduling and operations |
| Primary emphasis | Product development, functional design, financial correctness | Cloud engineering, platform delivery, DevSecOps, reliability |
| Demonstrates | Business rules, UX, API and data design | Infrastructure as code, deployment, security, telemetry, recovery |
| Engineering quality | Production-oriented | Production-oriented |
| Public presentation | Product demo and engineering case study | Product demo and operational architecture case study |

Both projects should demonstrate real software engineering. Dasurvia's differentiator is the complete lifecycle from commit to reliable production operation, rather than the sheer number of features or tools.

## 3. Target users and product workflows

Initial customer: a physical therapy clinic with multiple practitioners, appointment types, treatment rooms, and potentially multiple branches.

Expansion targets: wellness centers, rehabilitation clinics, occupational therapy providers, massage and other appointment-based practices.

Proposed roles:
- Organization administrator: branches, staff, services, policies, access, reports.
- Front desk/scheduler: registration, scheduling, rescheduling, cancellation, check-in.
- Practitioner: own schedule, appointments, availability, session status.
- Patient/client: appointment booking and history (including a future self-service portal).
- Platform administrator: tenant onboarding and platform support; least-privilege access.

Core workflow:
1. Onboard an organization and create branch(es).
2. Register practitioners and schedulers; configure permissions.
3. Define services, session durations, availability and resources.
4. Register a client and find suitable appointment capacity.
5. Make or change a reservation; prevent conflicting appointments.
6. Check in, complete, cancel, or record a no-show.
7. Send appointment-related notifications and eventually manage queues, packages, and reporting.

## 4. Functional roadmap

The two original November 30 proposals differed slightly in priority assignments. The table below uses the later Dasurvia-specific proposal as the baseline and incorporates earlier resource-scheduling requirements. Notification, waitlist, billing and HMO modules can move earlier if needed; they are not necessary for the first deliverable.

| Priority | Modules | Objective |
| --- | --- | --- |
| P0 — MVP | Identity and role-based access control; tenants/organizations; branches; staff/practitioners; clients/patients; services/treatments; availability; appointments; basic room/resource constraints | End-to-end scheduling and reliable multi-tenant boundaries |
| P1 — Operations | Notifications/reminders; waitlists and queues; treatment packages, session consumption and tracking; optional client self-service booking | Improve day-to-day clinic operations |
| P2 — Management | Billing, invoicing, HMO workflow concepts; rehabilitation/session records; business and operational analytics | Broader practice management, with privacy boundaries |
| P3 — Expansion | Inventory; external integrations; marketplace/discovery concepts where justified | Product ecosystem extensions |

### MVP acceptance criteria (reconstructed proposals)
- Every persistent tenant-owned record is scoped to the appropriate organization; authorization prevents cross-tenant access even with guessed IDs.
- Admin can configure a branch, practitioner, service, duration and availability.
- Scheduler can create, view, reschedule and cancel a client appointment.
- Conflicting bookings are rejected consistently, including simultaneous requests.
- Appointment status transitions are validated and important changes are auditable.
- System can be populated with synthetic sample organizations, users, clients and appointments.
- Complete workflow is covered by backend integration and browser end-to-end tests.
- A clean commit can be built, tested, scanned, packaged and deployed via automated CI/CD.
- Key service health, errors, latency and deployment status are observable in the deployed environment.

### Explicit exclusions for early releases
- Full EMR/HIS, diagnostic support, prescriptions, or hospital-scale clinical workflows.
- Real patient or employer data, proprietary code, payment credentials, or secrets in the portfolio.
- Implementing complex insurance/HMO adjudication or live payment processing merely for demonstration.
- Premature decomposition into many microservices.
- Claiming medical, privacy or security compliance solely because tools or controls exist.

## 5. Architecture

Original technical direction: modular monolith plus independently deployable workers when justified. Retain module boundaries so later extraction is possible without making distributed architecture a prerequisite.

Indicative modules: identity/access, organization/branch, workforce, client, service catalog, scheduling/availability/resources, appointment lifecycle, notification, queue, package management, billing, reporting/audit.

```mermaid
flowchart TB
    User[Clinic staff / clients] --> Web[React frontend]
    Web --> API[Spring Boot REST API]
    subgraph Backend[Modular monolith]
      API --> IAM[Identity and authorization]
      API --> Org[Tenants and branches]
      API --> Catalog[Clients, practitioners, services]
      API --> Booking[Availability and scheduling]
      Booking --> Events[Domain events / outbox when justified]
    end
    Backend --> DB[(PostgreSQL)]
    Events -. asynchronous .-> Queue[Service Bus or RabbitMQ]
    Queue --> Worker[Notification / background worker]
    Backend --> OTel[OpenTelemetry]
    Worker --> OTel
    OTel --> Obs[Metrics / traces / logs / dashboards]
```

The diagram is an indicative reconstruction; messaging and a standalone worker are optional until an operational requirement justifies them.

### Data and security considerations
- Model tenant and branch boundaries explicitly; choose and document a tenant storage/isolation strategy.
- Define appointment time zones, schedule and resource constraints, state transitions, and race-condition handling.
- Use versioned database migrations and safe transactional boundaries; test migration and rollback/recovery strategies.
- Enforce server-side authorization and least privilege. Never rely on frontend filtering alone.
- Manage secrets outside source control; keep sensitive client data out of demo datasets and telemetry.
- Add audit events without exposing sensitive payloads; use synthetic fixtures.

## 6. Proposed technology stack

The following reflects the November 30 and December 5 architectural recommendations, not verified installed dependencies or final architecture decisions.

| Layer | Technology |
| --- | --- |
| Backend | Java 25, Spring Boot 4, Spring Modulith where useful |
| API | REST, OpenAPI |
| Build | Maven |
| Database | PostgreSQL, Flyway |
| Frontend | React, TypeScript, Vite |
| Frontend state/data | React Router, TanStack Query, Zustand as needed |
| UI/forms | Tailwind CSS, shadcn/ui, React Hook Form, Zod |
| Messaging (when needed) | Azure Service Bus or RabbitMQ |
| Containers | Docker |
| Cloud | Microsoft Azure; Azure Container Apps for initial hosting, AKS for Kubernetes demonstration |
| Infrastructure as code | Terraform |
| CI | GitHub Actions |
| Kubernetes packaging and CD | Helm, Argo CD on AKS |
| Secrets | Azure Key Vault, workload identity/federation where appropriate |
| Testing | JUnit, Testcontainers, Vitest, React Testing Library, Playwright, k6 |
| Observability | OpenTelemetry, Prometheus, Grafana, Loki or suitable managed alternatives |
| Supply chain | Dependency, secret, SAST, container and IaC scanning, SBOM and image signing |

Choose specific versions, services, authentication provider, network topology, and operational budget during early ADR reviews. Avoid deploying both competing tools unless an explicit comparison is a portfolio goal.

## 7. DevOps and DevSecOps showcase

### Delivery flow (proposed reconstruction)

```mermaid
flowchart LR
    Commit[Commit / pull request] --> CI[GitHub Actions]
    CI --> Verify[Lint, build, tests, quality gates]
    Verify --> Scan[Security scans / SBOM]
    Scan --> Artifact[Versioned signed image]
    Artifact --> Reg[Container registry]
    Reg --> Promote[Promote immutable artifact]
    Promote --> Env[Dev / staging]
    Env --> Gate[Smoke tests and production approval]
    Gate --> Prod[Production-like environment]
    Prod --> Monitor[Telemetry and alerts]
```

Phase A: use Docker for local reproducibility and deploy the backend/frontend to an Azure Container Apps environment via GitHub Actions and Terraform. Implement the baseline delivery and operations practices first.

Phase B: add an AKS target to demonstrate Helm manifests, Argo CD reconciliation, environment promotion, Kubernetes health probes, resource requests/limits, and rollback. GitHub Actions handles CI and artifact publication; Argo CD reconciles the desired deployment state for the Kubernetes environment. Demonstrate changes without manually modifying clusters.

### Control objectives
- Reproducible builds and immutable versioned artifacts.
- Pull-request gates; automated unit, integration, contract and end-to-end tests as appropriate.
- Secret scanning, dependency and code scanning, container scanning, IaC review, SBOM, and image signing.
- Terraform-defined Azure resources; reviewed plans and separated environment configurations.
- Federated cloud authentication where supported; no long-lived cloud credentials in CI.
- Dev/staging/production-like promotion with scoped approvals and traceability.
- Smoke checks, health probes, rollback demonstration, database recovery rehearsal.
- Dashboards and runbooks for representative incidents; SLOs and alert thresholds selected after measurements.
- Cost visibility: budget, environment cleanup, and optional ephemeral AKS rather than keeping an expensive cluster running for a personal project.

## 8. Suggested repository layout

Original discussion identified the private `dasurvia` repository and Markdown-first documentation, including `AGENTS.md`, `CLAUDE.md`, and a product documentation directory. The following full tree is a reconstructed recommendation, not a recovered exact scaffold.

```text
dasurvia/
├── README.md
├── AGENTS.md
├── CLAUDE.md
├── backend/
├── frontend/
├── workers/                         # Add only when justified
├── infra/
│   └── terraform/
├── deploy/
│   ├── helm/
│   └── gitops/
├── .github/
│   └── workflows/
├── docs/
│   ├── product/
│   │   ├── PRODUCT_VISION.md
│   │   ├── FUNCTIONAL_REQUIREMENTS.md
│   │   └── ROADMAP.md
│   ├── architecture/
│   │   ├── ARCHITECTURE.md
│   │   ├── DATA_MODEL.md
│   │   ├── SECURITY_MODEL.md
│   │   └── adr/
│   ├── engineering/
│   │   ├── DEVELOPMENT_GUIDE.md
│   │   ├── TEST_STRATEGY.md
│   │   └── IMPLEMENTATION.md
│   └── operations/
│       ├── CI_CD.md
│       ├── ENVIRONMENTS.md
│       ├── OBSERVABILITY.md
│       └── RUNBOOKS.md
└── compose.yaml
```

Keep Markdown as the source of truth, with HTML/PDF generated only as needed. Do not create empty scaffolding or complex abstractions merely for appearance; evolve files and folders with approved vertical slices.

## 9. Implementation sequence

These detailed phase gates reconstruct the previous strategy; they are not historical commitments to a particular timeline.

| Phase | Main deliverable | Exit gate |
| --- | --- | --- |
| 0. Product and architecture | Scope, requirements, user journeys, domain model, initial ADRs, acceptance criteria | MVP scope and operational objectives agreed |
| 1. Engineering foundation | Repo, Spring Boot/React starter, Docker Compose, PostgreSQL, migration, tests, CI | Fresh checkout builds/tests locally and in CI |
| 2. First vertical slice | Tenant + authorized staff + practitioner/service + create/view appointment | Working UI-to-database flow, cross-tenant and conflict tests |
| 3. Complete MVP | Availability, branch/resource scheduling, lifecycle and audit, basic dashboards | End-to-end scheduling works reliably with synthetic data |
| 4. Azure delivery | Terraform, registry, Container Apps deployment, Key Vault, CI/CD | Repeatable deployment and promotion with smoke checks |
| 5. Reliability and DevSecOps | Scans/SBOM/signing, telemetry, load tests, backups, runbooks | Demonstrable security controls and failure/recovery evidence |
| 6. Kubernetes/GitOps showcase | AKS, Helm, Argo CD, probes, promotion and rollback | Git commit reconciles deployed desired state; documented recovery exercise |
| 7. Portfolio packaging | Public case study and demo with sanitized diagrams, screenshots, metrics and lessons learned | Recruiter-friendly proof and technical deep-dive ready |
| 8. Product evolution | P1 then P2 features based on usefulness | Each added slice has tests and operational acceptance criteria |

CI security and basic observability begin in Phase 1; dedicated hardening phases refine them rather than postponing all controls. Address tenant isolation and booking concurrency in the first vertical slice, not after deployment.

## 10. Portfolio publication strategy

- The development repository remains private by default, as previously planned.
- A public, sanitized showcase may describe the application without publishing the entire development repository.
- Include product screenshots, a small synthetic demo, architecture and deployment diagrams, ADR excerpts, a CI/CD walkthrough, IaC and GitOps examples suitable for public disclosure, dashboards, testing/recovery results, and a candid account of trade-offs.
- Do not publish secrets, live patient data, employer materials, or claim verification of capabilities not actually exercised.
- Highlight evidence of delivery and reliability, not just the number of technologies used.
- Tie the work to Azure/cloud/DevOps learning objectives including the AZ-104 and AZ-400 certification roadmap.

## 11. AI-assisted delivery workflow

Use the existing greenfield playbook as the general development workflow. Keep project-specific specifications, decisions and acceptance criteria in Dasurvia's own Markdown files. Plan the next vertical slice, write or update IMPLEMENTATION.md, execute scoped changes, run deterministic CI verification, then review results and document deviations. Use stronger models for architecture/risks and economical coding models for bounded implementation where appropriate.

Related existing saved files (general engineering guidance, not recovered Dasurvia-specific plans):
- AI_ASSISTED_GREENFIELD_SOFTWARE_ENGINEERING_PLAYBOOK.md
- Copilot_Resource_Efficient_Development_Framework_v2.md

## 12. Decision log and provenance

### Recovered project decisions
- CareOS was accepted as the second portfolio project, focusing on DevOps and CI/CD.
- Dasurvia became the working project name; Daserv was another considered name.
- Private development repo: dasurvia.
- Healthcare/wellness operations with initial physical-therapy clinic scheduling focus.
- Cloud/security/reliability emphasis; complementary to TropaTyme.
- Not initially a full EMR/HIS.

### Recovered recommendations, subject to approval
- P0–P3 scope and modular-monolith architecture with workers as needed.
- Java 25, Spring Boot 4, React/TypeScript, PostgreSQL, Docker, GitHub Actions, Azure, Terraform, AKS/Helm/Argo CD, testing and observability technologies described above.
- Azure Container Apps first, then Kubernetes showcase.
- Markdown-first project documentation and synthetic data.

### Newly reconstructed recommendations
- Exact repository tree, phase gates, acceptance criteria, diagrams, operational control objectives, and proposed product description in this document.
- Timing, service-specific configuration, authentication provider, tenancy model, budgets, SLOs, and production topology remain undecided.

The original dedicated files were not located in the user's saved files. This is a faithful consolidated reconstruction from the recovered November 30 and December 2–5 discussions, enriched with clearly labeled proposed details for future planning. It is not an exact copy of a historical file.
