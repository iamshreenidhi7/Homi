# ADR draft — AD4: The frontend is written in TypeScript

- **Status:** Draft, not decided. Decision owner: Person 1.
- **Decides:** ARCHITECTURE.md §17 AD4 (referenced in §2.2)

## Context

Options: A) TypeScript · B) JavaScript. Recommendation: **A**, because typed API contracts prevent mismatches
between Person 1 and Persons 2–4.

## Proposed decision

Option **A**, in strict mode: no `any`, no `@ts-ignore` (AGENTS.md). CI runs `tsc -b`.

## Consequences

- The whole frontend and `e2e/` are TypeScript. `src/api/contract.ts` mirrors API.md and caught real mismatches
  during integration (the login response shape, nullable former-member fields).
- The backend now publishes its OpenAPI spec and `npm run generate:api` writes `src/api/generated/schema.ts`.
  `contract.ts` re-exports the generated types for the modules that follow the contract conventions (account,
  household, tasks, chores, notifications, wardrobe, devices, intelligence). The kitchen modules (pantry, recipes,
  shopping) stay hand-written until their schemas are annotated, and
  `contract.check.ts` fails the type check if their fields drift from the generated schema.
