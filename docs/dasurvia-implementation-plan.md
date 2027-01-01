# Dasurvia: Technical Implementation Plan

| Field | Value |
|---|---|
| Revision | r5, 2026-12-31: your answers to the r4 review, that review's findings and a second review's findings merged in (§2.3, §3.7). r4, same day: the draft master plan merged into this file. r3, same day: all questions answered except the spending limit, build order changed, visit length made variable, rooms made flexible |
| Replaces | The draft master plan of 2026-12-22, called "the draft" below. It was rebuilt from planning notes of 30 November to 5 December 2026. The old file is in Git: `git show 49ce504:docs/dasurvia_draft_master_plan.md` |
| Review of r4 | `dasurvia-implementation-plan-review.md`, kept as a record. **Where it and this plan differ, follow this plan** |
| Method | `greenfield-software-engineering-playbook.md` v1.3, Phase 1 (planning with research). IDs follow its glossary |
| Status | **US-001 is built, and its four checkpoints are approved** (§9.1). It isn't pushed or merged, and the keyboard pass by hand (TC-09) is still to do. Nothing else is authorized. Every decision is `PROPOSED` until you accept it. Accepted so far: §2.1 and §2.3 |
| Evidence | Public documentation and registries, checked 2026-12-31 (§16). The booking table and tenant isolation rules were run on a throwaway Postgres, for r5 on version 18.7 (§7.4) |

**Where to look.** The phases at a glance: §1. Your decisions: §2. What changed from the draft, and why: §3. What r5 changed: §3.7. What the product is not: §4.5. The first card to build: §9.1. What can wait: §12.

---

## 1. Summary

**The product.** Front desk staff at a small therapy clinic book, move and complete appointments without double-booking anyone. Several clinics share one system and never see each other's data.

**The portfolio point.** Anyone can follow one change from commit to a tested, monitored and recoverable service. Features exist to give that delivery path something real to carry.

**The critical happy path.** Everything in Phases 1 and 2 serves this one line:

> Sign in → find or register the client → pick an open time → book → check in → complete.

| Phase | What you can show at the end | Cards | Scope |
|---|---|---|---|
| **0. Decide** | Answers to §2. Done, apart from a spending limit | none | before any code |
| **1. First booking** | On your computer: a signed-in user books an appointment, and a double booking is refused | US-001, US-002 | **MVP, critical** |
| **2. One clinic day** | The whole happy path, from registering a client to completing the visit | US-004 to US-008 | **MVP, critical** |
| **2b. Go online** | The same app at a public web address, deployed automatically | US-003 | **MVP, waits for spending approval** |
| **3. A clinic runs itself** | An admin sets up staff, services, hours and rooms. Visitors can try a demo clinic | US-009 to US-016 | **MVP, completing** |
| **4. Proven reliable** | A signed release moves to the live site, rolls back, raises alerts and is restored from backup | US-017 to US-020 | after MVP, first priority |
| **5. Kubernetes and GitOps** | The same release runs on AKS, driven only by Git | US-021 to US-023 | portfolio goal |
| **6. Better daily operations** | Repeat visits, reminders, packages, waitlist, self-booking | US-024 to US-031, US-037 | deferred |
| **7. Management** | Payments, HMO tracking, session records, reports | US-032 to US-036 | deferred further |
| **8. Expansion** | Inventory, integrations, marketplace | none yet | deferred until there is a reason |

**Three choices shape the order:**

1. **Going online comes right after the happy path,** ahead of the admin screens. It waits for a spending limit, and Phase 3 can go ahead without it. §8.6 lists the delivery work that costs nothing.
2. **The first slice is two cards,** with seed data standing in for the rest. "Tenant, staff, practitioner, service and appointment" is too much for one reviewable change.
3. **Rules that protect data come first; screens to manage data come later.** Tenant isolation and double-booking protection are in US-001. Admin screens wait until Phase 3, and seed data stands in for them until then.

---

## 2. Decisions I need from you

### 2.1 Answered

| ID | Question | Your answer, 2026-12-31 | What it means here |
|---|---|---|---|
| CLR-01 | Will a real clinic ever use this? | **Portfolio only for now.** It could later be offered to clinics or massage parlors if an opportunity comes | Made-up data only. Real use stays possible: tenant isolation and history are built in from the start, and §13.4 lists what must come first. Nothing extra is built for it now |
| CLR-02 | Can one therapist treat more than one client at a time? | **No** | INV-02 stands as written. US-031 stays deferred |
| CLR-03 | Should the repository be public? | **Yes, it already is** | GitHub's free tools for public repositories are available from US-001 (§8.3). Everything committed is visible to everyone, including this plan |
| CLR-04 | What is the monthly spending limit? | **No spending yet** | Nothing on Azure is created. US-003 and everything that needs it wait (§8.6) |
| CLR-05 | When does it first go online? | **After the happy path** | US-003 follows US-008 |
| CLR-06 | Which sign-in service? | **Keycloak on your computer, Microsoft Entra External ID on Azure** | SPK-01 checks this just before US-003 |
| CLR-07 | Are rooms part of the MVP? | **Yes** | US-011 |
| CLR-08 | How does this fit with TropaTyme, and how much time do you have? | **Not a factor.** Work happens whenever there's time | No dates, no weekly hours, no dependency on TropaTyme |
| CLR-09 | Can one room hold several clients at once? | **Keep it flexible: a "room" can be a real room or a cubicle** | A room is anything a clinic books as one unit. Each has a name and a type (BR-14) |
| CLR-10 | Does staff do the booking, and does each service have a set length? | **Staff book. The length varies** with the procedures needed | A service has a usual length, and staff can change it for each visit (BR-03) |
| CLR-11 | What comes after the happy path? | **All the admin screens** | Phase 3 in full, before Phases 4 and 5 |
| CLR-12 | Keep the name, and buy a domain? | **Keep Dasurvia** and use the free Azure address | Check the name before REL-001 |
| CLR-13 | Which language should the screens use? | **English first** | Text is kept in one place so Filipino can be added |
| CLR-14 | Which licence should the public repository have? | **None. All rights reserved** | The README says so. An open-source licence can be added later, but one already given can't be taken back |

### 2.2 Still open

| ID | Question | Recommended answer and why | If you choose otherwise | Blocks |
|---|---|---|---|---|
| CLR-04 | What monthly limit, and have you had an Azure account before? | **Decide when you want to go online.** A new account gets 12 months of a small Postgres server and a registry free, but only after moving to pay-as-you-go, which has **no hard cap** (EVD-08). Don't create the account early, or the 12 months start running | Stay local. §8.6 shows what that still proves | US-003 |

An unanswered question keeps its default as `PROPOSED`. It is not treated as a yes.

### 2.3 Answered after the r4 review

D1 to D10 are the IDs used in the review file. D11 and D12 came from the second review.

| ID | Topic | Your answer, 2026-12-31 | Where it lives now |
|---|---|---|---|
| D1 | Visits past midnight | **No.** A visit stays within one day at the branch | BR-15 |
| D2 | Start times | **On the hour or half hour,** walk-ins included | BR-13, BR-16 |
| D3 | Separate actual start and end times | **Not necessarily.** Left out of the MVP. The history already shows when staff pressed each button, which isn't proof of treatment time | §6.3 |
| D4 | Unfinished form after a session ends | **Restore it only for the same person and clinic** | US-002 |
| D5 | No-shows | **Staff mark them by hand.** Nothing is automatic. The check-in window proposed with D5 is replaced by D12 | BR-08 |
| D6 | Rooms with fixed equipment | **Say which rooms suit which service.** No separate equipment list | BR-18 |
| D7 | Clinic without an admin | **Every active clinic needs one.** A new clinic stays pending until its first admin accepts. Exceptional recovery needs a verified operator | BR-19, INV-08, US-012, US-013 |
| D8 | Safety in the first live release | **Yes:** failed-migration recovery, previous-version check and a basic backup check | US-003 |
| D9 | Demo data | **Generated names and controlled sample contacts.** Access ends at 24 hours | US-016 |
| D10 | Azure spending | **None for now** | CLR-04, US-003 |
| D11 | Can staff record a visit late? | **Yes, for up to 7 days,** marked as late in the history | BR-17, US-006 |
| D12 | When can a client be checked in? | **Any time on the day of the visit,** so a walk-in never waits for a window to open | BR-08, US-006 |

---

## 3. What changed from the draft

The draft's direction stands: modular monolith, scheduling first, no EMR, synthetic data, Container Apps before Kubernetes. The gaps below are what stood between it and buildable work. Where the draft and this plan differed, this plan was kept, because it is newer and holds your answers (§2.1).

**Weight:** **High** changes the design or order. **Medium** needs a rule or a card. **Low** is worth recording.

### 3.1 Order and scope

| ID | Gap | Weight | How this plan handles it |
|---|---|---|---|
| GAP-01 | Azure delivery comes after the complete MVP, although delivery is the project's main point | High | US-003 follows the happy path. Free delivery work starts in US-001 (§8.6) |
| GAP-02 | The "first vertical slice" bundles five modules | High | Split into US-001 and US-002, using seed data |
| GAP-03 | No safe stopping point if time runs out | High | M2, the complete happy path |
| GAP-04 | No measure of success | Medium | Objectives in §4.2 |
| GAP-05 | The need is assumed. No clinic has been asked, and similar products exist (EVD-14) | Medium | Fine for a portfolio. Talk to a clinic or massage parlor before any real use |
| GAP-06 | The case study waits until phase 7, after Kubernetes | Medium | Published at REL-001, then extended |
| GAP-07 | "Basic dashboards" could mean business reports or system health | Low | System health in US-018, business reports in US-036 |
| GAP-08 | Fourteen documents are proposed before any code | Low | Four to start (§8.1) |
| GAP-09 | Name, domain and trademark not checked | Low | Check before REL-001. Costly to change after publishing |

### 3.2 Clinic rules

| ID | Gap | Weight | How this plan handles it |
|---|---|---|---|
| GAP-10 | Therapists may treat several clients at once | High | Settled: one at a time (CLR-02) |
| GAP-11 | Therapy usually runs as a **series** of visits. The draft has packages but no repeat booking | High | "Book next visit" in US-006, full series in US-024 |
| GAP-12 | Walk-ins are not mentioned | Medium | BR-05 lets staff book for now or earlier today. Queue in US-028 |
| GAP-13 | Unclear which statuses hold the time slot. Does a no-show free it? | High | BR-04 and the state diagram (§6.4) |
| GAP-14 | Nothing on what happens to bookings when hours change, or when a therapist takes leave or resigns | High | BR-10, BR-11 |
| GAP-15 | Nothing on staff booking outside normal hours | Medium | BR-06: allowed with confirmation. Double booking is never allowed |
| GAP-16 | The same person registered twice | Medium | BR-12 warns. Merging records is deferred |
| GAP-17 | Children and clients with a companion need a second contact | Medium | Deferred to US-029. Adds one table |
| GAP-18 | Doctor's prescription. RA 5680 section 12 mentions practice "without the prescription of a duly registered physician" (EVD-13) | Medium | **To verify** with a professional. A "referral on file" field can come with US-035. The app must not claim to check this |
| GAP-19 | Holidays, which in the Philippines are partly proclaimed each year | Low | Admin enters closures by hand (US-010) |
| GAP-20 | Clean-up time between clients | Low | Deferred. Staff can add the minutes to the visit's length, and half-hour starts often leave a gap (BR-16) |
| GAP-49 | Visit length depends on the procedures, not only on the service | High | BR-03. Staff set the length when booking |
| GAP-50 | "Room" may mean a real room or a cubicle | Medium | BR-14 |

### 3.3 Architecture and data

| ID | Gap | Weight | How this plan handles it |
|---|---|---|---|
| GAP-21 | "Choose a tenant isolation strategy" is left open | High | DEC-03: shared tables, plus row-level security in the database |
| GAP-22 | "Prevent conflicts, including simultaneous requests" has no mechanism | High | DEC-04, tested (§7.4) |
| GAP-23 | No rule for a retried request, such as a double click or lost connection | High | INV-06, request key |
| GAP-24 | No rule for two people editing the same appointment | Medium | `If-Match` version check (§7.5) |
| GAP-25 | Separate web and API deployments bring CORS and token storage problems, with no benefit here | Medium | DEC-05: one container serves both |
| GAP-26 | Browser sign-in approach not chosen | High | DEC-06: tokens stay on the server |
| GAP-27 | Twelve modules are listed at the start | Low | Four modules, more when a card needs one |
| GAP-28 | PostgreSQL version. 19 was released in November 2026, but Azure lists it as preview (EVD-03, EVD-07) | Medium | Use 18 everywhere |
| GAP-29 | No API conventions: errors, versions, paging | Medium | §7.5 |

### 3.4 Security and privacy

| ID | Gap | Weight | How this plan handles it |
|---|---|---|---|
| GAP-30 | An appointment at a therapy clinic is already health information, even with no clinical notes | High | Synthetic data only. Data rules in §13.1, real-data gate in §13.4 |
| GAP-31 | Country and law not stated | Medium | Philippines assumed. RA 10173 topics are marked **To verify** |
| GAP-32 | "Platform administrator" could read every clinic's clients | High | No such role in the app. New clinics come from an operator command (US-013) |
| GAP-33 | No plan for staff who leave, or for a clinic's last admin | Medium | US-012, INV-08 |
| GAP-34 | Names and phone numbers can leak through logs, traces and web addresses | High | §13.1. Client search uses POST |
| GAP-35 | Free-text boxes invite medical details | Medium | No free-text notes in the MVP |
| GAP-36 | Keeping, exporting and deleting data | Medium | Sandbox clinics expire (US-016). The rest is in §13.4 |
| GAP-37 | A public demo with a shared login lets strangers read each other's input | High | US-016 gives each visitor a private clinic that expires |

