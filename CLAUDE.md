# Rules for AI agents

The only plan is [docs/dasurvia-implementation-plan.md](docs/dasurvia-implementation-plan.md).
Read the card you were given and the sections it cites. The `-review.md` file is
history.

## How to work

- One card per session. Stop at each checkpoint and at the end of the card.
- Turn "Accept when" into failing tests first. Never weaken a test to make it pass.
- Don't push, merge, deploy, spend, or start another card without a clear yes.
- A new package needs a reason, a pinned version, and a check that it exists and is maintained.
- When a card teaches something new, update the plan in the same change.

## Rules that protect data

- This repository is public. Made-up data only. No secrets, account names or private notes, in commit messages either.
- No names, phone numbers, emails or search words in logs, web addresses or errors. Use IDs.
- No free-text fields unless a card asks for one.
- Every table with `organization_id` has forced row security. Every view uses `security_invoker = true`. No function runs with its owner's rights.
- The app never uses the migrator's database user.
- Clinic data is read and written only through `ClinicDatabase`, which sets the clinic. A missing clinic is an error, never an empty result.
- A migration that has been merged is never edited. One that changes data starts with `SET LOCAL row_security = off` and checks how many rows it changed. `V9999` in the test resources is the example.
- The app's database user gets only the rights the current card needs.
- Lock in this order: practitioner, client, room. After a database error, start a new transaction.

## Conventions

- Say "client", never "patient".
- Modules: `identity`, `clinic`, `clients`, `scheduling`, `audit`, `database`, `web`. Each `package-info.java` lists what its module may use.
- `api/openapi.yaml` is written by hand and changes together with the code. `BookingApiTest` checks real answers against it.
- Errors are raised as `ApiProblem` with a stable code. Never repeat a value from the request in an error.
- Rules that depend on today's date run after the request key lookup, or a retry after midnight would fail.
- Tests use real PostgreSQL and a controllable clock.
- Words shown on the page live in `frontend/src/text.ts`.
- The page's API types are generated into `frontend/src/api-types/` from `api/openapi.yaml`. Never edit them.
- Dates and times on the page come from the API in the branch's time zone. Never use the browser's.
- Browser tests share one clinic, and each books on a day of its own. Use the `day` fixture in `frontend/e2e/clinic.ts`.
- GitHub Actions are pinned to a full commit SHA.

## Commands

- Everything: `cd backend && ./mvnw verify`
- With Colima, set the two variables from the README first, or tests can't find Docker.
- Page only, in `frontend/`: `npm run types` (after changing the API), `npm run typecheck`, `npm run lint`, `npm test`
- Browser tests run in `./mvnw verify`, which starts the app for them. On failure, look in `frontend/test-results/`.
