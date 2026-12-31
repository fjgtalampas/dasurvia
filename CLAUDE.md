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
- Clinic data is read and written only through the transaction wrapper that sets the clinic. A missing clinic is an error, never an empty result.
- Lock in this order: practitioner, client, room. After a database error, start a new transaction.

## Conventions

- Say "client", never "patient".
- Modules: `identity`, `clinic`, `clients`, `scheduling`, `audit`. Each `package-info.java` lists what its module may use.
- Tests use real PostgreSQL and a controllable clock.
- Words shown on the page live in `frontend/src/text.ts`.
- GitHub Actions are pinned to a full commit SHA.

## Commands

- Everything: `cd backend && ./mvnw verify`
- Page only, in `frontend/`: `npm run typecheck`, `npm run lint`, `npm test`