### 3.5 Delivery, operations and cost

| ID | Gap | Weight | How this plan handles it |
|---|---|---|---|
| GAP-38 | The draft assumed a private repository, where GitHub withholds approvals, CodeQL and secret scanning | High | Settled: the repository is public (CLR-03) |
| GAP-39 | Scanners are attack targets too. Trivy's GitHub Action was hijacked in March 2026 through its version tags (EVD-11) | High | Pin every action to a full commit SHA |
| GAP-40 | Ingress NGINX, the usual choice for Kubernetes, lost upstream maintenance in March 2026, and Azure's managed version lost support after November 2026 (EVD-12) | High | Gateway API in Phase 5 |
| GAP-41 | Rollback is planned for the app but not for the database | High | Old and new versions must both work with the schema (§8.4) |
| GAP-42 | No first step for Terraform's own state storage and permissions | Medium | One-time bootstrap in US-003 |
| GAP-43 | No cost figures. A stopped Postgres server starts itself again after 7 days (EVD-08) | High | §8.5 and CLR-04 |
| GAP-44 | Two observability stacks listed side by side | Medium | One per environment (DEC-10) |
| GAP-45 | Signing images can publish the repository name in a public log | Low | No longer a concern now that the repository is public |
| GAP-46 | No accessibility target, browser list, language or mobile layout | Medium | §5.3 |
| GAP-47 | No recovery targets | Medium | NFR-06, US-019 |
| GAP-48 | AI writes the code and could also approve it | Medium | §14 |
| GAP-51 | No licence, and no rule for what may go into a public repository | Medium | Settled: README notice (CLR-14) and §13.1 |

### 3.6 Other differences

| The draft said | Now |
|---|---|
| Priorities P0 to P3 | Phases. P0 is Phases 1 to 3, P1 is Phase 6, P2 is Phase 7 and P3 is Phase 8. Phases 4 and 5 are the delivery showcase |
| Health, errors, speed and deployment status can be seen as part of the MVP | The basics come with US-003. The dashboard and alerts come after the MVP, in US-018 |
| Azure Service Bus or RabbitMQ | No broker at first, and RabbitMQ is not used (DEC-09) |
| Zustand as needed | Dropped until something needs it (§7.7) |
| Loki or a managed alternative for logs | No card uses Loki. Choose where AKS logs go when US-023 starts |

### 3.7 Added in r5

From the review of r4 and a second review after it. **Tested** means it was reproduced on PostgreSQL 18.7 (§7.4).

| ID | Gap | Weight | How this plan handles it |
|---|---|---|---|
| GAP-52 | Row security also blocks the table owner, so a migration can change nothing and report no error. **Tested** | High | DEC-11, four database roles. TC-22 |
| GAP-53 | Two identical requests at the same moment: the second gets an error although the booking worked. **Tested** | High | New booking sequence (§7.3) |
| GAP-54 | A forgotten clinic setting looks like an empty day. **Tested** | High | INV-13: it raises an error |
| GAP-55 | Finding a person's clinics, and opening an invite link, happen before any clinic is known | High | The three lookups in §7.4 |
| GAP-56 | A visit nobody recorded could only become a no-show or cancelled the next day | High | BR-17 |
| GAP-57 | An admin change and a booking at the same moment could both succeed | High | INV-14 |
| GAP-58 | Only booking was safe to retry. Registering a client or moving a visit wasn't | Medium | INV-06, §7.5 |
| GAP-59 | A day board that refreshes itself could keep a shared computer signed in and the app awake | Medium | US-002, US-015, §8.5 |
| GAP-60 | No screen linked a login to a practitioner | Medium | US-012 |
| GAP-61 | Changes to roles, access and setup left no history | Medium | INV-12 |
| GAP-62 | US-003 came before any way to create a clinic or members online, and had no plan for signing in automatically | High | US-003 |
| GAP-63 | The "starting up" message was served by the container that was asleep | Low | A launch page hosted elsewhere, US-003 |
| GAP-64 | A form or list left on a shared computer could show the next person someone's details | High | US-002, §13.1 |
| GAP-65 | Going online didn't require the whole happy path | Medium | §10.4 |
| GAP-66 | Deployment safety arrived after the first deployment | High | US-003, TC-10 |
| GAP-67 | A restore could bring back expired demo clinics, old sessions and removed access | Medium | US-016, US-019 |

---

## 4. Product

### 4.1 Who uses it

| Actor | Goal | In the MVP? |
|---|---|---|
| Front desk | Book, move, cancel and check in, quickly and while on the phone | Yes, the main user |
| Practitioner | See their own day and finish visits | Yes, US-008 |
| Clinic admin | Set up services, staff, hours, rooms and branches | Yes, Phase 3 |
| Platform operator (you) | Create a clinic, run and repair the service | By command only. No access to client data in the app |
| Demo visitor | Try the product without an account | Yes, US-016 |
| Client | Book their own visits | No, US-029 |

### 4.2 Objectives

| ID | Objective | How it's measured | Proposed target |
|---|---|---|---|
| OBJ-01 | A new user completes the happy path unaided | Three people try it, timed | All three finish. Set the time after the first try |
| OBJ-02 | No double bookings and no leaks between clinics | TC-02 and TC-03 on every change | Zero, always |
| OBJ-03 | A commit reaches the live site by itself | Time from merge to live, and manual steps | No manual steps except approval. Time measured in US-003 |
| OBJ-04 | Failures are noticed and recovered from | US-018 and US-019 drills, with timings recorded | Within NFR-06 |
| OBJ-05 | A reviewer understands the project fast | Someone outside the project opens the demo and reads the case study | Can explain it after 10 minutes |

### 4.3 Risky assumptions

| ID | Assumption | If it's wrong | Cheapest check |
|---|---|---|---|
| ASM-01 | One therapist sees one client at a time | The main rule changes | **Confirmed by the owner** (CLR-02). Check with a clinic before any real use |
| ASM-02 | The front desk does the booking, not the therapist | Screens and roles change | **Confirmed by the owner** (CLR-10) |
| ASM-03 | Staff can judge a visit's length when they book it | Visits overrun and the day slips | Try it with sample days in US-005 |
| ASM-04 | One app works with both Keycloak and Entra External ID by configuration alone | CLR-06 changes | SPK-01 |
| ASM-05 | The app can sleep when idle and wake fast enough for a demo | Costs rise, or visitors wait | Measure in US-003 |

### 4.4 The clinic day (DGM-01, proposed)

```mermaid
flowchart TD
    A[Client calls or walks in] --> B{Already registered?}
    B -->|No| C[Register name and contact]
    B -->|Yes| D[Find client]
    C --> E[Choose service and practitioner]
    D --> E
    E --> F[See open times]
    F --> G[Book]
    G -->|Time was just taken| F
    G -->|Booked| H{What happens next?}
    H -->|Client asks to change| I[Move or cancel]
    H -->|Client does not come| J[Mark no-show]
    H -->|Client arrives| K[Check in]
    K --> L[Complete visit]
    L --> M[Offer to book the next visit]
    M --> E
```

### 4.5 What it is not

| Not included | Why, or what would change it |
|---|---|
| Medical records (EMR), hospital systems (HIS), diagnosis or prescriptions | It's a scheduling and operations product. US-035 comes closest, and needs an explicit decision |
| Real client data, employer material or proprietary code | §13.1. Real client data also needs everything in §13.4 |
| Live payments or HMO claims processing | Too much risk for a demo. US-032 and US-034 only keep records |
| Microservices | DEC-01 |
| Claims of medical, privacy or security compliance | Having a tool or a control doesn't prove compliance |

### 4.6 Name, market and place in the portfolio

- **Name:** Dasurvia, from "Dasurv + Via", a pathway to deserved care. It was first called CareOS. Kept in CLR-12, but not yet checked (GAP-09).
- **Tagline (proposed):** Care worth your time.
- **Description (proposed):** Simplifying appointment scheduling and day-to-day operations for healthcare and wellness providers.
- **Possible product names later:** Dasurvia Book, Clinic, Care, Queue, Pay, Insights, Connect and Wellness. These are brand ideas, not planned apps.
- **First market:** a physical therapy clinic with several practitioners, types of visit and rooms, and possibly several branches.
- **Later markets:** rehabilitation and wellness centers, occupational therapy, massage, and other businesses that work by appointment.
- **Learning goal:** hands-on practice for the Azure certifications AZ-104 and AZ-400.

| | TropaTyme | Dasurvia |
|---|---|---|
| Domain | Shared expenses, group finances and settling up | Clinic scheduling and operations |
| Main emphasis | Product design and correct money rules | Cloud, delivery, security and reliability |
| What it demonstrates | Business rules, user experience, API and data design | Infrastructure as code, deployment, monitoring and recovery |
| Public story | Demo and engineering case study | Demo and operations case study |

---

## 5. Requirements

### 5.1 Functional requirements

| ID | Requirement | Card |
|---|---|---|
| REQ-01 | Staff book an appointment for a client, service, practitioner, time and length | US-001 |
| REQ-02 | Staff see the appointments of a branch for a day | US-001, US-015 |
| REQ-03 | People sign in and reach only clinics they belong to | US-002 |
| REQ-04 | The app runs at a public address and deploys automatically | US-003 |
| REQ-05 | Staff register, find and edit clients | US-004 |
| REQ-06 | Staff see open times from hours, the visit's length and bookings | US-005 |
| REQ-07 | Staff check in, complete or mark a no-show, also up to 7 days late. A check-in or no-show can be undone | US-006 |
| REQ-08 | Staff move an appointment, change its length, or cancel it | US-007 |
| REQ-09 | Practitioners see and complete their own appointments | US-008 |
| REQ-10 | Admins manage services and practitioners | US-009 |
| REQ-11 | Admins set hours, closures and time off | US-010 |
| REQ-12 | A room or cubicle can't be booked twice for the same time | US-011 |
| REQ-13 | Admins invite staff, change roles and remove access | US-012 |
| REQ-14 | An operator creates a clinic, and its admin adds branches | US-013 |
| REQ-15 | Staff see who changed an appointment, and when. Changes to access and setup are recorded too | US-014, recorded from US-001 |
| REQ-16 | A visitor tries the app in a private, temporary clinic | US-016 |
| REQ-17 | Releases can be promoted, verified and rolled back | US-017 |
| REQ-18 | Problems raise an alert, and data can be restored | US-018, US-019 |

### 5.2 Business rules and invariants

| ID | Business rule |
|---|---|
| BR-01 | Times are stored as exact instants, then entered and shown in the branch's time zone, `Asia/Manila` by default |
| BR-02 | An appointment includes its start and excludes its end, so 9:00–10:00 and 10:00–11:00 don't conflict |
| BR-03 | Each service has a usual length. Staff can change it for each visit, from 5 minutes to 8 hours in 5-minute steps, because it depends on the procedures needed. The chosen length is saved with the appointment, so changing the service later doesn't affect it |
| BR-04 | `BOOKED`, `CHECKED_IN` and `COMPLETED` hold the time. `CANCELLED` and `NO_SHOW` free it |
| BR-05 | Staff can book from the start of the branch's current day, which covers walk-ins, up to and including the same date 12 months ahead. If that date doesn't exist, the last day of that month counts. BR-17 covers earlier days |
| BR-06 | Booking outside working hours needs a clear confirmation, and the history records it. **Nobody can override a double booking** |
| BR-07 | Cancelling needs a reason from a short list: client asked, clinic closed, practitioner away, booked by mistake, other |
| BR-08 | Check-in at any time on the day of the appointment. No-show only after the start time, and only when staff mark it: the clock alone never changes a status or frees a slot. Complete only after check-in. BR-17 covers late entries |
| BR-09 | Only `BOOKED` appointments can move. The length can also change after check-in, when a visit needs longer. Both are refused if they run into another booking, and need BR-06's confirmation if they run past working hours. Later visits never shift by themselves. The appointment keeps its identity and history |
| BR-10 | Practitioners, services and rooms are deactivated, never deleted. Deactivation is refused while future bookings exist, and the screen lists them. A booking made at the same moment can't slip through (INV-14) |
| BR-11 | Changing hours or adding time off never cancels a booking. The screen lists the affected appointments for staff to handle |
| BR-12 | Registering a client with the same mobile number or the same name shows a warning, and staff may continue |
| BR-13 | Open times are offered at each `:00` and `:30` where the whole visit fits, for the length staff chose |
| BR-14 | A room is anything a clinic books as one unit: a real room, a cubicle or a bed. Each has a name and a type, and takes one appointment at a time. If a room is split into cubicles, list the cubicles and not the room |
| BR-15 | A visit starts and ends within one day at the branch. Ending exactly at midnight is allowed |
| BR-16 | Every visit starts on the hour or half hour, branch time, walk-ins included. For a client who arrives at 9:07, staff choose 9:00 if the whole visit fits, or the next open time. The length keeps its 5-minute steps, so a 45-minute visit at 9:30 ends at 10:15, and that practitioner's next start is 10:30 |
| BR-17 | **Recording late.** For 7 days after a visit's day, admins and front desk can still check it in, complete it, or add a visit that was never entered. The screen asks for confirmation and the history marks it as late. Double booking is still refused. Visits from earlier days that are still `BOOKED` or `CHECKED_IN` are listed as unresolved |
| BR-18 | A service needs one room or none. If it needs one, the admin chooses which rooms suit it. The room must belong to the visit's branch. If the chosen one is taken, the app tries another that suits. A move checks again. When a service's needs change, existing visits are listed for review, not changed |
| BR-19 | A new clinic is `PENDING_SETUP` until its first admin accepts, then `ACTIVE`. Nobody can book in a pending clinic. An expired first invitation is replaced for the same clinic |

| ID | Invariant: always true | Enforced by |
|---|---|---|
| INV-01 | No request reads or changes another clinic's data | Membership check, row-level security, and foreign keys that include the clinic |
| INV-02 | A practitioner has at most one time-holding appointment at any moment, within a clinic | Database exclusion constraint |
| INV-03 | The same for a client | Database exclusion constraint |
| INV-04 | The same for a room or cubicle (from US-011) | Database exclusion constraint |
| INV-05 | Every change to an appointment writes one history record in the same transaction | Application service, checked by TC-06 |
| INV-06 | Repeating a request never creates a second appointment or client, and never applies a change twice | Unique request key, with a fingerprint of the request (§7.5) |
| INV-07 | Status follows the allowed changes only (§6.4) | Domain code |
| INV-08 | An active clinic always has an active admin. A pending invitation doesn't count | Application service, with the clinic row locked |
| INV-09 | A demo visitor can only reach their own temporary clinic | Application service |
| INV-10 | The app's database user can't change tables or bypass row security | Database roles, checked by TC-03 |
| INV-11 | The image that goes live is byte-for-byte the one that was tested | Deployment by digest |
| INV-12 | Every change to roles, access, services, practitioners, hours or rooms, and every operator command, writes one history record in the same transaction | Application service, checked by TC-06 |
| INV-13 | Clinic data is never read or written without a clinic set. The app raises an error instead of showing an empty result | One transaction wrapper, checked by TC-23 |
| INV-14 | A booking and an admin change that contradict each other can't both succeed, whichever comes first | Both lock the same row and check again after locking. TC-15 |

A freelance therapist who works at two clinics is two separate records. The clinics can't see each other's bookings, so the app doesn't detect that overlap. This is deliberate: warning about it would reveal one clinic's schedule to another.

### 5.3 Quality targets (all proposed)

| ID | Quality | Target | Checked by |
|---|---|---|---|
| NFR-01 | Speed | 95% of bookings and day views answered by the server within 500 ms, with 20 staff working at once | US-020 |
| NFR-02 | Waking from idle | Measure in US-003, then set a target. A launch page hosted outside the app shows "starting up" meanwhile, because a sleeping app can't | US-003 |
| NFR-03 | Accessibility | WCAG 2.2 AA on the happy path. Booking works by keyboard alone, and colour is never the only signal | Automated check plus a manual pass for each card |
| NFR-04 | Screens | Works from 375 px wide. Designed for a front desk computer. Current Chrome, Edge, Firefox and Safari | Playwright |
| NFR-05 | Language | English. Text kept in one place so Filipino can be added. 12-hour time, dates such as "Mon, 4 Jan 2027" | Review |
| NFR-06 | Recovery | Lose at most 15 minutes of data, and be back within 2 hours | US-019 |
| NFR-07 | Cost | Under the limit in CLR-04 | Monthly check |
| NFR-08 | Availability | Best effort. No promise is made to visitors | US-018 |

---

## 6. Domain design

### 6.1 Words used

| Term | Meaning |
|---|---|
| Organization | One clinic business, and the tenant. Screens say "clinic" |
| Branch | A location of a clinic, with its own time zone and hours |
| Practitioner | A person who can be booked. May or may not have a login |
| Member | A person with a login and a role in a clinic |
| Client | The person receiving care. The code and screens never say "patient", because the product also covers wellness providers |
| Service | Something that can be booked, with a usual length in minutes |
| Room | Anything booked as one unit: a room, a cubicle or a bed (BR-14) |

### 6.2 Logical data model (DGM-02, proposed)

```mermaid
erDiagram
    ORGANIZATION ||--o{ BRANCH : has
    ORGANIZATION ||--o{ MEMBER : has
    ORGANIZATION ||--o{ PRACTITIONER : has
    ORGANIZATION ||--o{ CLIENT : has
    ORGANIZATION ||--o{ SERVICE : offers
    APP_USER ||--o{ MEMBER : "signs in as"
    MEMBER |o--o| PRACTITIONER : "may be"
    PRACTITIONER }o--o{ SERVICE : performs
    PRACTITIONER ||--o{ WORKING_HOURS : follows
    BRANCH ||--o{ WORKING_HOURS : "sets where"
    BRANCH ||--o{ SCHEDULE_EXCEPTION : "closure or time off"
    BRANCH ||--o{ ROOM : has
    BRANCH ||--o{ APPOINTMENT : hosts
    CLIENT ||--o{ APPOINTMENT : attends
    PRACTITIONER ||--o{ APPOINTMENT : treats
    SERVICE ||--o{ APPOINTMENT : "is booked as"
    ROOM |o--o{ APPOINTMENT : "may use"
    SERVICE }o--o{ ROOM : "can use"
    ORGANIZATION ||--o{ INVITATION : sends
    ORGANIZATION ||--o{ AUDIT_EVENT : records
    APPOINTMENT |o--o{ AUDIT_EVENT : "is recorded in"
```

Each table is created by the first card that needs it, not up front. Every table except `app_user` and the sign-in session tables carries `organization_id` (in `organization` it is the row's own ID). `app_user` holds names and emails from every clinic, so the app reads it only through the current clinic's members, or for the signed-in person.

### 6.3 Data notes

| Data | Notes |
|---|---|
| Client | Full name (required), mobile number (stored as `+63…`), optional email. **Not collected:** birth date, address, diagnosis, photo, ID numbers |
| Clinic | Its status (BR-19), and an expiry time if it's a demo |
| Appointment | Keeps the service name as it was when booked, and its own length. Holds planned times only (D3) |
| Audit event | Who, when, what action, and old and new times or status. For client edits it records which fields changed, not the values. Also whether it was entered late, and the request key. "Who" can be a member, an operator or a scheduled job. The app can add records but never change or delete them |
| IDs | UUIDv7 made by the app, so they can't be guessed in sequence. Access never depends on an ID being secret |

### 6.4 Appointment status (DGM-03, proposed)

```mermaid
stateDiagram-v2
    [*] --> BOOKED
    BOOKED --> CHECKED_IN: check in, same day or late
    BOOKED --> CANCELLED: cancel with reason
    BOOKED --> NO_SHOW: after start time
    CHECKED_IN --> COMPLETED: complete
    CHECKED_IN --> CANCELLED: client leaves before treatment
    CHECKED_IN --> BOOKED: undo, same day or late
    NO_SHOW --> BOOKED: undo, same day or late
    COMPLETED --> [*]
    CANCELLED --> [*]
```

"Late" means within the 7 days of BR-17. `COMPLETED` and `CANCELLED` are final: a visit cancelled by mistake is booked again.

Undoing a no-show can fail, because the freed time may already be booked. The user then gets the normal "time is taken" message.

---

## 7. Architecture

### 7.1 Main decisions

| ID | Decision | Why | Not chosen |
|---|---|---|---|
| DEC-01 | **Modular monolith** with Spring Modulith. Four modules at first: `identity`, `clinic`, `clients`, `scheduling`. Three small modules are shared: `audit`, `database`, which holds the clinic wrapper (INV-13) and is the only one that may open a connection, and `web`, which gives every error the same form | One deployable, with boundaries checked by a test. A worker can be split out in US-025 | Microservices: no need for them |
| DEC-02 | **PostgreSQL 18**, Flyway migrations, JPA for ordinary records, SQL for open times and booking. US-001 has no ordinary records to edit, so JPA arrives with the first card that does | JPA suits simple records. Booking needs exact control of locks | PostgreSQL 19: preview on Azure |
| DEC-03 | **Shared tables with row-level security.** Every tenant table has `organization_id` and a policy. The setting is made once per transaction, in one place, and a missing setting is an error (INV-13) | Two independent barriers. A forgotten filter returns nothing instead of another clinic's data | A schema or database per clinic: many more migrations and connections. Application filters alone: one mistake leaks data |
| DEC-04 | **The database refuses double bookings** with an exclusion constraint. The app locks the practitioner row first | Tested in §7.4. The constraint guarantees it, and the lock keeps it fast | Checking first and then inserting: it failed in all 100 test rounds |
| DEC-05 | **One container** serves the web page and the API from one address | No CORS, one thing to deploy and roll back | Separate web hosting: revisit if the page needs its own release schedule |
| DEC-06 | **Tokens stay on the server.** The browser holds only a secure session cookie (the "backend for frontend" pattern). Sessions are stored in PostgreSQL | RFC 10017 ranks this pattern as the most secure of its three (EVD-09). Stored sessions survive restarts and sleeping | Tokens in the browser: easier to steal |
| DEC-07 | **Sign-in proves who you are. The app decides what you may do.** Roles live in the app's database | A role change takes effect at once, and the sign-in service can be swapped | Roles inside tokens |
| DEC-08 | **Azure Container Apps first, AKS in Phase 5** | Small, can sleep when idle, and enough for the MVP | AKS from the start: cost and effort before there's anything to run |
| DEC-09 | **No message broker until US-025.** Then an outbox table plus a worker, with Azure Service Bus only if it earns its place | The MVP has no background work that needs one | RabbitMQ: one more thing to run |
| DEC-10 | **OpenTelemetry everywhere, one backend per environment:** a local Grafana container, Application Insights on Container Apps, Prometheus and Grafana on AKS | The code stays the same while the backend changes | Running both stacks at once |
| DEC-11 | **A separate database role for each job:** migrations, app, operator and cleanup (§7.4) | Row security is forced on the table owner too. Migrations need to get past it, and the app never may. Tested | One owner role for everything: migrations silently change nothing. Letting the app bypass row security: one mistake leaks data |

These are easy to change later: DEC-05, DEC-08, DEC-09, DEC-10. These are hard to change after US-002: DEC-02, DEC-03, DEC-07, DEC-11.

### 7.2 Context and containers (DGM-04, proposed)

```mermaid
flowchart LR
    U[Clinic staff and demo visitors] -->|HTTPS| APP
    subgraph AZ[Azure resource group]
        subgraph APP[One container: Spring Boot]
            WEB[React page, static files]
            SEC[Sign-in, session, clinic check]
            MOD[Modules: identity, clinic, clients, scheduling, audit]
            WEB -->|JSON, same address| SEC
            SEC --> MOD
        end
        JOB[Migration and operator jobs, same image]
        DB[(PostgreSQL 18)]
        KV[Key Vault]
        AI[Application Insights]
    end
    SEC -->|OIDC| IDP[Entra External ID, or Keycloak locally]
    MOD -->|limited database user| DB
    JOB -->|a separate role per job| DB
    APP -->|managed identity| KV
    APP -->|OpenTelemetry| AI
```

### 7.3 Booking, step by step (DGM-05, proposed)

```mermaid
sequenceDiagram
    actor F as Front desk
    participant W as Web page
    participant A as API
    participant D as PostgreSQL
    F->>W: Book 9:00 with Ana
    W->>A: POST appointment, with request key
    A->>D: Signed in? Find this person's clinics
    alt Not a member of this clinic
        A-->>W: 404
    else Member
        A->>D: Begin, set the clinic, check membership and role
        A->>D: Lock practitioner, then client
        A->>D: Look up request key, after locking
        alt Key found, same request
            D-->>A: Existing appointment, as it is now
            A-->>W: 200, same appointment
        else Key found, different details
            A-->>W: 422 key_reused
        else New request
            A->>D: Check practitioner, service and client are still valid, then the date rules
            A->>D: Insert appointment
            alt Time already taken
                D-->>A: 23P01
                A->>D: Roll back
                A-->>W: 409 slot_taken
                W-->>F: That time was just taken. Choose another.
            else Key saved by another request meanwhile
                D-->>A: 23505 on the request key
                A->>D: Roll back, then read it in a new transaction
                A-->>W: 200 same appointment, or 422
            else Time is free
                A->>D: Insert history record, commit
                A-->>W: 201
                W-->>F: Booked
            end
        end
    end
```

If the answer is lost on the way back, the page sends the same request key again and gets the same appointment. If that appointment has since been moved or cancelled, the answer shows it as it is now. A retry never creates it again and adds no history record. The date rules run after the key lookup for the same reason: a booking made just before midnight must still be found by a retry just after it.

**The page waits 10 seconds for an answer.** A lost connection is tried again by itself, twice. After a full 10 seconds it isn't: the page says so, and pressing Book again sends the same key. An answer that arrives late is still reported, with its date, but it never closes a form that was cancelled or changed since.

**After any database error, the transaction is finished.** PostgreSQL refuses every later statement in it (`25P02`). So each retry or second look starts a new transaction, sets the clinic again, and sits outside the method that failed.

### 7.4 The booking table, tested

This DDL ran unchanged on PostgreSQL 18.7, and earlier on 19 (PGlite, in a browser). Azure's list for PostgreSQL 18 includes `btree_gist` (EVD-07). US-001 turns these tests into automated ones, and adds the `service` reference, the saved service name and the request fingerprint.

```sql
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE appointment (
  organization_id uuid NOT NULL,
  id              uuid NOT NULL,
  branch_id       uuid NOT NULL,
  practitioner_id uuid NOT NULL,
  client_id       uuid NOT NULL,
  request_key     uuid NOT NULL,
  starts_at       timestamptz NOT NULL,
  ends_at         timestamptz NOT NULL,
  during          tstzrange GENERATED ALWAYS AS (tstzrange(starts_at, ends_at, '[)')) STORED,
  status          text NOT NULL DEFAULT 'BOOKED'
    CHECK (status IN ('BOOKED','CHECKED_IN','COMPLETED','CANCELLED','NO_SHOW')),
  version         integer NOT NULL DEFAULT 0,
  PRIMARY KEY (organization_id, id),
  UNIQUE (organization_id, request_key),
  CHECK (ends_at > starts_at),
  FOREIGN KEY (organization_id, branch_id)       REFERENCES branch (organization_id, id),
  FOREIGN KEY (organization_id, practitioner_id) REFERENCES practitioner (organization_id, id),
  FOREIGN KEY (organization_id, client_id)       REFERENCES client (organization_id, id),
  CONSTRAINT appointment_practitioner_free EXCLUDE USING gist
    (organization_id WITH =, practitioner_id WITH =, during WITH &&)
    WHERE (status IN ('BOOKED','CHECKED_IN','COMPLETED')),
  CONSTRAINT appointment_client_free EXCLUDE USING gist
    (organization_id WITH =, client_id WITH =, during WITH &&)
    WHERE (status IN ('BOOKED','CHECKED_IN','COMPLETED'))
);

ALTER TABLE appointment ENABLE ROW LEVEL SECURITY;
ALTER TABLE appointment FORCE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON appointment
  USING      (organization_id = NULLIF(current_setting('app.organization_id', true), '')::uuid)
  WITH CHECK (organization_id = NULLIF(current_setting('app.organization_id', true), '')::uuid);
```

**What the tests showed (EVD-05):**

| Test | Result |
|---|---|
| Overlap for the same practitioner, or the same client | Refused, `23P01`, and the constraint name says which one |
| Back-to-back bookings, or an overlap with a cancelled one | Accepted |
| Repeated request key | Refused, `23505` |
| A client ID from another clinic | Refused by the foreign key, `23503` |
| Writing a row for another clinic | Refused by row security, `42501` |
| Reading with no clinic set | No rows. It fails safe |
| Policy written **without** `NULLIF` | **Error** on the next query over the same connection, because the setting returns to an empty string, not to null |
| 20 simultaneous bookings for one slot, 100 rounds, **check first, then insert** | **Every round ended with more than one booking** |
| Same race, constraint only | Always exactly one booking. But 19 of 2,000 requests failed as **deadlocks** (`40P01`), and the slowest took **19 seconds** |
| Same race, practitioner row locked first, plus the constraint | Always exactly one booking, no deadlocks, slowest 6 ms |

The three race tests above ran on PostgreSQL 16.2, with a simplified table that needed no extension.

**Added for r5, on PostgreSQL 18.7 with the full table:**

| Test | Result |
|---|---|
| 20 identical requests, 100 rounds, key checked only **before** locking (r4's sequence) | One booking each time, but the other **19 of 20 got an error** (`23505`) |
| The same, key checked **after** locking | One booking, and the other 19 got it back |
| Same key, but different practitioner and client | 100 of 2,000 requests still got `23505`, so the app must handle that error too |
| 20 different requests for one slot, locking practitioner and client. Also two practitioners and one client | Always exactly one booking. No deadlocks in 4,000 requests |
| Table owner updates or deletes 500 existing bookings, with row security forced | **0 rows changed, and no error** |
| Table owner adds seed rows | Refused, `42501` |
| Clinic set outside a transaction, then a query | 0 rows, and no error |
| Row lock (`FOR UPDATE`) by a user without `UPDATE` permission | Refused, `42501` |
| The role design below: migrations, clinic lookup, history and cleanup | Worked as described |
| An ordinary view, once its owner can bypass row security | **Showed every clinic's rows.** With `security_invoker = true`, only the current clinic's |
| Searching names with a trigram index, 80,000 clients | The index was ignored under row security |

**Database roles (DEC-11, proposed):**

| Role | Used by | May do | Bypasses row security? |
|---|---|---|---|
| Migrator | The migration job and seed data. Owns the tables | Change the schema and fill in data | Yes |
| App | The running app | Read and change rows of the clinic that is set. Add history, never change or delete it | **Never** |
| Operator | Operator commands | Create a clinic and its first invitation. No access to clients or appointments | No |
| Cleanup | The job that removes expired demos | Delete rows of expired demo clinics, limited by a policy | No |

The app never holds another role's password, on your computer either.

**Lookups that happen before a clinic is known.** There are three, and no others:

1. **My clinics.** Sets the signed-in user but no clinic, and returns only that person's memberships and clinics. Its policies work **only while no clinic is set**. PostgreSQL joins policies with OR, so otherwise a person's role in clinic 2 could be read while working in clinic 1.
2. **Invite link.** The link holds the clinic's ID and a random token. The app sets that clinic, then looks for the token's hash and nothing else.
3. **Starting a demo.** Creates a new clinic and sets it.

**What this means for the code:**

- One wrapper starts every clinic transaction: it sets the clinic, checks membership, and raises an error if no clinic is set. Turn off Spring's `open-in-view`, which allows reads after the transaction has ended.
- Every view uses `security_invoker = true`. Functions don't run with their owner's rights.
- A migration that changes data checks how many rows it changed, and starts with `SET LOCAL row_security = off`. The count alone isn't enough: under row security it also returns 0, so "0 of 0" looks right. With the setting, a user who can't bypass row security gets an error instead. Tested in TC-22.
- The race tests have a time limit. Without the row locks they still give right answers, but take minutes.
- Lock in a fixed order: practitioner, client, then room. When moving a booking between two practitioners, lock both in ID order. Admin changes lock the same rows, and both sides check again after locking (INV-14).
- Treat `40P01` as "try once more in a new transaction", then as a conflict. Never show it as a server error.
- PostgreSQL 18's shorter `WITHOUT OVERLAPS` syntax can't be used here, because it doesn't accept the `WHERE` part (EVD-06).
- Uniqueness and foreign key checks ignore row security (EVD-06), so every such constraint on clinic data must include `organization_id`. Otherwise an error could reveal another clinic's data.
- **If CLR-02 ever changes,** add a `lane` number to the practitioner constraint. A therapist who takes three clients at once has lanes 1 to 3.

### 7.5 API conventions

| Topic | Rule |
|---|---|
| Address | `/api/v1/orgs/{slug}/…`. The clinic is always visible in the address, so two tabs can show two clinics |
| Not your clinic | `404`, the same as if it didn't exist. A wrong role inside your own clinic gets `403` |
| Errors | RFC 9457 problem details with a stable `code`: `slot_taken`, `client_busy`, `room_taken`, `outside_hours`, `invalid_transition`, `stale_version`, `key_reused`, `validation_failed`, `not_found`, `internal_error`. `validation_failed` is a `400` and lists each field with a reason, such as `startTime` and `start_not_on_half_hour`. It is also the code of `405`, `406` and `415`, for a wrong method or format. Those are refused before anything runs, so nothing is saved. Values that were sent are never repeated |
| Dates and times | Sent as the branch's own date and time (`2027-01-04`, `09:30`), because that's what staff type. Answers show the same time with its offset (`2027-01-04T09:30:00+08:00`), so they are exact too |
| Editing | The page sends `If-Match` with the version it read. If someone else changed the record first: `412 stale_version` |
| Retrying | `Idempotency-Key` header on every request that creates or changes something. The app saves a fingerprint of the sender and details. The same key and details return the first result. The same key with other details gets `422 key_reused`. Bookings and clients keep the key on their own row. A change to an existing appointment keeps it on its history record, and the key is checked before `If-Match`, so retrying a move that worked isn't reported as someone else's change |
| Status changes | One endpoint per action, such as `POST …/appointments/{id}/check-in`. There is no "set status" endpoint |
| Contract | An OpenAPI file in the repository. It's written by hand. The page's types are generated from it. Tests compare its operations with the code's and check every real request and answer against it, so CI fails if they disagree |
| Lists | A day view is naturally limited. Client search returns 20 at a time |
| Caching | Answers with clinic data are sent with `Cache-Control: no-store` |

### 7.6 Who may do what (MVP)

| Action | Admin | Front desk | Practitioner |
|---|---|---|---|
| See a branch's day | Yes | Yes | Own appointments only |
| Book, move, cancel, check in, mark no-show | Yes | Yes | No |
| Complete | Yes | Yes | Own appointments only |
| Record a visit late (BR-17) | Yes | Yes | No |
| Register, find and edit clients | Yes | Yes | No. Sees the name on their own appointments |
| See an appointment's history | Yes | Yes | No |
| Manage services, hours, rooms, branches, staff | Yes | No | No |

### 7.7 Versions

Latest releases read from npm, Maven Central, GitHub and nodejs.org on 2026-12-31, unless noted. Check again when a card starts.

| Area | Choice | Latest seen | Note |
|---|---|---|---|
| Language | Java 25 LTS | not checked | Long-term support release |
| Framework | Spring Boot 4.2 | 4.2.1 | Free support to Dec 2027. Support for 4.0 ended 31 Dec 2026 (EVD-02) |
| Modules | Spring Modulith 2.2 | 2.2.0 | Built against Boot 4.2 (EVD-04) |
| Database | PostgreSQL 18 | 18.7 | 19 is out, but preview on Azure |
| Migrations | Flyway, version managed by Boot | 13.15.0 | Boot 4.2.1 uses 12.11.0, and `compose.yaml` uses the same version. Update both together |
| Page | React 19, TypeScript 7, Vite 8 | 19.3.1, 7.1.2, 8.4.6 | Node 26 LTS, build only. Maven downloads it, so the version is the same everywhere |
| Page lint | Oxlint | 1.100.0 | `typescript-eslint` doesn't support TypeScript 7 yet |
| Page libraries | React Router, TanStack Query, Tailwind CSS 4, shadcn/ui | 8.5.5, 5.109.0, 4.3.5 | React Hook Form and Zod arrive in US-004. shadcn/ui waits for the first control the browser doesn't have, because US-001 needs only standard ones. **Zustand dropped** until something needs it |
| API types | `@hey-api/openapi-ts` | 0.99.0 | Only used while building. In its own folder, because it needs TypeScript 5. Three of its inner packages are replaced with fixed versions. `openapi-typescript` is no longer maintained |
| Tests | JUnit, Testcontainers 2, Vitest, Playwright, k6 | Testcontainers 2.0.5, Vitest 5.1.2, Playwright 1.66.1 | React Testing Library with Vitest, for page components. `BrowserIT` starts the app and runs Playwright during `./mvnw verify`, in Chrome, Firefox and Safari's engine |
| Local sign-in | Keycloak 26 | 26.8.4 | |
| Infrastructure | Terraform with `azurerm` 5 | 1.17.3 | `azurerm` 5.0.0 appears in the provider's current docs |
| Kubernetes | Helm 4, Argo CD 3.6 | 4.3.3, 3.6.7 | Argo CD has used Helm 4 since 3.5 |

---

## 8. Engineering and delivery

### 8.1 Repository

```text
dasurvia/
├── README.md                 # what it is, how to run it, demo steps
├── CLAUDE.md                 # rules for AI agents (AGENTS.md points here)
├── compose.yaml              # PostgreSQL 18, later Keycloak and Grafana
├── db/                       # database users and sample clinics for your computer
├── backend/                  # Maven: one Spring Boot app, one package per module
├── frontend/                 # Vite app, built into the backend image
├── api/openapi.yaml
├── infra/
│   ├── bootstrap/            # one-time: Terraform state storage, GitHub trust (US-003)
│   └── terraform/
├── deploy/                   # Phase 5: Helm chart and Argo CD files
├── docs/
│   ├── dasurvia-implementation-plan.md   # this file
│   ├── adr/                  # one short file per accepted decision
│   └── runbooks/             # added by the card that needs each one
└── .github/workflows/
```

Folders appear when a card needs them.

### 8.2 Tests

| ID | What it proves | How | From |
|---|---|---|---|
| TC-01 | The happy path works in a browser | Playwright, extended by each Phase 2 card | US-001 |
| TC-02 | Simultaneous bookings leave exactly one | 20 threads against real PostgreSQL. No server errors allowed | US-001 |
| TC-03 | Clinics can't reach each other. (a) Every endpoint is called with another clinic's IDs and returns 404. (b) A catalogue query fails if any table with `organization_id` lacks a forced policy, or any view lacks `security_invoker`. (c) The app's database user can't bypass row security | Integration tests. (a) reads the list of endpoints, so new ones are covered automatically | US-001 for (b) and (c), US-002 for (a) |
| TC-04 | Open times are right | Hand-worked examples plus random schedules checked against the rules | US-005 |
| TC-05 | Status changes follow §6.4 | A test for every pair of statuses, allowed and not | US-006 |
| TC-06 | Every change writes one history record, and a retry adds none | Integration | US-001, admin changes from US-009 |
| TC-07 | Each role can do only what §7.6 allows | One test per cell in the table | US-002, grows |
| TC-08 | Modules respect their boundaries | Spring Modulith check | US-001 |
| TC-09 | The page is accessible | Automated check in Playwright, plus a keyboard pass by hand | US-001 |
| TC-10 | Yesterday's app works with today's schema | Run the previous image's smoke tests on the new schema | US-003 |
| TC-11 | It holds up under load | k6 | US-020 |
| TC-12 | Retries are safe | 20 identical requests at once. Same key with other details. Answer lost after saving. Retry after a move or cancellation | US-001, US-004 and US-007 for their own requests |
| TC-13 | The clinic setting never leaks between requests | One database connection reused across two clinics, after success, error and rollback, with a person who belongs to both | US-001, US-002 |
| TC-14 | Dates and lengths at the edges | `:00` and `:30` starts, midnight, 29 February, exactly 12 months, a branch in a zone with daylight saving | US-001 |
| TC-15 | A booking and an admin change at the same moment | Deactivating a practitioner, service or room, or changing who performs what, against a booking. Both orders | US-009, US-011 |
| TC-16 | Rooms suit the service | Two bookings after the last suitable room, a move, a change of needs | US-011 |
| TC-17 | Invitations and the last admin | Expired, reused, cancelled, and two people accepting at once | US-012 |
| TC-18 | A shared computer shows nothing from the last person | Playwright: sign out, change user, Back button, several tabs, idle day board | US-002, US-015 |
| TC-19 | A failed migration can be recovered | Break one on purpose and follow the runbook | US-003 |
| TC-20 | Demo clinics expire | Controllable clock, job stopped, and after a restore | US-016, US-019 |
| TC-21 | An outage leaves no half-saved work | Stop the database or sign-in service mid-task | US-018 |
| TC-22 | Migrations work on real rows | Run every migration against a database that already holds two clinics, and compare row counts | US-001 |
| TC-23 | A missing clinic setting is an error | Call the data layer without it, and expect a failure, not an empty list | US-001 |
| TC-24 | Late entries follow BR-17 | Day 7 and day 8, a taken slot, and the late mark in the history | US-006 |

Rules: tests use a controllable clock. Tests use real PostgreSQL, never an in-memory substitute. A flaky test is fixed or removed within a week, never retried until it passes.

### 8.3 Pipeline

The repository is public, so all of this is available without a paid GitHub plan (EVD-10).

| Step | Tool | From |
|---|---|---|
| Build, lint, tests | Maven, Vite, GitHub Actions | US-001 |
| Protect `main`: changes arrive by pull request with green checks | GitHub branch protection | US-001 |
| Secret scan, blocking a push that contains one | GitHub secret scanning, plus gitleaks in CI | US-001, switched on before the first code push |
| Code scan | CodeQL | US-001 |
| Dependencies | Dependabot and dependency review | US-001 |
| Image scan and parts list (SBOM) | Trivy or Grype, and Syft | US-017 at the latest |
| Terraform scan | Trivy or Checkov | US-003 |
| Approve a release | GitHub required reviewers | US-017 |

- **Pull requests from strangers** run with no secrets and a read-only token, and need your approval to run at all. `pull_request_target` is not used.
- **Actions are pinned to a full commit SHA.** Attackers moved version tags in the Trivy incident, and people who had pinned to a safe commit were not affected (EVD-11).
- **No stored cloud passwords.** GitHub signs in to Azure with short-lived tokens (OIDC). Pull requests can plan but not apply.
- **Signing.** Cosign without stored keys. It writes the repository and workflow name to a public log, which is fine for a public repository. *From general knowledge; confirm in US-017.*
- **Block or warn.** New critical findings with a fix available block the merge. Exceptions are written down with an expiry date.

### 8.4 Environments and releases (DGM-06, proposed)

```mermaid
flowchart TD
    PR[Pull request] --> CI[Build, test, scan]
    CI -->|merge| IMG[One image, stored by digest]
    IMG --> MIG1[Migrate staging]
    MIG1 --> STG[Staging, from US-017]
    STG --> SMK[Smoke tests and approval]
    SMK --> MIG2[Migrate live database]
    MIG2 --> LIVE[Live site: new revision, no traffic]
    LIVE --> CHK{Health and smoke checks}
    CHK -->|pass| SW[Send traffic to new revision]
    CHK -->|fail| OLD[Keep old revision]
    IMG -.->|Phase 5| GIT[Digest written to Git]
    GIT -.-> ARGO[Argo CD on AKS]
```

| Environment | Purpose | Data |
|---|---|---|
| Local | Daily work, with `docker compose up` | Seeded |
| CI | Fresh for every run | Created by tests |
| Live (`demo`) | The public site, from US-003 | Synthetic |
| Staging | Rehearsing a release, from US-017. A second database on the same server, to save money | Synthetic |
| AKS | Phase 5. Created for a session, then destroyed | Synthetic |

**Database changes** run as a separate job before the new version starts, using a database user the app doesn't have. A change that removes or renames something takes two releases: add the new form, then remove the old one after nothing uses it. That's what makes rolling back the app safe. It doesn't undo data changes; that needs a restore (US-019).

**From US-003 on:**

- Every change to the schema or a business rule says whether the previous version can still write valid data. A new required rule, such as rooms in US-011, is the usual trap.
- Deployments and migrations run one at a time, in merge order.
- The new revision is tested through a revision label, whose address stays the same and is registered with the sign-in service (EVD-18).

### 8.5 Cost

Facts checked 2026-12-31 (EVD-08). I didn't find current prices, so **no peso estimate is given**. Get one from the Azure calculator before US-003.

| Item | Free allowance | What to watch |
|---|---|---|
| Container Apps | 180,000 vCPU-seconds, 360,000 GiB-seconds and 2 million requests a month, always | At 0.5 vCPU and 1 GiB, that's about **100 running hours a month**. The app must sleep when idle |
| PostgreSQL | 750 hours a month of a B1MS server, 32 GB, for a new account's first 12 months | Enough for one server. It's **billed after 12 months** or when a second server runs |
| Container registry | One Standard registry for the first 12 months | Billed after that |
| Entra External ID | Core offering free for the first 50,000 monthly users | Premium features are charged |
| AKS | The management layer is free | The machines are billed. **Destroy after each session** |
| Logs | Varies by feature | Set a daily limit |

- **An open day board can keep the app awake.** At about 100 free hours a month, one tab left open could use them up in just over four days. US-015 pauses it.
- **A budget is not a limit.** Azure checks budgets about once a day and only sends alerts.
- **Put the 12-month date in your calendar** on the day the account is created.
- **Don't create the Azure account before US-003.** The free 12 months start with it.
- **Tear down with one command.** `terraform destroy` must work from US-003 on, and it's tested there.
- **Region.** Southeast Asia (Singapore) is the first choice. One user report says it lacks the small Postgres size for some accounts, so check before writing Terraform (EVD-16). Malaysia West and Indonesia Central list that size but offer no geo-redundant backup.

### 8.6 What works without spending

| Work | Free, on your computer or GitHub | Needs a spending limit |
|---|---|---|
| Phases 1 to 3 | All features, the demo clinic included | US-003, and opening the demo to visitors |
| US-017 Releases | Versions, parts list, signing, approval, promotion and rollback between two local environments | The same on Azure |
| US-018 Alerts | Dashboard, traces and alerts in a local Grafana | Outside checks of the live site |
| US-019 Restore | Restore drill on local PostgreSQL | Restore on Azure |
| US-020 Load | Comparisons on your computer | Numbers that mean something for the live site |
| US-021 to US-023 Kubernetes | All three on a local `kind` cluster, including Argo CD | AKS |

So a missing budget never stops the project. The case study must say plainly which results came from a local machine.

---

## 9. Phase 1: First booking

**Goal:** the thinnest possible path through every layer, with the two rules that matter most already enforced. It runs on your computer.

Sizes are relative: S, M or L.

### 9.1 US-001: Book an appointment and see it on the day's list

*As front desk staff, I want to book a client at a time and see it in the day's list, so that nobody is booked twice.*

**Size** L, because it sets up the project. **Depends on** nothing open. **Covers** REQ-01, REQ-02, INV-01 (database part), INV-02, INV-03, INV-05, INV-06 (booking), INV-10, INV-13.

**Seed data:** two made-up clinics. Each has one branch, two practitioners, two services and five clients.

```text
┌ Alon Rehab (sample) · Main branch ───────────────────────┐
│ ◀  Mon, 4 Jan 2027  ▶                  [ Book a visit ]  │
├──────────────────────────────────────────────────────────┤
│  9:00 – 10:00 AM   Client A     Therapy session   Ana    │
│ 10:00 – 10:30 AM   Client B     Assessment        Ana    │
│                                                          │
│ Book a visit                                             │
│  Client [ Client C ▾ ]    Service [ Assessment ▾ ]       │
│  With [ Ana ▾ ]  Time [ 9:30 AM ]  Length [ 45 min ]     │
│  ⚠ Ana already has a visit at that time.   [ Book ]      │
└──────────────────────────────────────────────────────────┘
```

**Four checkpoints.** Still one card, with a pause to review after each: (1) project and pipeline, (2) database, roles and race tests, (3) booking API, (4) page and browser tests.

| Checkpoint | State |
|---|---|
| 1. Project and pipeline | Built, reviewed and approved 2026-12-31. The pipeline hasn't run on GitHub, because nothing is pushed |
| 2. Database, roles and race tests | Built, reviewed and approved 2026-12-31. Includes the booking sequence of §7.3, because the race tests need it |
| 3. Booking API | Built, reviewed and approved 2026-12-31 |
| 4. Page and browser tests | Built, reviewed and approved 2026-12-31. The keyboard pass by hand (TC-09) is still to do |

**Work inside this card**

- [x] **Project:** Maven wrapper, Spring Boot app, Vite app built into it, `compose.yaml`, README, `CLAUDE.md`, a health endpoint, and the US-001 rows of the pipeline in §8.3. Keep the README's licence notice (CLR-14).
- [x] **Data:** migrations for organization, branch, practitioner, service, client, appointment and audit event. The migrator and app roles from §7.4. Row security on every clinic table. The app can add history records but not change or delete them.
- [x] **Rules:** `scheduling` module with BR-01 to BR-05, BR-15 and BR-16, the sequence in §7.3 and the lock order in §7.4. The transaction wrapper that sets the clinic (INV-13).
- [x] **API:** `GET …/appointments?branch=&date=`, `POST …/appointments`, and one endpoint for the form's choices.
- [x] **Page:** day list, previous and next day, booking form. States for loading, empty, error and time taken.
- [x] **Temporary sign-in:** a fixed local user for clinic 1. The app listens on `127.0.0.1` only. US-002 deletes it (DEBT-01).
- [ ] **Tests:** TC-01, TC-02, TC-03 (b) and (c), TC-06, TC-08, TC-09, TC-12, TC-13, TC-14, TC-22, TC-23. All automated parts pass. Still open: the keyboard pass by hand in TC-09.

**Accept when**

1. Given Ana is free at 9:00, when I book a 60-minute service, then the list shows 9:00–10:00 with client, service and practitioner. The length starts at the service's usual one, and changing it to 90 minutes books 9:00–10:30.
2. Given Ana is booked 9:00–10:00, when I book her at 9:30, then it's refused, the message says why, and what I typed is kept.
3. Given the same booking, when I book Ana at 10:00, then it's accepted.
4. Given a client is booked at 9:00 with Ana, when I book them at 9:30 with Ben, then it's refused.
5. When 20 requests for one slot arrive together, then exactly one succeeds and the other 19 get `409`. None get `500`.
6. When 20 identical requests with the same key arrive together, then one appointment exists and all 20 answers show it. The same key with other details gets `422`.
7. When a query runs with no clinic set, then the database returns nothing and the app raises an error. It never shows an empty day.
8. Every booking has one history record. A retry adds none, and the app's database user can't change or delete history.
9. The form works with the keyboard alone at 375 px and 1280 px.
10. When I choose 9:07, or a visit that would pass midnight, then it's refused with a clear message. The form offers only `:00` and `:30`.
11. When a migration runs on a database that already holds bookings, then it changes the rows it should.

**Left for later:** real sign-in, new clients, suggested times, changing or cancelling.

**Demo:** run `docker compose run --rm migrate`, start the app, book, try to double-book, and run the race test.

### 9.2 US-002: Sign in and see only your own clinic

*As a staff member, I want to sign in and reach only my clinic, so that client information stays private.*

**Size** M. **Depends on** US-001, CLR-06. **Covers** REQ-03, INV-01.

**Work inside this card**

- [ ] **Local sign-in:** Keycloak in `compose.yaml` with sample users: front desk at clinic 1, front desk at clinic 2, and one person who belongs to both.
- [ ] **Data:** `app_user` (identified by issuer and subject, never by email), `member` with a role, and session tables. PostgreSQL leaves row contents out of errors only where row security applies, so for `app_user` turn off `logServerErrorDetail` in the driver, or names could reach the logs.
- [ ] **Finding my clinics:** this lookup runs before any clinic is chosen, so the normal policy would return nothing. `member` and `organization` get a second, read-only policy for the signed-in user's own clinics, which works only while no clinic is set (§7.4). Without it, the shortcut is to bypass row security, which breaks INV-10.
- [ ] **Rules:** membership and role are read on **every** request, so removing someone works at once. Remove the temporary user.
- [ ] **Session:** cookie that is `Secure`, `HttpOnly` and `SameSite`, with a `__Host-` name. CSRF protection. Proposed limits: 30 minutes idle, 12 hours in total. **Only a person's own actions count as activity.** Automatic refreshes don't extend the session.
- [ ] **Page:** sign in, sign out, clinic switcher for people with more than one, "you don't belong to a clinic yet" page, and a session-ended message.
- [ ] **Shared computer (D4):** an unfinished form comes back only after the same person signs in to the same clinic and access is checked again. If that can't be done safely, drop it. Signing out or changing user clears the form and all loaded data, in every open tab. Loaded data is kept per user and clinic.
- [ ] **Security notes:** a one-page threat review of sign-in, sessions and clinic separation.
- [ ] **Tests:** TC-03 (a), TC-07, TC-13, TC-18, CSRF, expired session.

**Accept when**

1. Given I work at clinic 1, when I sign in, then I see clinic 1's day.
2. Given I work at clinic 1, when I request any clinic 2 address or ID, then I get `404`, whether or not it exists.
3. Given I belong to both, when I open each in its own tab, then each tab shows its own clinic.
4. Given my access is removed while I'm signed in, when I make my next request, then it's refused.
5. When I sign out, then the old cookie no longer works.
6. When a request arrives without CSRF protection, then it's refused.
7. Given my session ended mid-form, when I sign in again, then the form is back. When someone else signs in, then it's gone, and the Back button shows nothing of mine.
8. Given my role differs between two clinics, then each clinic uses only its own role.
9. When a page only refreshes itself for 30 minutes, then the session still ends.

**Left for later:** inviting staff (US-012), other roles' screens, the cloud sign-in service.

**Demo:** sign in as each user, then paste one clinic's address into the other's session.

> **Milestone M1.** A signed-in user books safely, on your computer, and every change is checked by a public pipeline.

---

## 10. Phases 2 and 3: the rest of the MVP

These cards are complete enough to order and size. Write out the full checklist when a card is next.

### 10.1 Phase 2: One clinic day

#### US-004: Register a client and find them again

- **Size** M. **Depends on** US-002. **Covers** REQ-05, BR-12.
- **Data and rules:** contact fields, mobile numbers stored in one format, duplicate warning, and name search that ignores case and accents. Row security ignores a trigram index (§7.4), so index by clinic first and measure before adding more.
- **API and page:** register, edit and search. Search is a POST, so names never appear in web addresses or logs. A client can be registered from inside the booking form.
- **Accept when:** (1) a new client can be registered and booked without leaving the form. (2) `0917…` and `+63917…` count as the same number. (3) a likely duplicate shows a warning, and I can continue. (4) typing part of a name finds the client, and "pena" finds "Peña". (5) clinic 2's clients never appear. (6) a double click or retry registers one client. (7) if registering works but the time was just taken, the client is kept and stays selected.
- **Left out:** merging, deleting, imports, second contact, notes.

#### US-005: Pick from open times

- **Size** M. **Depends on** US-001, CLR-10. **Covers** REQ-06, BR-06, BR-13, BR-16.
- **Data and rules:** weekly hours per practitioner and branch, seeded until US-010. Open times are hours minus bookings, where the whole visit must fit.
- **API and page:** choose service, length, practitioner (or "anyone") and day, then tap a time. Changing the length refreshes the times. If the time was just taken, the list refreshes.
- **Accept when:** (1) hours of 9–12 with a booking at 10–11 offer a 60-minute visit at 9:00 and 11:00 only. With opening at 8:45, the first time is 9:00. (2) a 90-minute visit that day has no open time, and the page says so. (3) "anyone" shows who is free. (4) booking outside hours asks me to confirm, and the history records it. (5) times are right when my computer is in another time zone. (6) TC-04 passes.
- **Left out:** lunch breaks and closures (US-010), rooms, clean-up time, "next available" across days.

#### US-006: Check in, complete, or mark a no-show

- **Size** M. **Depends on** US-001. **Covers** REQ-07, BR-04, BR-08, BR-17, INV-07.
- **Rules:** the status diagram in §6.4, including undo and late entries.
- **API and page:** one button for the next likely step, others in a menu. After completing, **Book next visit** opens the form with client, service and practitioner filled in, one week ahead. Unresolved visits from earlier days are listed at the top.
- **Accept when:** (1) a client can go from booked to checked in to completed. (2) buttons that aren't allowed don't appear, and calling them directly gets `409`. (3) a no-show frees the time. (4) undoing a no-show whose time is now taken is refused with a clear message. (5) two people acting on the same appointment get one success and one "this changed, here's the latest". (6) TC-05 and TC-24 pass. (7) a walk-in who arrives at 9:01 for a 9:30 visit can be checked in at once. (8) after a day offline, staff can record yesterday's visits as completed, and the history says they were entered late. (9) nothing becomes a no-show by itself.
- **Left out:** confirmation calls, reopening a completed visit.

#### US-007: Move or cancel an appointment

- **Size** M. **Depends on** US-005, US-006. **Covers** REQ-08, BR-07, BR-09.
- **Rules:** a move is one change, so the old time is never lost if the new one fails. Changing the length follows the same path.
- **API and page:** move by picking a new open time or practitioner. Cancel with a reason. Cancelled visits are hidden behind a filter.
- **Accept when:** (1) after a move, the old time is open again and the history shows both times. (2) a move to a taken time changes nothing. (3) a visit can move to a time that overlaps its own old time. (4) a completed visit can't move. (5) cancelling needs a reason. (6) a checked-in visit can be made longer, unless it would run into the next booking or past midnight. (7) retrying a move that already worked shows the moved visit, not an error.
- **Left out:** drag and drop, moving a whole day, cancellation fees.

#### US-008: See my own day as a practitioner

- **Size** S. **Depends on** US-002, US-006. **Covers** REQ-09.
- **Data and rules:** link a member to a practitioner, seeded until US-012. The server filters the list.
- **Page:** a phone-friendly list of today's visits, with Complete.
- **Accept when:** (1) Ana sees only her own visits. (2) she can complete hers but not Ben's. (3) she can't open the client list. (4) it's comfortable to use at 375 px.

> **Milestone M2: the critical happy path is complete.** US-001, US-002 and US-004 to US-008 are done. This is a safe place to stop, and the best time for others to try the app.

### 10.2 Phase 2b: Go online

This phase starts when CLR-04 has a limit. Until then, go straight on to Phase 3 and come back later.

#### SPK-01: Does one app work with both sign-in services?

**Before** US-003. **Limit:** two sessions. **Code:** thrown away. **Needs** permission to create a free Entra tenant.

**Before starting:** M2 is complete.
**Question:** can the US-002 app sign in through Entra External ID with configuration changes only?
**Success:** sign-in, sign-out and a stable user ID all work, with no provider-specific code. Signing in also works at a revision label's address, and for a test account used by the pipeline.
**If not:** record what differs, then choose between a small adapter and hosting Keycloak.

#### US-003: Use the app at a real web address

*As a reviewer, I want to open the app in my browser, so that I can see it's really running. As its operator, I want a merge to deploy itself.*

**Size** L. If it's too big, deploy by hand first and automate second. **Depends on** M2, SPK-01, **CLR-04 (spending approval)**. **Covers** REQ-04, NFR-02.

**Work inside this card**

- [ ] **Before starting:** record a cost estimate, the monthly limit and what happens if it's passed. Check the region offers the small Postgres size.
- [ ] **Bootstrap, once, by hand:** storage for Terraform state and the trust between GitHub and Azure. Written as a script and a runbook.
- [ ] **Terraform:** resource group, registry, Container Apps, PostgreSQL 18 with `btree_gist` allowed, Key Vault, Application Insights, a budget alert and a daily log limit.
- [ ] **Identity:** the app reaches the registry, Key Vault and database through a managed identity, without passwords where supported. Create the roles in §7.4, and confirm Azure lets the migrator bypass row security (EVD-17).
- [ ] **First clinics online:** an operator command creates a sample clinic, a separate test clinic, and their members. Screens for this come in US-012 and US-013.
- [ ] **Image:** small base, not running as root. Test Java's AOT cache for faster waking.
- [ ] **Deploy:** on merge, build, scan and push, run the migration job, start the new revision, smoke test it through its label address, then switch traffic. One deployment at a time.
- [ ] **Test sign-in:** the pipeline signs in as a test account that belongs only to the test clinic. Its password is kept as a protected secret of the live environment, and pull requests can't read it. The test clinic is open all day, and each run picks any open time, so runs don't clash. Its visits stay in that clinic.
- [ ] **Behind Azure's proxy:** the app reads the forwarded address and scheme, so sign-in returns to `https` and later limits see the visitor's address.
- [ ] **Safety:** security headers and HTTPS. The database isn't open to the internet, or the exception is written down. Access is limited to sample users.
- [ ] **Recovery (D8):** break a migration on purpose and recover. Run TC-10. Check that a backup exists and can be restored once.
- [ ] **Launch page:** a small static page hosted outside the app, for example on GitHub Pages. It wakes the app, shows "starting up", then opens it.
- [ ] **Visibility:** logs with a request ID and no client details, plus the deployed commit shown at `/version`.
- [ ] **Runbooks:** deploy, roll back, failed migration, tear down.

**Accept when**

1. When a change is merged, then it's live with no manual steps, and `/version` shows the new commit.
2. Given a build whose smoke test fails, when it deploys, then the old version keeps serving.
3. The happy path test passes against the live address.
4. No cloud password is stored in GitHub or the repository. The only stored secret is the test account's, which can reach only the test clinic.
5. `terraform destroy` followed by `apply` rebuilds everything, and the time is recorded. The runbook says how to keep a backup first.
6. The time to wake from idle is measured and recorded.
7. The logs of a full booking contain no client name, number or email.
8. The previous version still books correctly on the new schema, and a failed migration was recovered by following the runbook.
9. A visitor who arrives while the app sleeps sees the launch page, not a blank tab.

**Left for later:** staging, signing, dashboards, custom domain, public demo.

**Demo:** merge a visible text change and watch it go live.

> **Milestone M2b.** A booking works on the internet, from an automated pipeline.

### 10.3 Phase 3: A clinic runs itself

These cards replace seed data with screens. Apart from the dependencies listed, they can be built in any order.

#### US-009: Manage services and practitioners

- **Size** M. **Depends on** M2. **Covers** REQ-10, BR-03, BR-10, INV-12, INV-14.
- **Slice:** add, edit and deactivate, and choose who performs what. The booking form offers only valid pairs.
- **Accept when:** (1) a new service can be booked right away. (2) changing the usual length from 60 to 45 minutes leaves existing visits as they are. (3) deactivating someone with future visits is refused and lists them. (4) front desk staff can't open these screens. (5) TC-15 passes. (6) each change writes a history record.

#### US-010: Set hours, closures and time off

- **Size** L. **Depends on** M2. **Covers** REQ-11, BR-11, INV-12.
- **Slice:** weekly hours with breaks, branch closures, and a practitioner's time off. If it's too big, do weekly hours first.
- **Accept when:** (1) a lunch break removes those open times. (2) a holiday closure leaves no open times that day. (3) adding time off over existing visits lists them and changes none. (4) a therapist's hours can't overlap across two branches. (5) a visit booked while a closure is being saved still shows up in the affected list.
- **Left out:** automatic holiday lists, leave approval, rotating shifts.

#### US-011: Never double-book a room or cubicle

- **Size** M. **Depends on** US-009. **Covers** REQ-12, INV-04, INV-14, BR-14, BR-18.
- **Slice:** the admin lists what can be booked, each with a name and a type (room, cubicle or bed), and chooses which of them suit each service that needs one. The app picks a free one that suits, and staff can change it.
- **Accept when:** (1) two visits can't share a cubicle at once, even when booked at the same moment. (2) two visits can use two cubicles in the same area at once. (3) with nothing free, the time isn't offered. (4) a service that needs no room is unaffected. (5) existing visits still work after the change. (6) if only Cubicle A has the machine a service needs and A is taken, the time isn't offered, even with B free. (7) TC-16 passes.
- **Left out:** booking a whole room that is also listed as cubicles, and linking two visits for a couple, machines that move between rooms, and rooms limited to certain practitioners. All can be added later.
- **Note:** this is the first change to a table that already holds bookings, so it's good practice for §8.4.

#### US-012: Invite staff and remove access

- **Size** M. **Depends on** M2. **Covers** REQ-13, INV-08, INV-12.
- **Slice:** the admin creates a one-time link that expires in 7 days and sends it themselves. No email service is needed. An invitation can be cancelled or replaced. Roles can be changed and access removed. The admin can link a member to a practitioner, which gives them "My day" (US-008).
- **Lost access:** a person who can't sign in uses the sign-in service's own recovery first. If a clinic has no admin who can get in, the operator replaces one with a command that is recorded and never opens client data. **Before building this,** decide who may ask for it and what proof is needed.
- **Accept when:** (1) an invited person signs in and has the chosen role. (2) a used or expired link fails safely. (3) removed staff lose access on their next request, and their past actions keep their name. (4) the last admin can't be removed, even if two admins remove each other at the same moment. (5) two people using one link at once give one member. (6) removing a practitioner's login leaves their future visits in place and lists them. (7) a newly linked practitioner sees their own day.

#### US-013: Add a clinic and a branch

- **Size** M. **Depends on** US-009, US-010, US-012. **Covers** REQ-14, BR-19.
- **Slice:** the operator runs a command that creates a clinic and prints the first admin's invite link. A guided first-time setup covers branch, service, practitioner and hours. The operator step has no screen on purpose (GAP-32).
- **Accept when:** (1) a new clinic goes from nothing to its first booking with no seed data. (2) a second branch has its own day view and hours. (3) a therapist can't be in two branches at once. (4) running the command twice doesn't create two clinics. (5) nobody can book until the first admin accepts. (6) an expired first link can be replaced without a second clinic.

#### US-014: See who changed an appointment

- **Size** S. **Depends on** M2. **Covers** REQ-15.
- **Slice:** a history panel that shows who, what and when, in plain words. The records exist since US-001.
- **Accept when:** (1) booking, moving and cancelling appear in order with names and times. (2) late entries are marked as late.
- **Left out:** a screen for access and setup changes. They are recorded (INV-12) and can be read by the operator.

#### US-015: See the whole branch's day at a glance

- **Size** M. **Depends on** M2. **Covers** REQ-02.
- **Slice:** one column per practitioner, time down the side. Tapping an open space starts a booking. The list view stays for phones and screen readers.
- **Accept when:** (1) gaps are easy to see. (2) a booking made on another computer appears within 30 seconds. (3) everything on the board can also be done from the list, by keyboard. (4) refreshing pauses when the tab is hidden, or after 10 minutes without use, and the page says so. (5) refreshing never extends a session (US-002).

#### US-016: Try the demo safely

*As a visitor, I want to try the app without an account, so that I can judge it in two minutes.*

- **Size** M. **Depends on** M2. Opening it to visitors also needs US-003. **Covers** REQ-16, INV-09.
- **Slice:** "Try the demo" creates a private clinic with sample data, signs the visitor in, and deletes it after 24 hours. Names are generated and contacts come from a fixed sample list (D9). A scheduled job deletes expired clinics with the cleanup role, because the app may be asleep. It also shows tenant isolation at work.
- **Accept when:** (1) a visitor reaches a populated day view in one tap. (2) two visitors never see each other's input. (3) an expired clinic can't be opened, even if the job hasn't run yet. The job then deletes it fully, history included, and can be run again safely. (4) creation is limited per address and in total. (5) every page says the clinic is made up and asks visitors not to enter real details. (6) demo sign-in can be turned off by a setting and can't reach any other clinic.

> **Milestone M3, REL-001: the MVP.** Before publishing:
> - US-009 to US-016 are done.
> - All tests pass, on the live site if US-003 is done.
> - If US-003 is done, Application Insights shows the live site's health, errors and speed.
> - Anyone can run the demo from the README. A short recording stands in for the live site until then.
> - Three people have tried the happy path (OBJ-01).
> - The name has been checked.
> - The first case study is written: what it is, the diagram, the booking race and its fix, and the pipeline (§11.3).

### 10.4 Order of the MVP cards (DGM-07, proposed)

```mermaid
flowchart LR
    U1[US-001 Book] --> U2[US-002 Sign in]
    U4 --> M2{{M2 Happy path}}
    U7 --> M2
    U8 --> M2
    M2 --> SPK[SPK-01] --> U3[US-003 Online, needs budget]
    U2 --> U8
    U2 --> U4[US-004 Clients]
    U1 --> U5[US-005 Open times]
    U1 --> U6[US-006 Check in]
    U5 --> U7[US-007 Move, cancel]
    U6 --> U7
    U6 --> U8[US-008 My day]
    M2 --> U9[US-009 Services]
    M2 --> U10[US-010 Hours]
    U9 --> U11[US-011 Rooms]
    M2 --> U12[US-012 Staff]
    U9 --> U13[US-013 New clinic]
    U10 --> U13
    U12 --> U13
    M2 --> U14[US-014 History]
    M2 --> U15[US-015 Day board]
    M2 --> U16[US-016 Demo]
    U3 -.->|to open it to visitors| U16
```

**Build order:** US-001, US-002, US-004 to US-008, US-003 once there's a spending limit, then US-009 to US-016. The arrows show what has to come first. Nothing after M2 starts before all of M2 is done. The local versions of US-017 to US-019 may also start from M2, which keeps §15.2's way out if Phase 3 drags.

---

## 11. Phases 4 and 5: the delivery showcase

Each card ends in something you can **demonstrate**, not in an installed tool. Without a spending limit, each has a free local version (§8.6). Do that first, and repeat it on Azure later.

### 11.1 Phase 4: Proven reliable

#### US-017: Promote one signed release, and roll it back

- **Size** L. **Depends on** M2 locally, US-003 for the live site. **Covers** REQ-17, INV-11.
- **Slice:** add staging. Give releases a version and notes. Create the parts list, sign the image, and check the signature before deploying. Promote the same digest after approval.
- **Accept when:** (1) the live digest equals the one tested in staging. (2) an unsigned image is refused. (3) rolling back takes one command, and the time is recorded. (4) the previous version works on the new schema (TC-10). (5) for any live version, I can find its commit, tests and parts list.

#### US-018: Know it's broken before a visitor says so

- **Size** M. **Depends on** M2 locally, US-003 for the live site. **Covers** REQ-18, NFR-08.
- **Slice:** one dashboard with traffic, errors, speed, database load and bookings per hour. An outside check opens the site on a schedule. Alerts reach your phone or email, with thresholds set after measuring normal behaviour. Runbooks for the three likeliest failures.
- **Accept when:** (1) I stop the database on purpose, and an alert arrives within the agreed time. (2) from the alert I can find the failing request's trace. (3) "slot taken" counts as normal, not as an error. (4) no telemetry holds client details. (5) the scheduled check's effect on running hours is measured, because it wakes the app.

#### US-019: Recover from lost data

- **Size** M. **Depends on** M2 locally, US-003 for the live site. **Covers** REQ-18, NFR-06.
- **Slice:** delete data on purpose, restore to a moment before it, reconnect the app, and time it. **Before reopening:** end all sessions, cancel open invitations, delete expired demos, and remove again any access removed since that moment.
- **Accept when:** (1) the drill is done, with real times against NFR-06. (2) the runbook was followed as written, and corrected where it was wrong. (3) row security and database users still work after the restore. (4) the temporary server is removed. (5) an expired demo, an old session and a removed member are all still shut out after the restore.

#### US-020: Hold up on a busy morning

- **Size** M. **Depends on** US-007, US-017. **Covers** NFR-01.
- **Slice:** a k6 script (TC-11) of 20 staff working, plus many people going for the same slot. Run in staging, within the spending limit.
- **Accept when:** (1) results are recorded against NFR-01, including a miss. (2) no double bookings or server errors under load. (3) the first bottleneck is named and either fixed or accepted.

> **Milestone M4, REL-002.** Add the release, failure and recovery evidence to the case study.

### 11.2 Phase 5: Kubernetes and GitOps

Container Apps already runs the product well. This phase exists **to learn and to show**, and the case study should say so.

#### US-021: Run the release on a local cluster

- **Size** M. **Depends on** US-017. Costs nothing.
- **Slice:** a Helm chart that runs the same image on a local `kind` cluster, with health probes, resource limits, a non-root user and a migration job.
- **Accept when:** (1) the happy path test passes on the cluster. (2) it's the same digest as the live one. (3) one command creates it and one removes it.

#### US-022: Deploy to AKS by changing Git

- **Size** L. **Depends on** US-021 and a new spending approval.
- **Slice:** Terraform creates a small AKS cluster. Argo CD deploys whatever Git says. The site is reached through the Gateway API.
- **Accept when:** (1) a merged change of digest deploys with no `kubectl` command. (2) a manual change in the cluster is put back automatically. (3) no secrets are in Git. (4) the cluster is destroyed after the session, and also by a nightly job if I forget.
- **Watch for:** Gateway API routing is generally available on AKS since April 2026 (EVD-12). Stopping a cluster is not a safe parking spot: it may fail to start when the region is full, and it can't be used with node auto-provisioning.

#### US-023: Survive a failure and undo a bad release

- **Size** M. **Depends on** US-022.
- **Slice:** two copies of the app, a disruption budget, and Prometheus with Grafana.
- **Accept when:** (1) deleting a pod under steady traffic loses no confirmed booking, and failed requests are counted. (2) draining a node keeps the site up. (3) a bad release is stopped by its health probe. (4) reverting the commit restores the old version, timed.

> **Milestone M5.** Case study part two: the same app on two platforms, with an honest comparison of effort, cost and benefit.

### 11.3 The case study

It grows with each release, and leads with evidence of delivery and recovery, not with a list of tools.

| Release | What it adds |
|---|---|
| REL-001 | Screenshots, the demo with made-up data, architecture diagrams, short extracts from decision records, the booking race and its fix, a walk through the pipeline |
| REL-002 | The deployment diagram, Terraform examples, dashboards, test results, and the rollback and restore timings |
| M5 | Helm and Argo CD examples, and the comparison of the two platforms |

Every part says what was given up and why. Claim only what was actually run, and say where it ran (§8.6).

---

## 12. Phases 6 to 8: deferred on purpose

None of this is needed for the MVP or the delivery showcase. It's ordered by how much it would help a clinic. Pick one when you want a feature to work on, not because it's next.

### 12.1 Phase 6: Better daily operations

| Card | Slice | Why it waits | What it needs first |
|---|---|---|---|
| **US-024** Repeat visits | Book a series, such as twice a week for four weeks. Conflicts are listed for staff to settle one by one | "Book next visit" covers the need simply | US-007, US-010. **Do this first** |
| **US-025** Email reminders | An outbox table and a separate worker send a reminder the day before, once | It's the first real background work, so it brings the worker (DEC-09). Good material for Kubernetes too, so it can come before Phase 5 | Email service, sender domain, opt-out. No service name in the message |
| **US-026** Treatment packages | Sell 10 sessions, use one per completed visit, show the balance | Needs correction and expiry rules from a real clinic | US-006. Balance kept as a list of entries, never one editable number |
| **US-027** Waitlist | When a time opens, show who was waiting | Useful only when a clinic is full | US-007 |
| **US-028** Walk-in queue | Numbered queue and "now serving" | Walk-ins can already be booked. Priority lane rules: **To verify** | US-006 |
| **US-029** Client self-booking | A client books from open times. Adds second contacts for children | A new kind of user, public exposure and abuse risk | US-025, limits, §13.4 |
| **US-030** Text reminders | SMS through a provider | Costs per message. Philippine networks restrict texts with links (EVD-15), so plan on **no links** | US-025, registered sender name |
| **US-037** Several procedures in one visit | Pick more than one service, and their usual lengths add up | Staff can already set the length by hand | US-009 |
| **US-031** Several clients at once | Lanes per practitioner, or group classes | CLR-02 says one at a time | A real clinic that needs it |

### 12.2 Phase 7: Management

| Card | Slice | Why it waits |
|---|---|---|
| **US-032** Record a payment | Mark a visit as paid, and how. Print an acknowledgement | Records only, no money movement. Official receipts have tax rules: **To verify** |
| **US-033** Discounts | Senior citizen, PWD and promo | Legal rules: **To verify**. TropaTyme's plan already covers the arithmetic |
| **US-034** HMO tracking | Approval number, approved sessions, and how many are left | Tracking only. No claims processing |
| **US-035** Session records | A practitioner's note per visit | **Highest privacy risk in this plan.** It moves toward the EMR ruled out in §4.5. Needs its own access rules, read history and an explicit decision to widen scope |
| **US-036** Reports | Visits, no-show rate and use of time, per branch | Needs enough data to mean something. Read-only queries first, no separate analytics system |

### 12.3 Phase 8: Expansion

Inventory, calendar sync, partner APIs and a marketplace have no cards. Each needs a named user who wants it. A marketplace is a different product and should get its own plan.

### 12.4 What the MVP must not block

- **Series, packages, payments:** an appointment keeps its identity when moved, and saves its own service name and length.
- **Client logins:** clients and members are separate tables from the start.
- **Reminders:** every change goes through one application service, so one event can be added there.
- **More than one language:** page text is kept in one place.

---

## 13. Security, privacy and operations

### 13.1 Data rules

1. Made-up data only, in every environment.
2. No names, numbers, emails or search words in logs, traces, metrics, web addresses or error reports. Use IDs.
3. No free-text field until a card explains why it's needed.
4. Don't send screenshots or exports containing personal data to AI tools.
5. A shared computer never shows one person's work to the next: signing out clears the page's data, and clinic data isn't cached (US-002, §7.5).
6. The repository is public. No secrets, account names, private notes, employer material or client details go into code, documents, commit messages or issues.

### 13.2 Main threats

| Threat | Protection | Checked in |
|---|---|---|
| Staff of one clinic read another's data | Membership check, row security, foreign keys | TC-03 |
| A new endpoint forgets the check | Tests list endpoints and tables automatically | TC-03 |
| A view or function skips row security | `security_invoker` on every view, no owner-rights functions | TC-03 |
| The next person at a shared computer sees client details | Page data cleared, nothing cached, real idle limit | TC-18 |
| Someone tricks the operator into handing over a clinic | Verified request, recorded command, no client access | US-012 |
| Stolen session | Secure cookie, time limits, server-side sign-out | US-002 |
| Forged request from another site | `SameSite` cookie, CSRF token | US-002 |
| Former staff keep access | Membership read on every request | US-002, US-012 |
| Invite link guessed or reused | Random, stored hashed, one use, expires | US-012 |
| Demo used to flood the site or run up costs | Limits, expiry, maximum copies of the app | US-016 |
| Hijacked build action or package | Pinned SHAs, lock files, short-lived credentials | US-001, US-003 |
| A pull request reaches the cloud | Pull requests get read-only access at most. Forks get none | US-003 |

### 13.3 Runbooks

Each is written by the card that first needs it, and marked with the date it was last practised.

| Runbook | Card |
|---|---|
| Deploy, roll back, tear down, bootstrap, failed migration | US-003 |
| Replace a clinic's lost admin | US-012 |
| Turn off the demo | US-016 |
| Site down, database full, sign-in service down | US-018 |
| Restore | US-019 |
| Rotate secrets, monthly updates | US-017 |

**Monthly, about an hour:** merge dependency updates, check spending, review alerts, and check for versions near end of support.

### 13.4 Before any real client data

This plan stops at made-up data. If CLR-01 ever changes, **all** of these come first. The legal points are **To verify** with a qualified person.

- [ ] Data Privacy Act (RA 10173): legal basis, privacy notice, consent, and a contract between the clinic and you as its processor
- [ ] Data protection officer and registration. The threshold reported for sensitive data is 1,000 people (EVD-13)
- [ ] Breach plan. The reported deadline is 72 hours to notify the National Privacy Commission (EVD-13)
- [ ] Storing data outside the Philippines
- [ ] Export, correction and deletion requests, including in backups, and how long records must be kept
- [ ] Two-step sign-in for all staff
- [ ] A record of who viewed client information, not just who changed it
- [ ] Independent security test
- [ ] Support hours, a named backup person, and what happens to a clinic's data if the project ends
- [ ] Terms of service, reviewed by a lawyer

---

## 14. Working with AI agents

1. **One card per session.** The agent reads `CLAUDE.md`, the card and the sections it cites, then stops when the card is done.
2. **Write the checks first.** Turn "Accept when" into failing tests before writing the feature, so that tests come from the plan and not from the code.
3. **You review and merge.** Read the tests, the migration and any security change yourself. The agent that wrote the code doesn't approve it. For US-001, US-002 and US-012, have a fresh session review it too.
4. **Never weaken a test to make it pass.**
5. **New packages need a reason,** and a check that they exist and are maintained.
6. **The agent doesn't get** cloud credentials, `terraform apply` or the right to push, unless you grant it for a named step.
7. **Update this plan in the same change** when a card teaches something new. It's the only plan, so don't start a second one.
8. **Match the model to the work.** Use a stronger model for architecture, security and risky changes, and a cheaper one for small, well-defined cards.

**Which file to use when**

| When | Playbook, in `jittoku-naifu/software/`, a folder beside this repository |
|---|---|
| Building any card in this plan | `greenfield-software-engineering-playbook.md`, Phase 2 |
| Releasing | The same file, Phase 3 |
| At M2 and REL-001 | `software-team-panel-prompt.md` and `blind-ux-review-prompt.md` |
| Writing up REL-001 | `technical-documentation-prompt.md` |
| Phase 6 and later | `software-enhancement-playbook.md`, because there will be working behaviour to protect |

**A card is done when** all its "Accept when" items pass with evidence, CI is green, the demo steps work, documentation is updated, and you've merged it. From US-003 on, it must also be live.

Report which of these a card has reached, because each needs its own yes from you:

| State | Meaning |
|---|---|
| Built | Works on your computer |
| Verified | Every "Accept when" item has evidence, from local runs |
| Merged | In `main`, with green CI |
| Deployed | Running at the live address |
| Open | Visitors can use it |

---

## 15. Risks and review

### 15.1 Risks

| ID | Risk | Level | Response |
|---|---|---|---|
| RSK-01 | The project stalls before it's worth showing | High | M1 comes after two cards, and M2 is a complete story |
| RSK-02 | A surprise cloud bill | Low until US-003, then high | No account until CLR-04 is answered. Tear-down tested in US-003, nightly AKS cleanup |
| RSK-03 | Features grow and delivery waits | High | Phase 6 can't start before Phase 4 is done, at least locally. US-025 is the exception |
| RSK-04 | One client at a time doesn't fit a future real clinic | Low | Accepted (CLR-02). Lanes can be added later (§7.4) |
| RSK-05 | The two sign-in services behave differently | Medium | SPK-01 |
| RSK-06 | Waking up is too slow for a visitor | Medium | Measure in US-003. Options: AOT cache, or one always-on copy |
| RSK-07 | Free PostgreSQL ends after 12 months | Medium | Calendar date, then pay, move or retire. The case study must stand without the live site |
| RSK-08 | Spring Boot 4.2 is about six weeks old | Low | Pin versions. Fall back to 4.1, supported to July 2027 |
| RSK-09 | With no live site, visitors can't try it | Medium | Demo runs from the README, plus a recording. The pipeline itself is public |
| RSK-10 | Something private is committed to the public repository | High | Push protection, §13.1, and a read-through before each push |
| RSK-11 | US-001 grows too large to review | Medium | Four checkpoints (§9.1). Stop and split if one takes more than two sessions |
| RSK-12 | Azure doesn't let the migrator bypass row security | Low | Check first in US-003 (EVD-17). Otherwise, migrations that change data run once per clinic |
| RSK-13 | Half-hour starts waste time for clinics with 45-minute visits | Low | Accepted (D2). It's one rule, so it's easy to change |

**Accepted shortcuts:** DEBT-01, the fixed local user in US-001, removed in US-002. DEBT-02, staging and live share a database server, to be revisited if real data ever arrives.

### 15.2 Simulated panel review

I reviewed this plan from several seats using `software-team-panel-prompt.md`. These are ways of looking, not real people, and I also wrote the plan. Get a fresh session or a person to challenge it before US-001.

| Seat | What it raised | Result |
|---|---|---|
| Front desk | "The client is on the phone. Don't make me start over when a time is taken." | US-001 keeps the form. US-005 refreshes the times |
| Manual tester | Two tabs, double clicks, a session that ends mid-form | INV-06, clinic in the address, US-002 |
| On-call engineer | Under contention, a deadlock would have appeared as a server error | Found by testing, §7.4 |
| Security | A shared demo login would mix strangers' input | US-016 redesigned |
| Finance | A budget alert was being treated as a limit | §8.5 |
| Hiring manager | "Why Kubernetes for a small clinic app?" | §11.2 says it's for learning, and compares |
| Skeptic | "Six months on, it failed because Phase 3 was eight admin screens and nobody saw a deployment." | You chose the admin screens first. The free delivery work in §8.6 softens this |

**After r4** there were two more simulated reviews. The first is in `dasurvia-implementation-plan-review.md`. The second reran the booking table on PostgreSQL 18.7. §3.7 lists what they changed. More planning now would add little: the next useful evidence is a working US-001.

**Accepted risk:** Phase 3 is the longest phase and the least distinctive. If energy drops during it, do US-016 and then Phase 4. Nothing breaks if the other Phase 3 cards come later.

---

## 16. Evidence

Checked 2026-12-31. **H** means read on the official page or registry, **M** means from search summaries or secondary sources, **L** means weak or conflicting.

| ID | Finding | Source | Confidence |
|---|---|---|---|
| EVD-01 | Latest versions in §7.7 | npm, Maven Central, GitHub releases, nodejs.org | H |
| EVD-02 | Spring Boot 4.0 free support ends 31 Dec 2026, 4.1 in July 2027, 4.2 in Dec 2027 | [HeroDevs](https://www.herodevs.com/blog-posts/spring-boot-versions-eol-dates-and-latest-releases-april-2026), [Osseva](https://www.osseva.io/eol/spring-boot) | M |
| EVD-03 | PostgreSQL 19 released 19 Nov 2026. 18 is supported, latest 18.7 | [Versioning policy](https://www.postgresql.org/support/versioning/), [19 release](https://www.postgresql.org/about/news/postgresql-19-released-3449/) | M |
| EVD-04 | Spring Modulith 2.2 is built against Boot 4.2 | [2.2 release](https://github.com/spring-projects/spring-modulith/releases/tag/2.2.0), [Spring's announcement](https://spring.io/blog/2026/11/19/spring-modulith-2-2-ga-2-1-3-and-2-0-10-released/) | H |
| EVD-05 | Booking table, row security and race tests | Run for this plan: PGlite 0.6.4 (PostgreSQL 19.0), PostgreSQL 16.2, and for r5 PostgreSQL 18.7. Scratch only, scripts not kept | H for what was run |
| EVD-06 | `EXCLUDE` accepts `WHERE`, `WITHOUT OVERLAPS` doesn't. Table owners bypass row security unless it's forced. Uniqueness and foreign key checks always bypass it | [CREATE TABLE](https://www.postgresql.org/docs/18/sql-createtable.html), [Row security](https://www.postgresql.org/docs/18/ddl-rowsecurity.html) | H |
| EVD-07 | Azure offers PostgreSQL 18, lists 19 as preview, and lists `btree_gist` for 18. The built-in connection pooler isn't available on the small size | [Quickstart](https://learn.microsoft.com/en-us/azure/postgresql/configure-maintain/quickstart-create-server), [Extensions](https://learn.microsoft.com/en-us/azure/postgresql/extensions/concepts-extensions-by-engine), [PgBouncer](https://learn.microsoft.com/en-us/azure/postgresql/connectivity/concepts-pgbouncer) | M |
| EVD-08 | Free allowances. Moving to pay-as-you-go within 30 days is needed to keep them. Budgets don't stop spending. A stopped PostgreSQL server restarts after 7 days | [Azure account](https://azure.microsoft.com/en-us/pricing/purchase-options/azure-account), [Free services](https://azure.microsoft.com/en-us/pricing/free-services), [Budgets](https://learn.microsoft.com/en-us/azure/cost-management-billing/costs/tutorial-acm-create-budgets), [Restart answer](https://learn.microsoft.com/en-us/answers/questions/2223469/shut-down-azure-postgresql-without-azure-restartin) | H, restart M |
| EVD-16 | Small Postgres size by region. Southeast Asia is unclear | [Overview](https://learn.microsoft.com/en-us/azure/postgresql/overview), [user report](https://learn.microsoft.com/en-us/answers/questions/6087708/azure-postgresql-flexible-server-free-tier-standar) | L |
| EVD-09 | External ID core offering is free for 50,000 monthly users. Azure AD B2C is closed to new customers. RFC 10017 (August 2026) lists the backend-for-frontend pattern first, in decreasing order of security | [External ID pricing](https://learn.microsoft.com/en-gb/entra/external-id/external-identities-pricing), [RFC 10017](https://www.rfc-editor.org/rfc/rfc10017.html) | M, RFC order H |
| EVD-10 | On private personal repositories: no required reviewers, CodeQL, secret scanning or dependency review. Branch protection and environment secrets need GitHub Pro | [Environments](https://docs.github.com/en/actions/reference/workflows-and-actions/deployments-and-environments), [Advanced Security](https://docs.github.com/en/get-started/learning-about-github/about-github-advanced-security), [Branch protection](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/managing-a-branch-protection-rule) | H, branch protection M |
| EVD-11 | Trivy action and release compromised, 19 March 2026. SHA pinning to a safe commit protected users | [Advisory](https://github.com/aquasecurity/trivy/security/advisories/GHSA-69fq-xp46-6x23) | M |
| EVD-12 | Ingress NGINX retired March 2026. Azure's managed version unsupported after November 2026. Gateway API routing on AKS generally available since 28 April 2026. Limits on stopped clusters | [AKS blog](https://blog.aks.azure.com/2026/03/18/app-routing-gateway-api), [AKS routing](https://learn.microsoft.com/en-us/azure/aks/app-routing-gateway-api), [Stop a cluster](https://learn.microsoft.com/en-us/azure/aks/start-stop-cluster) | H |
| EVD-13 | RA 5680 section 12 wording. Bills to allow direct access to therapists exist, status unknown. RA 10173 thresholds and deadline | [RA 5680](https://laws.chanrobles.com/republicacts/57_republicacts.php?id=5684), [Breach rules](https://privacy.gov.ph/?p=553), [Registration](https://insightplus.bakermckenzie.com/bm/data-technology/philippines-new-npc-circular-on-registration-of-data-protection-officers-and-data-processing-systems-takes-effect_1) | RA 5680 text H, privacy M. The privacy commission's own pages refused access. **Not legal advice** |
| EVD-14 | Clinic scheduling products exist, including one aimed at the Philippines | [ClinicOS](https://news.marketersmedia.com/clinic-appointment-system-philippines-clinicos-pricing-guide-released/89205807), [Cliniko](https://www.capterra.co.za/software/180878/cliniko) | M |
| EVD-15 | Philippine networks restrict texts with links. How strictly this applies to registered business senders is unclear | [Globe](https://www.globe.com.ph/about-us/newsroom/corporate/globe-lauds-ntc-memo-requiring-telcos-to-block-sms-with-clickable-links) | L |
| EVD-17 | Azure PostgreSQL 16 and later let an admin create roles that bypass row security | [Microsoft Q&A answer](https://learn.microsoft.com/en-us/answers/questions/2046046/ad-integration-on-postgresql-flexible-server-is-cr), September 2024 | M |
| EVD-18 | A revision label keeps its address when moved, and a revision without traffic can be tested through it. Wildcard return addresses aren't supported for apps that accept personal accounts. What External ID allows isn't stated | [Revisions](https://learn.microsoft.com/en-us/azure/container-apps/revisions), [Blue-green](https://learn.microsoft.com/en-us/azure/container-apps/blue-green-deployment), [Return addresses](https://learn.microsoft.com/en-us/entra/identity-platform/reply-url) | H, External ID L |

**Not verified:** whether a self-refreshing page keeps Container Apps awake (likely: it sleeps 300 seconds after the last request), peso costs, waking time, Entra External ID with this app, Cosign's public log behaviour, and whether "Dasurvia" is free to use as a name.

---

## 17. Next step

Accept or correct r5, then start US-001 with this prompt. Sending it is what authorizes the card.

```text
Apply ../jittoku-naifu/software/greenfield-software-engineering-playbook.md.
Phase 2: Implementation.
Plan: docs/dasurvia-implementation-plan.md, revision r5. Implement only: US-001.
The -review.md file beside it is history. Where they differ, follow the plan.

Read section 9.1 and the sections it cites first, including the sequence in 7.3
and the roles, lock order and test results in 7.4. Work through the four
checkpoints in order, and stop for my review after each. Write the "Accept when" checks as failing tests before
the feature. Build it locally, end to end. Do not push, deploy, spend or start
another card. Report what changed, what you ran and what is unverified. Stop
after this card.
```

| Gate | Status |
|---|---|
| Product and scope (G0 to G2) | Ready for your review |
| Architecture (G3) | Ready for your review. CLR-06 depends on SPK-01 |
| Delivery plan (G4) | Ready for your review |
| Build US-001 (G5) | **Authorized 2026-12-31**, on your computer only |
| Spend on Azure (US-003) | **Not authorized** |
