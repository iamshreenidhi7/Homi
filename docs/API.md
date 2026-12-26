# HOMI — API Specification

**Product:** HOMI — Smart Personal Household Assistant
**Document status:** Draft v1.0, awaiting approval
**Last updated:** 10 December 2026
**Depends on:** `PRD.md` v1.0, `ARCHITECTURE.md` v1.0, `DATABASE.md` v1.0

> This document defines every API HOMI needs: the REST API used by the React app, the in-process contracts between backend modules, and all calls to external services. The generated OpenAPI spec must match this document; if they differ, this document is corrected first and the code follows.
>
> IDs: requirements (FR-…, NFR-…), journeys (J1–J8), rules (R1–R11), screens (S1–S33), decisions (D…, DD…, AD…, DB…). Decisions requiring approval are marked **[API DECISION NEEDED: APIx]** and collected in [Section 15](#15-api-decisions-requiring-approval).

---

## Table of Contents

1. [Overview](#1-overview)
2. [Conventions](#2-conventions)
3. [Authentication](#3-authentication)
4. [Authorization](#4-authorization)
5. [Errors and Validation](#5-errors-and-validation)
6. [Pagination, Filtering and Sorting](#6-pagination-filtering-and-sorting)
7. [Shared Schemas](#7-shared-schemas)
8. [Endpoints](#8-endpoints)
9. [Internal Module Contracts](#9-internal-module-contracts)
10. [External APIs and Integrations](#10-external-apis-and-integrations)
11. [Webhooks and Verification](#11-webhooks-and-verification)
12. [Rate Limiting](#12-rate-limiting)
13. [Environment Variables](#13-environment-variables)
14. [Data Privacy and Failure Handling](#14-data-privacy-and-failure-handling)
15. [API Decisions Requiring Approval](#15-api-decisions-requiring-approval)

---

## 1. Overview

### 1.1 Communication map

| From | To | Mechanism | Section |
|---|---|---|---|
| React app (browser) | HOMI backend | REST/JSON over HTTPS, same origin, `/api/v1` | 8 |
| Backend module | Backend module | In-process service interfaces and domain events | 9 |
| HOMI backend | Firebase Cloud Messaging | HTTPS via Firebase Admin SDK (outbound) | 10.2 |
| FCM | Browser service worker | Web push (FCM-managed) | 10.2 |
| HOMI backend | Cloudinary | HTTPS via Cloudinary SDK (outbound) | 10.3 |
| Browser | Cloudinary CDN | HTTPS image delivery (read-only URLs) | 10.3 |
| HOMI backend | Weather provider (optional, ADR 0032) | HTTPS (outbound) | 10.4 |
| HOMI backend | Email provider (optional, D3) | SMTP over TLS (outbound) | 10.5 |
| Anyone | HOMI backend | **No inbound webhooks in the MVP** | 11 |

### 1.2 Principles

1. **One contract.** The OpenAPI spec generated from the backend is the contract. Frontend types are generated from it (ARCHITECTURE.md §2.2).
   - The spec is OpenAPI 3.0, served at `/api/v1/openapi.json`. Types are generated into `frontend/src/api/generated/schema.ts` with `npm run generate:api` (backend running) or `npx openapi-typescript ../backend/target/openapi/openapi.json -o src/api/generated/schema.ts` after the backend tests have written the spec. Nobody edits the generated file.
   - Schema names are the names in Section 7 (`Me`, `Task`, `ChoreOccurrence`…), whatever the Java class is called.
   - Response fields are always present (`required`); a field that can be empty is `nullable` (`T | null`), except fields that are omitted when empty (e.g. a Member's `inviteCode`, the recurrence fields that do not apply to its type), which are optional. Request fields that PATCH can clear are `nullable`.
   - Every operation documents its errors as `ProblemDetails` (Section 5.2).
   - Two request or response classes must never share a schema name; a duplicate silently replaces the other in the spec.
2. **Server decides.** Every authorization and business rule is enforced on the server. The UI hiding a button is never a security control.
3. **Scope from the session, never from the request.** The household and user are taken from the authenticated session. No endpoint accepts a `householdId` parameter.
4. **Secrets stay on the server.** The browser receives only public configuration (Section 13.2).
5. **Integrations degrade, they don't break.** No external failure may block login, tasks, pantry, recipes or shopping (PRD INT-04).
6. **Only what the PRD needs.** No endpoint exists without a PRD screen, journey or job that uses it.

---

## 2. Conventions

### 2.1 Base URL and versioning

| Item | Value |
|---|---|
| Base path | `/api/v1` (all endpoints in Section 8 are relative to it) |
| Protocol | HTTPS only in `demo` and `prod`. HTTP requests are redirected and HSTS is set |
| Versioning | Major version in the path. Adding fields or endpoints is non-breaking. Removing or renaming fields, changing types or meanings requires `/api/v2` |
| Health | `GET /actuator/health` (outside `/api/v1`, used by the host) |
| API docs | `GET /api/v1/openapi.json` and Swagger UI in `dev` and `demo` only (ARCHITECTURE.md §10.1) |

### 2.2 Request and response format

| Aspect | Convention |
|---|---|
| Content type | `application/json; charset=utf-8` for requests and responses. Exceptions: photo upload (`multipart/form-data`), shopping export (`text/plain`) |
| Field names | camelCase |
| Enum values | UPPER_SNAKE_CASE strings, exactly as in DATABASE.md §2.5 |
| IDs | UUID strings |
| Instants | ISO 8601 UTC with `Z`, e.g. `2026-12-10T14:30:00Z` |
| Local dates | `YYYY-MM-DD`, in the household timezone |
| Local times | `HH:mm` (24-hour on the wire; the UI formats per DESIGN §14.4) |
| Quantities | JSON number with at most 3 decimal places, plus a `unit` field |
| Optional fields | Omitted or `null` when empty. Empty strings are never used to mean "none"; incoming optional strings that are empty after trimming are treated as `null` |
| Unknown request fields | Rejected with `400 VALIDATION_FAILED` (prevents mass assignment and typos) |
| Booleans | Never nullable |
| Response envelope | None for single resources. Lists use the page envelope (Section 6). Actions that trigger rules use `ActionResult` (Section 7.2) |
| Caching | All `/api/v1` responses send `Cache-Control: no-store` |

### 2.3 HTTP methods

| Method | Use | Idempotent |
|---|---|---|
| `GET` | Read. Never changes data | Yes |
| `POST` | Create a resource, or perform a named action (`/complete`, `/cook`) | No (unless `Idempotency-Key` is sent; Section 2.5) |
| `PATCH` | Partial update. Absent field = unchanged; `null` = clear (only for nullable fields) | Yes for the same body |
| `PUT` | Replace a whole sub-resource (e.g. notification settings, pantry staples, favourite marker) | Yes |
| `DELETE` | Remove | Yes (`404` on the second call is acceptable) |

### 2.4 Headers

| Header | Direction | Required | Purpose |
|---|---|---|---|
| `Authorization: Bearer <accessToken>` | Request | On all non-public endpoints | Authentication (Section 3) |
| `X-Request-Id` | Request (optional) and response (always) | No | Correlates client errors with server logs. Server generates one if absent; max 64 chars `[A-Za-z0-9-]` |
| `Idempotency-Key` | Request | On endpoints marked **IK** | Safe retries (Section 2.5) |
| `X-HOMI-Refresh: 1` | Request | On `POST /auth/refresh` and `POST /auth/logout` | CSRF protection for cookie-authenticated endpoints (Section 3.4) |
| `If-Match` | — | Not used | Optimistic locking uses a `version` body field instead (Section 2.6) |
| `RateLimit-Limit`, `RateLimit-Remaining`, `RateLimit-Reset`, `Retry-After` | Response | When rate limits apply | Section 12 |

### 2.5 Idempotency

Endpoints marked **IK** require an `Idempotency-Key` header: a client-generated UUID, new for each user action and reused for retries of that same action.

| Rule | Behaviour |
|---|---|
| First request | Processed normally; the status and body are stored for 24 hours (DATABASE.md `idempotency_keys`) |
| Same key, same endpoint, same user | The stored response is returned; the action is **not** repeated |
| Same key on a different endpoint | `422 IDEMPOTENCY_KEY_REUSED` |
| Same key while the first request is still running | `409 REQUEST_IN_PROGRESS` |
| Missing header on an IK endpoint | `400 IDEMPOTENCY_KEY_REQUIRED` |
| Key that is not a UUID | `400 VALIDATION_FAILED` (field `Idempotency-Key`) |
| First request failed (4xx/5xx) | Nothing was changed and nothing is stored: a retry with the same key runs the action again. Only successful (2xx) responses are stored and replayed |
| First request died without finishing (e.g. a restart) | After 60 seconds the key can be taken over by a retry instead of returning `409 REQUEST_IN_PROGRESS` |
| Key older than 24 hours | Treated as new |

An "endpoint" is the method plus the path **template** (DATABASE.md §4.12), e.g. `POST /recipes/{id}/cook`. Keys are per user: two users may send the same key.

### 2.6 Optimistic locking

Resources edited through forms (household, task, chore, recipe) include an integer `version` in responses. `PATCH` requests for them **must** include the `version` they were based on. A mismatch returns `409 STALE_VERSION` with the current resource in `current` (Section 5.2), so the UI can show the latest data.

### 2.7 Authorization levels used in endpoint tables

| Level | Meaning |
|---|---|
| **PUBLIC** | No authentication |
| **USER** | Authenticated; household not required (onboarding, account) |
| **MEMBER** | Authenticated and belongs to a household (any role) |
| **OWNER** | Authenticated and Owner of their household |
| **SELF** | MEMBER, and the target resource belongs to the current user |

Additional resource-level rules are stated per endpoint and summarised in Section 4.3.

---

## 3. Authentication

### 3.1 Token model

As defined in ARCHITECTURE.md §9.1:

| Token | Transport | Lifetime | Stored by client |
|---|---|---|---|
| Access token (JWT, HS256, claims: `sub` = user ID, `iat`, `exp`, `jti`) | `Authorization: Bearer` header | 15 minutes | In memory only |
| Refresh token (opaque, 256-bit random) | Cookie `homi_rt`: `HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth; Max-Age=604800` | 7 days, rotated on every use | Browser cookie jar (not readable by JavaScript) |

The JWT does not contain the role or household. They are loaded from the database on every request so membership changes take effect immediately (PRD US-05).

### 3.2 Token response

Returned by sign up, login and refresh (body). The refresh token is set **only** as a cookie and never appears in a response body.

| Field | Type | Notes |
|---|---|---|
| `accessToken` | string | JWT |
| `accessTokenExpiresAt` | instant | Client refreshes about 60 s before this, or on the first `401` |
| `user` | `Me` | Section 7.3 |

### 3.3 Session lifecycle

| Step | Client action | Server behaviour |
|---|---|---|
| App start / page reload | `POST /auth/refresh` | Valid cookie → new access token + rotated cookie. Invalid → `401`; client shows login |
| API call | Send access token | Invalid or expired → `401 TOKEN_EXPIRED` or `401 UNAUTHENTICATED` |
| First `401` on an API call | Call refresh once, retry the original request once | — |
| Second `401` | Redirect to login with return URL (DESIGN §10.3) | — |
| Concurrent refreshes (several tabs) | Client queues requests behind a single in-flight refresh per tab | A refresh token presented again within 10 seconds of its rotation returns the same new token pair (grace window for tab races). After that, reuse revokes the whole token family (theft detection) |
| Logout | `POST /auth/logout` | Revokes the refresh token, clears the cookie |

### 3.4 CSRF protection

- Access-token endpoints are not vulnerable to CSRF, because browsers do not attach the `Authorization` header automatically.
- Cookie-authenticated endpoints (`/auth/refresh`, `/auth/logout`) are protected three ways: `SameSite=Strict`, the cookie path limited to `/api/v1/auth`, and the required custom header `X-HOMI-Refresh: 1`. Browsers cannot send that header cross-site without a CORS preflight, and CORS is disabled (same origin).

### 3.5 Password rules

- 8–72 characters, at least one letter and one number (PRD US-01). The 72 limit is bcrypt's byte limit; the server rejects longer passwords instead of silently truncating them.
- Passwords are never logged, returned, or included in error details.

---

## 4. Authorization

### 4.1 Request pipeline

1. **Authentication filter:** validates the JWT and loads the user and membership into `HouseholdContext` (user ID, household ID, role). User not found → `401`.
2. **Household gate:** MEMBER, OWNER and SELF endpoints require a membership. If missing → `403 HOUSEHOLD_REQUIRED`. The client then routes to onboarding (S4).
3. **Role gate:** OWNER endpoints require `role = OWNER`, otherwise `403 OWNER_ONLY`.
4. **Resource checks in the service layer:**
   - every lookup is scoped by the context's household ID (and user ID for private data, DATABASE.md §8);
   - resources outside the scope return `404` (never `403`, so IDs cannot be probed);
   - action rules (who may complete or delete what) return `403 FORBIDDEN_ACTION` when the resource is visible but the action is not allowed.

### 4.2 Visibility rules

| Data | Visible to | Enforcement |
|---|---|---|
| Shared household data (pantry, shopping, chores, custom recipes, meal plans, devices) | All members | Household scoping |
| Personal tasks, wardrobe, outfits, favourites, notifications, push subscriptions | Only the owning user | Household + user scoping |
| Invite code | Owner only | Omitted from responses for Members |
| Other members' emails | **Nobody** except the member themself | `HouseholdMember` schema has no email (Section 7.3; ADR 0018) |
| Rule settings | Owner only (read and write) | OWNER level |

### 4.3 Resource-level action rules

These implement PRD §6.2.

| Action | Allowed for |
|---|---|
| Edit or delete a household chore | Create/edit: any member. Delete: Owner, or the member who created it |
| Complete or reopen a chore occurrence | Owner; the assignee; anyone if unassigned (FR-CHORE-06) |
| Reschedule a chore occurrence | Owner; the assignee; anyone if unassigned |
| Edit or delete a custom recipe | Owner, or its creator. System recipes: nobody (`403 SYSTEM_RECIPE_READ_ONLY`) |
| Cancel a meal plan | Any member |
| Undo an action batch | The user who triggered it, or the Owner. Only within 30 minutes and only once |
| Leave household | Members only. The Owner gets `409 OWNER_CANNOT_LEAVE` |
| Remove member, transfer ownership, regenerate code, delete household, edit settings, rule toggles, pantry staples | Owner |

---

## 5. Errors and Validation

### 5.1 Validation layers

| Layer | Role |
|---|---|
| Frontend (Zod) | Instant field feedback only; never trusted |
| Request DTO validation | Types, required fields, lengths, ranges, formats, enum values, unknown fields |
| Service validation | Rules involving data: step locking, membership, ownership, merge rules, state transitions |
| Database constraints | Final guarantee (DATABASE.md §6) |

All string inputs are trimmed before validation. Text limits match DATABASE.md and are listed per schema in Section 7.

### 5.2 Error format

Every error uses RFC 9457 Problem Details (`Content-Type: application/problem+json`):

| Field | Type | Always | Description |
|---|---|:-:|---|
| `type` | string (URI) | ✓ | `https://homi.app/errors/<code-in-kebab-case>` (identifier only; does not need to resolve) |
| `title` | string | ✓ | Short summary |
| `status` | integer | ✓ | HTTP status |
| `detail` | string | ✓ | Plain-language message, safe to show the user |
| `instance` | string | ✓ | Request path, without query string |
| `code` | string | ✓ | Stable error code (Section 5.4) |
| `requestId` | string | ✓ | Same as the `X-Request-Id` response header |
| `fieldErrors` | array | For `VALIDATION_FAILED` | Each: `field` (path, e.g. `steps[2].title`), `code` (e.g. `TOO_LONG`), `message` |
| `current` | object | For `STALE_VERSION` | The current resource |
| `retryAfterSeconds` | integer | For `429` and `ACCOUNT_LOCKED` | — |

Errors never include stack traces, SQL, internal class names, secrets or other users' data.

### 5.3 Field error codes

`REQUIRED`, `TOO_SHORT`, `TOO_LONG`, `INVALID_FORMAT`, `INVALID_VALUE` (not an allowed enum value), `OUT_OF_RANGE`, `NOT_ALLOWED` (field not permitted in this context), `MUST_BE_FUTURE`, `MUST_MATCH` (e.g. both quantity and unit required), `UNKNOWN_FIELD`.

### 5.4 Error code catalogue

| Status | Code | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | Invalid body, query or path parameter |
| 400 | `IDEMPOTENCY_KEY_REQUIRED` | Missing key on an IK endpoint |
| 400 | `UNIT_INCOMPATIBLE` | Units cannot be converted (FR-PAN-03) |
| 401 | `UNAUTHENTICATED` | No or invalid token |
| 401 | `TOKEN_EXPIRED` | Access token expired (client should refresh) |
| 401 | `INVALID_CREDENTIALS` | Wrong email or password (one message for both) |
| 401 | `REFRESH_INVALID` | Refresh cookie missing, expired, revoked or reused |
| 401 | `RESET_TOKEN_INVALID` | Password reset token invalid, expired or used |
| 403 | `HOUSEHOLD_REQUIRED` | User has no household |
| 403 | `OWNER_ONLY` | Owner-only endpoint |
| 403 | `FORBIDDEN_ACTION` | Resource visible but action not permitted (Section 4.3) |
| 403 | `SYSTEM_RECIPE_READ_ONLY` | Editing a system recipe |
| 404 | `NOT_FOUND` | Missing, or outside the user's scope |
| 404 | `INVITE_CODE_INVALID` | Unknown or revoked invite code |
| 409 | `ALREADY_IN_HOUSEHOLD` | Creating or joining while already a member |
| 409 | `HOUSEHOLD_FULL` | 10 members already (PRD A3) |
| 409 | `OWNER_CANNOT_LEAVE` | Owner tries to leave |
| 409 | `OWNER_MUST_TRANSFER` | Owner tries to delete their account while the household has other members |
| 409 | `CONFIRMATION_MISMATCH` | Typed household name does not match on delete |
| 409 | `EMAIL_TAKEN` | Sign up with an existing email |
| 409 | `STALE_VERSION` | Optimistic lock conflict |
| 409 | `STEP_LOCKED` | Completing a step before the previous one (FR-TASK-05) |
| 409 | `INVALID_STATE` | Action not valid for the current status (e.g. cooking a cancelled meal) |
| 409 | `UNDO_EXPIRED` | Undo window passed or already undone |
| 409 | `UNDO_CONFLICT` | Data changed since the batch, so it cannot be safely reversed |
| 409 | `DUPLICATE` | Unique conflict that cannot be merged (e.g. same custom ingredient name) |
| 409 | `IN_USE` | Delete blocked because the resource is referenced (e.g. a custom ingredient used by a recipe) |
| 409 | `REQUEST_IN_PROGRESS` | Same idempotency key still processing |
| 413 | `FILE_TOO_LARGE` | Photo > 5 MB |
| 415 | `UNSUPPORTED_FILE_TYPE` | Not JPG, PNG or WEBP (checked by content) |
| 422 | `IDEMPOTENCY_KEY_REUSED` | Key reused on a different endpoint |
| 423 | `ACCOUNT_LOCKED` | 5 failed logins in 15 minutes (FR-ACC-05) |
| 429 | `RATE_LIMITED` | Section 12 |
| 500 | `INTERNAL_ERROR` | Unexpected; details only in logs |
| 503 | `SERVICE_UNAVAILABLE` | Database unavailable |

Integration failures (image storage, push, weather, email) are **not** returned as 5xx when the main action can still succeed. They are reported through `warnings` (Section 7.2).

---

## 6. Pagination, Filtering and Sorting

### 6.1 Page envelope

Paginated list endpoints return:

| Field | Type | Description |
|---|---|---|
| `items` | array | The page of results |
| `page` | integer | Zero-based page number |
| `size` | integer | Page size used |
| `totalItems` | integer | Total matching items |
| `totalPages` | integer | — |

Parameters: `page` (default 0) and `size` (default 50, maximum 100). Values out of range return `400`.

### 6.2 Which lists are paginated

| Paginated (can grow) | Not paginated (bounded by the PRD) |
|---|---|
| Pantry items, pantry log, recipes, notifications, chore history, device log, saved outfits, wardrobe items | Tasks for one day, chore occurrences for ≤ 14 days, shopping list, meal plans for ≤ 14 days, devices, members, templates, ingredient autocomplete (max 10), outfit suggestions (max 3) |

Unpaginated lists return a plain JSON array.

### 6.3 Filtering and sorting

- Filters are query parameters named after the field they filter.
- Multiple values: repeat the parameter (`?category=DAIRY&category=VEGETABLES`); values within one parameter are OR, different parameters are AND.
- Free-text search: `q` (2–60 characters, case-insensitive contains match).
- Sorting: `sort=<field>` or `sort=-<field>` (descending), only on fields listed per endpoint. Each endpoint has a documented default sort.
- Personal data (emails, names) is never accepted in query strings, because URLs are logged.

---

## 7. Shared Schemas

Schemas are named so they map directly to generated TypeScript types. "R/O" = read-only (in responses only).

### 7.1 Common value objects

| Schema | Fields |
|---|---|
| `Quantity` | `amount` (number > 0, ≤ 3 decimals), `unit` (`unit` enum) |
| `UserRef` | `id`, `name`, `colourIndex` (1–10). Used for assignees and attribution. `null` with `formerMember: true` when the user no longer exists or left (DR-03) |
| `IngredientRef` | `id`, `name`, `category`, `canonicalUnit`, `isCustom` |
| `Recurrence` | `type` (`recurrence_type`); `weekdays` (array of `MON`…`SUN`, only for `WEEKLY`, 1–7 items); `monthDay` (1–31, only `MONTHLY`); `intervalDays` (2–365, only `EVERY_N_DAYS`) |

### 7.2 Action results, linked changes and warnings

Endpoints that can trigger intelligence rules (Section 9.3) return an `ActionResult` instead of a bare resource:

| Field | Type | Description |
|---|---|---|
| `data` | object | The primary resource after the action (schema named per endpoint) |
| `linkedChanges` | `LinkedChanges` or `null` | Present when rules changed other modules |
| `suggestions` | array of `Suggestion` | Optional follow-ups needing user confirmation (R7, R8, R10) |
| `warnings` | array of `Warning` | Non-fatal integration problems |

`LinkedChanges`:

| Field | Type | Description |
|---|---|---|
| `actionBatchId` | uuid | Pass to `POST /action-batches/{id}/undo` |
| `undoExpiresAt` | instant | End of the 30-minute undo window (AD7) |
| `changes` | array | Each: `module` (`TASKS`, `PANTRY`, `RECIPES`, `SHOPPING`, `WARDROBE`), `kind` (`CREATED`, `UPDATED`, `DELETED`), `summary` (user-facing sentence, ≤ 200 chars), `targetId` (uuid), `targetPath` (in-app route) |

`Suggestion`:

| Field | Type | Description |
|---|---|---|
| `type` | enum | `UPDATE_PANTRY` (R4), `NEXT_STEP_REMINDER` (R7), `RESCHEDULE` (R8), `IRON_OUTFIT` (R10) |
| `message` | string | e.g. "Remind you to dry clothes in 60 min?" |
| `acceptAction` | object | `method`, `path`, `body`: the exact request the client sends if the user accepts. It always calls an endpoint the user could call directly, so the user's normal permissions apply |

`Warning`:

| Field | Type | Description |
|---|---|---|
| `code` | enum | `PUSH_UNAVAILABLE`, `IMAGE_UPLOAD_FAILED`, `WEATHER_UNAVAILABLE`, `UNIT_NEEDS_CHECK` |
| `message` | string | User-facing message (from PRD §13.3) |

### 7.3 Account and household

**`Me`** (R/O)

| Field | Type | Notes |
|---|---|---|
| `id`, `name`, `email` | — | — |
| `briefingTime` | local time | — |
| `household` | `HouseholdSummary` or `null` | `null` → onboarding |
| `role` | `OWNER`, `MEMBER`, or `null` | — |
| `colourIndex` | integer or `null` | — |

**`HouseholdSummary`**: `id`, `name`, `timezone`.

**`Household`** (R/O, plus PATCH fields)

| Field | Type | Writable (Owner) | Validation |
|---|---|:-:|---|
| `id` | uuid | | |
| `name` | string | ✓ | 1–60 chars |
| `timezone` | string | ✓ | Valid IANA zone |
| `dietaryPreference` | `diet` or null | ✓ | DB1: household-level |
| `preferredCuisines` | array of `cuisine` | ✓ | Unique values |
| `inviteCode` | string | | **Owner only**; omitted for Members |
| `members` | array of `HouseholdMember` | | Ordered by `joinedAt` |
| `version` | integer | required on PATCH | |

**`HouseholdMember`** (R/O): `userId`, `name`, `role`, `colourIndex`, `joinedAt`, `isCurrentUser`. No email (API1).

### 7.4 Tasks and chores

**`Task`**

| Field | Type | Writable | Validation / notes |
|---|---|:-:|---|
| `id` | uuid | | |
| `title` | string | ✓ | 1–120 chars, required on create |
| `notes` | string | ✓ | ≤ 1000 |
| `dueDate` | local date | ✓ | — |
| `dueTime` | local time | ✓ | Requires `dueDate` |
| `priority` | `priority` | ✓ | Default `MEDIUM` |
| `reminderOffsetMinutes` | integer or null | ✓ | 0 (at the due time), 5, 15, 30, 60; requires `dueTime`. Default 15 when `dueTime` is set (US-15) |
| `recurrence` | `Recurrence` | ✓ | Requires `dueDate` unless `NONE` |
| `status` | `PENDING`, `DONE`, `SKIPPED` | | Changed only via complete/reopen |
| `completedAt` | instant | | — |
| `isOverdue` | boolean | | Computed in the household timezone |
| `source` | `MANUAL`, `TEMPLATE`, `RULE` | | `RULE` tasks show the HOMI tag (DESIGN §7.13) |
| `mealPlanId` | uuid or null | | Cooking tasks only |
| `steps` | array of `TaskStep` | ✓ | 0–20. On create/PATCH: an array of `{ id?, title }` in order. Existing steps keep their `id`; omitted steps are deleted; new steps have no `id`. Steps that are `DONE` cannot be removed or reordered (`409 INVALID_STATE`) |
| `stepProgress` | object | | `{ done, total }` |
| `version` | integer | required on PATCH | |

**`TaskStep`** (R/O except `title`): `id`, `title` (1–120), `order`, `status` (`PENDING`, `DONE`), `locked` (boolean, FR-TASK-05), `completedAt`.

**`TaskTemplate`** (R/O): `id`, `code`, `name`, `defaultRecurrence`, `steps` (array of strings).

**`RescheduleOptions`** (R/O): `laterToday` (`{ dueDate, dueTime }` or `null` per FR-INT-05), `tomorrow` (`{ dueDate, dueTime }`).

**`Chore`**

| Field | Type | Writable | Validation |
|---|---|:-:|---|
| `id` | uuid | | |
| `title` | string | ✓ | 1–120 |
| `category` | `chore_category` | ✓ | Default `OTHER` |
| `recurrence` | `Recurrence` | ✓ | Required; type cannot be `NONE` |
| `startDate` | local date | ✓ | Default today |
| `dueTime` | local time | ✓ | Optional |
| `assignee` | `UserRef` or null | write as `assigneeUserId` | Must be a current member (`400 VALIDATION_FAILED` otherwise) |
| `createdBy` | `UserRef` | | |
| `active` | boolean | ✓ | Pause/resume (FR-CHORE-08) |
| `canDelete` | boolean | | Convenience flag computed from Section 4.3; server re-checks |
| `version` | integer | required on PATCH | |

**`ChoreOccurrence`** (R/O): `id`, `choreId`, `title`, `category`, `dueDate`, `dueTime`, `scheduledDate`, `assignee` (`UserRef`), `status` (`PENDING`, `DONE`, `MISSED`), `isOverdue`, `completedBy` (`UserRef`), `completedAt`, `canComplete` (computed).

### 7.5 Pantry

**`Ingredient`** (R/O): `id`, `name`, `aliases`, `category`, `canonicalUnit`, `defaultThreshold`, `isCustom`.

**`PantryItem`**

| Field | Type | Writable | Notes |
|---|---|:-:|---|
| `id` | uuid | | |
| `ingredient` | `IngredientRef` | on create as `ingredientId` | |
| `unit` | `unit` | on create only | Defaults to the ingredient's canonical unit |
| `totalQuantity` | number | | Sum of batches |
| `lowStockThreshold` | number | ✓ | ≥ 0 |
| `storageLocation` | `storage_location` or null | ✓ | |
| `status` | array of enum | | Any of `EXPIRING_SOON`, `EXPIRED`, `LOW_STOCK`, `OUT_OF_STOCK` (FR-PAN-05) |
| `nearestExpiryDate` | local date or null | | |
| `batches` | array of `PantryBatch` | | Ordered by expiry, nulls last |
| `updatedBy` | `UserRef` | | |
| `updatedAt` | instant | | |

**`PantryBatch`** (R/O): `id`, `quantity`, `expiryDate`, `status` (`OK`, `EXPIRING_SOON`, `EXPIRED`, `EXPIRED_KEPT`).

**`PantryLogEntry`** (R/O): `id`, `changeAmount`, `unit`, `reason`, `user` (`UserRef` or null), `createdAt`.

### 7.6 Recipes, meal plans and shopping

**`RecipeCard`** (R/O, list item): `id`, `name`, `cuisine`, `diet`, `mealTypes`, `prepMinutes`, `difficulty`, `imageUrl`, `isCustom`, `isFavourite`, `matchScore` (0–100 integer), `missingEssential` (array of ingredient names, empty if none), `usesExpiringItems` (boolean), `availableCount`, `requiredCount`, `nutrition`.

**`Nutrition`** (R/O, per serving, estimated from the ingredients, ADR 0034): `calories`, `proteinG`, `carbsG`, `fatG`, `fibreG`, `ironMg`, `calciumMg`, `vitaminCMg`, `benefits` (array, the most important first; the thresholds are in `NutritionBenefit`), `isComplete` (false when an ingredient has no nutrition data, so the real values are higher). Null when no ingredient has any.

**`Recipe`** (detail; writable fields for custom recipes)

| Field | Type | Writable | Validation |
|---|---|:-:|---|
| All `RecipeCard` fields | | | |
| `description` | string | ✓ | ≤ 500 |
| `name`, `cuisine`, `diet`, `mealTypes`, `prepMinutes`, `difficulty` | | ✓ | Per DATABASE.md §4.6 |
| `servings` | integer | ✓ | 1–20 (base servings) |
| `steps` | array of strings | ✓ | 1–30 items, each 1–1000 chars |
| `ingredients` | array of `RecipeIngredient` | ✓ | 1–40 items, unique ingredient IDs |
| `availability` | array of `IngredientAvailability` | | Computed for the requested `servings`, `spice` and `extras`; `nutrition` follows them too. `servings` and `ingredients` stay as the recipe is written |
| `createdBy` | `UserRef` | | Custom only |
| `spiceLevel`, `extras`, `options` | | | The choices applied (FR-COOK-13), and the spice levels and extras this recipe offers |
| `canEdit` | boolean | | Computed |
| `version` | integer | required on PATCH | |

**`RecipeIngredient`**: `ingredientId` (write) / `ingredient` (`IngredientRef`, read), `quantity`, `unit`, `isEssential`.

**`IngredientAvailability`** (R/O): `ingredient`, `needed` (`Quantity`), `have` (`Quantity` or null), `state` (`AVAILABLE`, `NOT_ENOUGH`, `MISSING`, `CHECK_QUANTITY`, `STAPLE`), `isEssential`.

**`MealPlan`** (R/O): `id`, `recipeId` (nullable), `recipeName`, `plannedDate`, `plannedTime`, `servings`, `spiceLevel`, `extras`, `status` (`PLANNED`, `COOKED`, `CANCELLED`), `cookingTaskId` (null unless the task is the caller's own, ADR 0016), `createdBy`, `cookedAt`.

**`DeductionPreview`** (R/O): `mealPlanId`, `lines` (array of `{ pantryItemId (nullable), ingredient, deduct (Quantity), currentlyHave (Quantity or null), remainingAfter (Quantity or null), state }`).

**`ShoppingItem`**

| Field | Type | Writable | Validation |
|---|---|:-:|---|
| `id` | uuid | | |
| `ingredient` | `IngredientRef` or null | on create as `ingredientId` | Exactly one of `ingredientId` / `customName` |
| `customName` | string or null | on create | 1–60 |
| `quantity` | `Quantity` or null | ✓ | — |
| `category` | `ingredient_category` | | `OTHER` for custom names; used for grouping (FR-SHOP-02) |
| `bought` | boolean | ✓ | — |
| `sources` | array | | Each: `source` (`MANUAL`, `LOW_STOCK`, `RECIPE`), `mealPlanId`, `recipeName`, `isAutomatic` |
| `addedBy` | `UserRef` or null | | null when added by a rule |
| `createdAt` | instant | | |

### 7.7 Wardrobe, devices, intelligence and notifications

**`ClothingItem`**: `id`, `name` (≤ 60), `category`, `clothingType` (nullable; must be a kind of `category`, else `400`; cleared when the category changes), `colour`, `occasions` (1–6 unique), `seasons` (1–4 unique), `warmth` (`LIGHT`, `MEDIUM`, `WARM`), `rainReady`, `photoUrl` (R/O), `thumbnailUrl` (R/O), `lastWornOn` (R/O), `createdAt` (R/O), and what HOMI saw in the photo (R/O, ADR 0032): `garmentType`, `pattern`, `tagSource` (`MANUAL`, `AI`, `PHOTO`), `needsReview` (cleared by any edit).

**`OutfitSuggestion`** (R/O): `items` (array of `ClothingItem`, 2–7), `occasion`, `score` (0–100), `reason` (e.g. "Neutral colours, not worn this week").

**`Outfit`** (R/O): `id`, `items`, `occasion`, `saved`, `lastWornOn`, `createdAt`.

**`OutfitSuggestionsResponse`** (R/O): `suggestions` (0–3), `missingCategories` (array of `clothing_category`, FR-WARD-07), `weather` (`{ condition, temperatureC, source }` or null).

**`OutfitOptionsResponse`** (R/O, ADR 0032): `understood` (`{ occasion, occasionGuessed, date, priorities, colour }`; `occasionGuessed` when the text named no known occasion), `city` and `weather` (or null), `options` (0–3 `OutfitOption`), `missingCategories`, `gaps` (`{ category, title, reason }`: what to add to the wardrobe), `warnings`.

**`OutfitOption`** (R/O): `title`, `items`, `score` (0–100), `aspects` (`{ aspect, score }`, most important first: `OCCASION`, `WEATHER`, `FRESHNESS`, `REQUEST`, `COLOUR`), `pros`, `cons` (at least 1), `extras` (`OutfitExtra`; empty for trips).

**`OutfitExtra`** (R/O): a layer or accessory that can be added: `category`, `clothingType` (or null), `fit` (`RECOMMENDED`, `OPTIONAL`, `NOT_TODAY`), `reason`, `items` (up to 4 owned pieces), `idea` (what to look for, only when `items` is empty).

**`DayWeather`** (R/O): `date`, `condition`, `minC`, `maxC`, `feelsLikeC`, `rainChance` (null for `TYPICAL`), `windKph`, `source` (`FORECAST`, or `TYPICAL`: the same date last year).

**`Trip`** (R/O): `id`, `city`, `startsOn`, `endsOn`, `bag`, `days` (`{ date, occasion, weather, outfit }`), `clothes` (`{ key, item, wornDates, wornInTransit }`), `essentials` (`{ key, label, quantity, reason }`), `packedKeys`, `spaceUsed`, `capacity`, `tips`, `gaps`.

**`Device`**: `id`, `name` (1–40), `type`, `room` (1–40), `isOn` (R/O except via state endpoint), `lastChangedAt`, `lastChangedBy`, `simulated` (always `true` in the MVP).

**`DeviceSchedule`**: `id`, `turnOn` (boolean), `timeOfDay`, `weekdays` (array of `MON`…`SUN`, 1–7), `active`, `nextRunAt` (R/O).

**`WhatsNextItem`** (R/O): `rank` (1–3), `kind` (`TASK`, `STEP`, `CHORE`, `EXPIRING_ITEM`, `GROCERY_RUN`), `title`, `reason`, `reasonSeverity` (`DANGER`, `ATTENTION`, `INFO`; DESIGN §3.3), `targetId`, `targetPath`, `quickAction` (`COMPLETE_TASK`, `COMPLETE_CHORE`, or `OPEN`).

**`Briefing`** (R/O): `date`, `generatedAt`, `tasksToday` (`{ count, items: [ { id, title, dueTime } ] }`, max 5 items), `choresToday` (same shape), `expiringSoon` (max 5 `{ pantryItemId, name, expiryDate }`), `lowStockCount`, `mealSuggestion` (`RecipeCard` or null), `outfitSuggestion` (`OutfitSuggestion` or null), `missedYesterday` (max 5, the fields of `ChoreOccurrence`; schema `MissedChore`). Empty sections are returned empty; the UI hides them (DESIGN §7.17).

**`RuleSetting`**: `ruleId` (`R1`–`R11`), `name`, `description`, `enabled`.

**`Notification`** (R/O): `id`, `type`, `title`, `body`, `targetPath`, `read`, `createdAt`.

**`NotificationSettings`**: `pushPermissionRegistered` (R/O boolean: at least one push subscription exists), `types` (array of `{ type, enabled }` for all 8 types).

---

## 8. Endpoints

**Legend:** Auth level per Section 2.7 · **IK** = requires `Idempotency-Key` · **AR** = returns `ActionResult` · **P** = paginated · **RL** = special rate limit (Section 12).

### 8.1 Auth

| Method | Path | Auth | Purpose | Request | Success response | Notes |
|---|---|---|---|---|---|---|
| POST | `/auth/signup` | PUBLIC | Create account (US-01) | `name` (1–80), `email` (valid, ≤ 254), `password` (Section 3.5) | `201` Token response + refresh cookie | RL. `409 EMAIL_TAKEN` |
| POST | `/auth/login` | PUBLIC | Log in (US-02) | `email`, `password` | `200` Token response + refresh cookie | RL. `401 INVALID_CREDENTIALS`, `423 ACCOUNT_LOCKED` |
| POST | `/auth/refresh` | Cookie | New access token | No body; header `X-HOMI-Refresh: 1` | `200` Token response + rotated cookie | RL. `401 REFRESH_INVALID` clears cookie |
| POST | `/auth/logout` | Cookie | End session | No body; header `X-HOMI-Refresh: 1` | `204`, cookie cleared | Always `204`, even if the cookie is missing |
| POST | `/auth/password` | USER | Change password | `currentPassword`, `newPassword` | `204` | Revokes all other sessions. RL |
| POST | `/auth/password-reset/request` | PUBLIC | Start password reset (US-06, ADR 0012) | `email` | `202` always, with the same message whether or not the email exists | RL |
| POST | `/auth/password-reset/confirm` | PUBLIC | Complete reset (ADR 0012) | `token` (from the email link), `newPassword` | `204` | Revokes all sessions. `401 RESET_TOKEN_INVALID`. RL |

The reset link format is `{APP_BASE_URL}/reset-password#token=<token>`. The token is put in the URL **fragment**, which browsers never send to servers or to `Referer` headers, and the page posts it in the body.

### 8.2 Me

| Method | Path | Auth | Purpose | Request | Response |
|---|---|---|---|---|---|
| GET | `/me` | USER | Current user and membership (drives route guards) | — | `200 Me` |
| PATCH | `/me` | USER | Update profile and preferences (US-07) | `name`, `briefingTime` | `200 Me` |
| GET | `/me/notification-settings` | USER | Read notification toggles (US-74) | — | `200 NotificationSettings` |
| PUT | `/me/notification-settings` | USER | Replace toggles | `types`: array of `{ type, enabled }` (all 8 required) | `200 NotificationSettings` |
| DELETE | `/me` | USER | Delete own account (DR-03) | `password` | `204`. `409 OWNER_MUST_TRANSFER` if Owner with other members. If sole member, the household is deleted too (ADR 0013). `400` with `fieldErrors` on `password` if it is wrong. Clears the refresh cookie. RL |

### 8.3 Household

| Method | Path | Auth | Purpose | Request | Response | Notes |
|---|---|---|---|---|---|---|
| POST | `/households` | USER | Create household (US-03, J1) | `name`, optional `timezone` | `201 Household` | Caller becomes Owner. Default staples created. `409 ALREADY_IN_HOUSEHOLD` |
| POST | `/households/join` | USER | Join with code (US-04) | `inviteCode` (6 chars, case-insensitive) | `200 Household` | RL. `404 INVITE_CODE_INVALID`, `409 HOUSEHOLD_FULL`, `409 ALREADY_IN_HOUSEHOLD`. Notifies existing members (`HOUSEHOLD` type) |
| GET | `/household` | MEMBER | Household details and members (S31) | — | `200 Household` | `inviteCode` only for Owner |
| PATCH | `/household` | OWNER | Edit settings (FR-HH-07) | `name`, `timezone`, `dietaryPreference`, `preferredCuisines`, `version` | `200 Household` | Changing timezone recomputes reminder times |
| POST | `/household/invite-code/regenerate` | OWNER | New code, old one stops working (US-05) | — | `200 { inviteCode }` | — |
| DELETE | `/household/members/{userId}` | OWNER | Remove a member (US-05) | — | `204` | Cannot remove self (`409 INVALID_STATE`). Removed user's personal data in the household is deleted (DATABASE.md §5.1); their sessions stay valid but every MEMBER call returns `403 HOUSEHOLD_REQUIRED` |
| POST | `/household/transfer-ownership` | OWNER | Make another member Owner | `userId` | `200 Household` | Caller becomes Member |
| POST | `/household/leave` | MEMBER | Leave household | — | `204` | `409 OWNER_CANNOT_LEAVE` |
| DELETE | `/household` | OWNER | Delete household and all data (FR-HH-06) | `confirmName` (must equal the household name exactly) | `204` | `409 CONFIRMATION_MISMATCH`. Cloudinary images deleted after commit |
| GET | `/household/pantry-staples` | MEMBER | Staples list (FR-COOK-04) | — | `200` array of `IngredientRef` | — |
| PUT | `/household/pantry-staples` | OWNER | Replace staples | `ingredientIds` (0–50, unique, visible ingredients) | `200` array of `IngredientRef` | — |
| GET | `/household/rules` | OWNER | Automation rule toggles (US-75) | — | `200` array of `RuleSetting` | — |
| PUT | `/household/rules` | OWNER | Save rule toggles | `rules`: array of `{ ruleId, enabled }`, each rule at most once | `200` array of `RuleSetting` (all 11) | A rule that is left out keeps its current value, so the client may send only what changed. `400` if a rule is sent twice |

### 8.4 Tasks (My Day)

| Method | Path | Auth | Purpose | Request / query | Response | Notes |
|---|---|---|---|---|---|---|
| GET | `/tasks` | MEMBER | Tasks for My Day (S8, FR-TASK-02) | `date` (required): returns tasks due that date, undated pending tasks, and (only when `date` is today) overdue tasks. `includeCompleted` (default true) | `200` array of `Task` (top-level only, with steps) | Sorted: overdue, timed by time then priority, anytime. Own tasks only |
| POST | `/tasks` | MEMBER | Create task (US-10, US-11, US-13) | `Task` writable fields | `201 Task` | — |
| GET | `/tasks/{id}` | SELF | Task detail (S10) | — | `200 Task` | Steps included |
| PATCH | `/tasks/{id}` | SELF | Edit task | Writable fields + `version`. Optional `scope`: `THIS` (default) or `FUTURE` for recurring tasks | `200 Task` | `FUTURE` updates this and later occurrences' shared fields |
| DELETE | `/tasks/{id}` | SELF | Delete | Query `scope`: `THIS` (default) or `SERIES` | `204` | Deleting a cooking task does not cancel its meal plan |
| POST | `/tasks/{id}/complete` | SELF | Complete a task **or a step** (US-12, J4) | — | `200` **AR** (`data`: parent `Task`) | `409 STEP_LOCKED`. Completing the last step completes the parent. Completing a recurring task creates the next occurrence. Completing a cooking task adds a `DeductionPreview` pointer in `suggestions` (R4). R7 suggestion for the next step |
| POST | `/tasks/{id}/reopen` | SELF | Undo completion (US-12) | — | `200 Task` | Reopening a step reopens the parent and locks later steps (FR-TASK-06) |
| GET | `/tasks/{id}/reschedule-options` | SELF | Options for a missed task (J8, FR-INT-05) | — | `200 RescheduleOptions` | — |
| POST | `/tasks/{id}/reschedule` | SELF | Move a task | `dueDate`, `dueTime` (optional) | `200 Task` | Recomputes the reminder |
| GET | `/task-templates` | MEMBER | List templates (FR-TASK-07) | — | `200` array of `TaskTemplate` | — |
| POST | `/tasks/from-template` | MEMBER | Create from template (US-14) | `templateId`, `dueDate`, `dueTime`, `reminderOffsetMinutes` (optional) | `201 Task` | `source = TEMPLATE` |

### 8.5 HomeCare

| Method | Path | Auth | Purpose | Request / query | Response | Notes |
|---|---|---|---|---|---|---|
| GET | `/chores` | MEMBER | All chores (management list) | `active` (optional boolean) | `200` array of `Chore` | Sorted by title |
| POST | `/chores` | MEMBER | Create chore (US-20, US-21, US-24) | `Chore` writable fields | `201 Chore` | Generates occurrences for the next 7 days |
| GET | `/chores/{id}` | MEMBER | Chore detail | — | `200 Chore` | — |
| PATCH | `/chores/{id}` | MEMBER | Edit, reassign, pause/resume | Writable fields + `version` | `200 Chore` | Regenerates future pending occurrences |
| DELETE | `/chores/{id}` | MEMBER* | Delete chore | — | `204` | *Owner or creator, else `403 FORBIDDEN_ACTION` |
| GET | `/chore-occurrences` | MEMBER | Chore board and My Day chores (S11, S8, FR-CHORE-04) | `from`, `to` (local dates, max 14-day range, required); `assignee` (`me`, `unassigned`, or a user ID; repeatable); `status` (repeatable); `category` (repeatable) | `200` array of `ChoreOccurrence` | Sorted by due date, time, title. Includes yesterday's missed occurrences when `from` is today (FR-CHORE-03) |
| POST | `/chore-occurrences/{id}/complete` | MEMBER* | Complete (US-22) | — | `200 ChoreOccurrence` | *Section 4.3. A `MISSED` occurrence can still be completed |
| POST | `/chore-occurrences/{id}/reopen` | MEMBER* | Undo completion | — | `200 ChoreOccurrence` | Returns to `PENDING`, or `MISSED` if its due date has passed |
| POST | `/chore-occurrences/{id}/reschedule` | MEMBER* | Move a pending or missed occurrence (R11, J5) | `dueDate` (today or later, within 14 days) | `200 ChoreOccurrence` | Status becomes `PENDING` |
| GET | `/chores/history` | MEMBER | 30-day history (S13, FR-CHORE-07) | `days` (1–30, default 30); `page`, `size` | `200 { summary: [ { member: UserRef, done, missed } ], occurrences: Page<ChoreOccurrence> }` | P. Sorted by due date, newest first |

### 8.6 Pantry

| Method | Path | Auth | Purpose | Request / query | Response | Notes |
|---|---|---|---|---|---|---|
| GET | `/ingredients` | MEMBER | Autocomplete (FR-PAN-02) | `q` (1–60, required), `limit` (1–10, default 6) | `200` array of `Ingredient` | Matches name and aliases; system + own custom; prefix matches first |
| POST | `/ingredients` | MEMBER | Create a custom ingredient ("Add 'X' as new item") | `name` (1–60), `category`, `canonicalUnit`, `defaultThreshold` (optional) | `201 Ingredient` | `409 DUPLICATE` if the name matches a system or own custom ingredient (response includes the existing one in `current`) |
| GET | `/pantry-items` | MEMBER | Pantry list (S14) | `status` (`EXPIRING_SOON`, `EXPIRED`, `LOW_STOCK`, `OUT_OF_STOCK`; repeatable), `location` (repeatable), `category` (repeatable), `q`, `includeHidden` (default false; FR-PAN-06), `sort` (`name` default, `expiry`); `page`, `size` | `200 Page<PantryItem>` | P |
| POST | `/pantry-items` | MEMBER | Add stock (US-30) | `ingredientId`, `quantity` (`Quantity`), `expiryDate` (optional, today−30 days to +5 years), `lowStockThreshold` (optional), `storageLocation` (optional) | `201 PantryItem` (new) or `200 PantryItem` (merged into existing item/batch, FR-PAN-04) | Quantity is converted to the item's unit if compatible, else `400 UNIT_INCOMPATIBLE` |
| GET | `/pantry-items/{id}` | MEMBER | Item detail | — | `200 PantryItem` | — |
| PATCH | `/pantry-items/{id}` | MEMBER | Edit settings (US-31) | `lowStockThreshold`, `storageLocation` | `200 PantryItem` | Quantities change only via `/adjust` |
| POST | `/pantry-items/{id}/adjust` | MEMBER | Stepper and "Used it all" (US-34) | `delta` (non-zero number, in the item's unit) **or** `setToZero: true`; optional `batchId` (target batch for positive deltas; negatives always consume earliest expiry first, FR-PAN-07) | `200` **AR** (`data`: `PantryItem`) | Delta model prevents lost updates (ARCHITECTURE.md §5.3). Over-deduction clamps to 0 with warning `UNIT_NEEDS_CHECK`-style message (PRD §13.3). May trigger R1 |
| POST | `/pantry-batches/{id}/discard` | MEMBER | Discard an expired batch (FR-PAN-09) | — | `200` **AR** (`data`: `PantryItem`) | Logs `DISCARDED`. May trigger R1 |
| POST | `/pantry-batches/{id}/keep` | MEMBER | Keep an expired batch | — | `200 PantryItem` | Stops expiry prompts for that batch |
| DELETE | `/pantry-items/{id}` | MEMBER | Remove item entirely | — | `204` | — |
| GET | `/pantry-items/{id}/log` | MEMBER | Change history (FR-PAN-08) | `page`, `size` | `200 Page<PantryLogEntry>` | P. Newest first |

### 8.7 Recipes and meal plans

| Method | Path | Auth | Purpose | Request / query | Response | Notes |
|---|---|---|---|---|---|---|
| GET | `/recipes` | MEMBER | Ranked recipe list (S16, FR-COOK-03–05, FR-COOK-10) | `mealType`, `diet`, `cuisine` (repeatable), `maxPrepMinutes` (15, 30, 60 or any 1–600), `difficulty` (repeatable), `favouritesOnly` (bool), `usesIngredientId` (for "Find recipes" from expiring items), `availableOnly` (default false; true keeps recipes whose essential ingredients are all in the pantry), `highProtein` (bool), `q`; `page`, `size` | `200 Page<RecipeCard>` | P. Default filters come from household settings only in the UI; the API applies only what is sent. Fixed sort: FR-COOK-05 ranking |
| GET | `/recipes/{id}` | MEMBER | Recipe detail with availability (S17) | `servings` (1–20, default recipe servings), `spice` (`MILD`, `REGULAR`, `HOT`, `EXTRA_HOT`), `extras` (repeatable, ≤ 6) | `200 Recipe` | Quantities scaled linearly (FR-COOK-08). Extras per serving (FR-COOK-13) |
| POST | `/recipes` | MEMBER | Create custom recipe (US-44, S21) | `Recipe` writable fields | `201 Recipe` | Ingredients must be system or own custom |
| POST | `/recipes/ideas` | MEMBER | AI recipe ideas for this kitchen (S20a, ADR 0032). Saves nothing | All optional: `wish` (≤ 200), `mealType`, `diet` (default: the household's), `maxPrepMinutes` (1–600), `exclude` (≤ 40 names already shown) | `200 RecipeIdeas`: `ideas` (array of `{ name, description, cuisine, diet, mealTypes, prepMinutes, difficulty, servings, steps, ingredients }`) | RL. Each ingredient has `name`, `ingredient` (null when it isn't in the catalogue yet), `quantity`, `unit`, `isEssential`, `state`. Save one with `POST /recipes`. `503 SERVICE_UNAVAILABLE` when AI is off or fails. Can take up to 90 s |
| PATCH | `/recipes/{id}` | MEMBER* | Edit custom recipe | Writable fields + `version` | `200 Recipe` | *Owner or creator. `403 SYSTEM_RECIPE_READ_ONLY` |
| DELETE | `/recipes/{id}` | MEMBER* | Delete custom recipe | Query `cancelPlannedMeals` (bool) | `204` | If planned meals exist and the flag is not `true`: `409 IN_USE` with the count, so the UI can confirm (PRD §13.3) |
| PUT | `/recipes/{id}/photo` | MEMBER* | Upload or replace a custom recipe's photo (US-44, S21) | `multipart/form-data`, single part `file`, ≤ 5 MB, JPG/PNG/WEBP by content | `200 Recipe` plus `warnings` (empty on success) | *Owner or creator. RL. `403 SYSTEM_RECIPE_READ_ONLY`, `413 FILE_TOO_LARGE`, `415 UNSUPPORTED_FILE_TYPE`. If the upstream upload fails: `200` with the recipe unchanged and `warnings: [IMAGE_UPLOAD_FAILED]`. Raises `version` |
| DELETE | `/recipes/{id}/photo` | MEMBER* | Remove the photo | — | `200 Recipe` | *Owner or creator. Raises `version` |
| PUT | `/recipes/{id}/favourite` | MEMBER | Mark favourite (US-45) | — | `204` | Personal |
| DELETE | `/recipes/{id}/favourite` | MEMBER | Unmark favourite | — | `204` | — |
| POST | `/recipes/{id}/cook` | MEMBER | **Cook this** (US-43, J2, R2, R3) | `plannedDate` (today to +13 days), `plannedTime`, `servings` (1–20), `spiceLevel` (optional), `extras` (optional, ≤ 6) | `201` **AR** (`data`: `MealPlan`) | **IK**. One transaction: meal plan + shopping additions + cooking task + reminder. `linkedChanges` drives the toast (DESIGN §7.13) |
| GET | `/meal-plans` | MEMBER | Meal plan (S20, FR-COOK-09) | `from`, `to` (max 14-day range, required), `status` (repeatable) | `200` array of `MealPlan` | Sorted by date and time |
| POST | `/meal-plans/{id}/cancel` | MEMBER | Cancel a planned meal (FR-COOK-09) | — | `200` **AR** (`data`: `MealPlan`) | **IK**. Removes the cooking task and this meal's unbought shopping contributions. `409 INVALID_STATE` if not `PLANNED` |
| GET | `/meal-plans/{id}/deduction-preview` | MEMBER | Data for "Update pantry?" (S19, R4) | — | `200 DeductionPreview` | — |
| POST | `/meal-plans/{id}/cook-confirmation` | MEMBER | Confirm cooking (R5 → R1) | `deductions`: array of `{ ingredientId, quantity: Quantity }` (may be empty = "Skip") | `200` **AR** (`data`: `MealPlan`) | **IK**. Marks `COOKED`, deducts earliest-expiry first, may add low-stock items. `409 INVALID_STATE` if already cooked or cancelled |

### 8.8 Shopping list

| Method | Path | Auth | Purpose | Request / query | Response | Notes |
|---|---|---|---|---|---|---|
| GET | `/shopping-items` | MEMBER | Shopping list (S22) | — | `200` array of `ShoppingItem` | Sorted by category, then name; bought items last |
| POST | `/shopping-items` | MEMBER | Add manually (US-50) | `ingredientId` **or** `customName`; optional `quantity` | `201 ShoppingItem` (new) or `200 ShoppingItem` (merged, FR-SHOP-03) | — |
| PATCH | `/shopping-items/{id}` | MEMBER | Change quantity or tick/untick | `quantity`, `bought` | `200 ShoppingItem` | — |
| DELETE | `/shopping-items/{id}` | MEMBER | Remove | — | `204` | Removes all sources |
| POST | `/shopping/complete` | MEMBER | **Done shopping** (J3, FR-SHOP-04, R9) | `items`: array of `{ shoppingItemId, quantity: Quantity, expiryDate (optional), addToPantry (optional), category (optional) }` for bought items | `200` **AR** (`data`: array of updated `PantryItem`) | **IK**. Catalogue items are added to the pantry. Custom-name items are only removed from the list, unless `addToPantry` is `true` (default `false`): then `quantity` is required and the ingredient with that name is used, or created with `category` (default `OTHER`) (API3, ADR 0020) |
| GET | `/shopping/export` | MEMBER | Copy as text (FR-SHOP-05) | — | `200 text/plain` | Unbought items grouped by category, one per line with quantity |

### 8.9 Wardrobe

All wardrobe endpoints are **SELF**: users only ever see and change their own items.

| Method | Path | Auth | Purpose | Request / query | Response | Notes |
|---|---|---|---|---|---|---|
| GET | `/wardrobe/items` | SELF | Wardrobe grid (S24) | `category`, `clothingType`, `colour`, `occasion` (repeatable; a type narrows only its own category); `page`, `size` | `200 Page<ClothingItem>` | P. Newest first |
| POST | `/wardrobe/items` | SELF | Add item (US-60) | `ClothingItem` writable fields | `201 ClothingItem` | Photo uploaded separately so a failed upload never loses the item |
| POST | `/wardrobe/items/from-photo` | SELF | Add item from a photo; HOMI tags it (S25, ADR 0032) | `multipart/form-data`: `category`, `clothingType` (optional), `file` (as for the photo upload) | `201 ClothingItem` with `warnings` | RL. `413`, `415` as below. Photo store down: item saved, warning `IMAGE_UPLOAD_FAILED` |
| PATCH | `/wardrobe/items/{id}` | SELF | Edit tags | Writable fields | `200 ClothingItem` | — |
| DELETE | `/wardrobe/items/{id}` | SELF | Delete item | — | `204` | Removes outfits that become invalid; deletes the photo from Cloudinary after commit |
| PUT | `/wardrobe/items/{id}/photo` | SELF | Upload or replace photo (FR-WARD-02) | `multipart/form-data`, single part `file`, ≤ 5 MB, JPG/PNG/WEBP by content | `200 ClothingItem` | RL. `413 FILE_TOO_LARGE`, `415 UNSUPPORTED_FILE_TYPE`. Upstream failure → `200` with the unchanged item plus `warnings: [IMAGE_UPLOAD_FAILED]` (PRD INT-02) |
| DELETE | `/wardrobe/items/{id}/photo` | SELF | Remove photo | — | `200 ClothingItem` | — |
| GET | `/outfits/suggestions` | SELF | Outfit ideas (S26, FR-WARD-04/05) | `occasion` (required), `season` (optional), `useWeather` (bool, only if weather enabled), `shuffle` (0–20, default 0: returns the next set of combinations) | `200 OutfitSuggestionsResponse` | Not stored. Weather failure → `weather: null` + warning `WEATHER_UNAVAILABLE` |
| POST | `/outfits/wear` | SELF | Wear today (FR-WARD-06, J7) | `clothingItemIds` (2–7, valid combination), `occasion` | `200` **AR** (`data`: `Outfit`) | Updates last-worn dates. R10 `IRON_OUTFIT` suggestion when enabled (P2) |
| GET | `/outfits/saved` | SELF | Saved outfits (S27) | `page`, `size` | `200 Page<Outfit>` | P |
| POST | `/outfits/saved` | SELF | Save an outfit (US-63) | `clothingItemIds`, `occasion` | `201 Outfit` | Returns the existing outfit if the same set is already saved |
| DELETE | `/outfits/saved/{id}` | SELF | Unsave | — | `204` | — |
| POST | `/outfits/options` | SELF | Outfit options with pros and cons (S26, US-64, ADR 0032) | All optional: `text` (≤ 200), `occasion`, `date` (today to +14 days), `priorities`, `colour`, `shuffle` (0–20). Picked values win over the text | `200 OutfitOptionsResponse` | Changes nothing. `WEATHER_UNAVAILABLE` warning when the forecast fails |
| GET, PUT, DELETE | `/wardrobe/weather-city` | SELF | The user's city for the forecast | PUT: `name`, `region`, `latitude`, `longitude` | `200 { city }` (null when not set), DELETE `204` | — |
| POST | `/wardrobe/cities/search` | SELF | Find a city | `name` | `200 City[]` | `503` when weather is off or fails |
| GET | `/wardrobe/trips` | SELF | Trips (S34) | — | `200 TripSummary[]` | — |
| POST | `/wardrobe/trips` | SELF | Plan a trip | `city`, `startsOn`, `endsOn` (≤ 21 days), `bag` (`DAYPACK`, `BACKPACK`, `SUITCASE`), `purposes` (1–6 occasions) | `201 Trip` | — |
| GET | `/wardrobe/trips/{id}` | SELF | Day plan and packing list (S35) | — | `200 Trip` | Worked out again on every read |
| PATCH | `/wardrobe/trips/{id}` | SELF | Change bag, occasions or ticks | `bag`, `dayOccasions` (one per day), `packedKeys` (replaces all) | `200 Trip` | — |
| DELETE | `/wardrobe/trips/{id}` | SELF | Delete a trip | — | `204` | — |

### 8.10 Smart Home (simulated; PRD D1)

| Method | Path | Auth | Purpose | Request | Response | Notes |
|---|---|---|---|---|---|---|
| GET | `/devices` | MEMBER | Device list (S28) | — | `200` array of `Device` | Sorted by room, name |
| POST | `/devices` | MEMBER | Add virtual device (US-80) | `name`, `type`, `room` | `201 Device` | `409 DUPLICATE` for the same name in the same room |
| PATCH | `/devices/{id}` | MEMBER | Rename or move | `name`, `room` | `200 Device` | — |
| DELETE | `/devices/{id}` | MEMBER | Remove | — | `204` | — |
| POST | `/devices/{id}/state` | MEMBER | Turn on or off (US-81) | `isOn` | `200 Device` | Logged. No real hardware is contacted |
| GET | `/devices/{id}/schedules` | MEMBER | Schedules (S29) | — | `200` array of `DeviceSchedule` | — |
| POST | `/devices/{id}/schedules` | MEMBER | Add schedule (US-82) | `turnOn`, `timeOfDay`, `weekdays`, `active` | `201 DeviceSchedule` | Max 10 per device |
| PATCH | `/device-schedules/{id}` | MEMBER | Edit schedule | Same fields | `200 DeviceSchedule` | — |
| DELETE | `/device-schedules/{id}` | MEMBER | Delete schedule | — | `204` | — |
| GET | `/devices/{id}/log` | MEMBER | Activity log | `page`, `size` | `200 Page<{ isOn, source, user, createdAt }>` | P |

### 8.11 Intelligence (dashboard)

| Method | Path | Auth | Purpose | Request | Response | Notes |
|---|---|---|---|---|---|---|
| GET | `/whats-next` | MEMBER | Top actions now (US-70, FR-INT-03) | — | `200` array of `WhatsNextItem` (0–3) | Empty array → "You're all caught up". Read-only, computed per request |
| GET | `/briefing/today` | MEMBER | Morning briefing (US-71, FR-INT-04) | — | `200 Briefing`, or `204` before the user's briefing time | Computed per request |
| POST | `/action-batches/{id}/undo` | MEMBER* | Undo linked changes (DESIGN §7.13) | — | `200 { undoneChanges: [ summary ] }` | **IK**. *Triggering user or Owner. `409 UNDO_EXPIRED`, `409 UNDO_CONFLICT` |

### 8.12 Notifications and push

| Method | Path | Auth | Purpose | Request / query | Response | Notes |
|---|---|---|---|---|---|---|
| GET | `/notifications` | USER | Notification centre (S30) | `unreadOnly` (bool); `page`, `size` | `200 Page<Notification>` | P. Newest first. Own only |
| GET | `/notifications/unread-count` | USER | Badge count (header on every page) | — | `200 { count }` | Cheap query (DATABASE.md index #35) |
| POST | `/notifications/{id}/read` | USER | Mark read | — | `204` | — |
| POST | `/notifications/read-all` | USER | Mark all read | — | `204` | — |
| POST | `/push-subscriptions` | USER | Register this browser for push (US-73) | `fcmToken` (1–4096), `userAgent` (≤ 200, optional) | `201` (new) or `200` (already registered) `{ id }` | If the token is registered to another user, it moves to the current user (shared device) |
| POST | `/push-subscriptions/unregister` | USER | Stop push on this browser (logout, permission revoked) | `fcmToken` | `204` | POST with a body so the token never appears in a URL or log |

### 8.13 Voice (ADR 0035)

| Method | Path | Auth | Purpose | Request / query | Response | Notes |
|---|---|---|---|---|---|---|
| GET | `/voice/alexa` | USER | Alexa link status (S32) | — | `200 { available, linked, linkedAt }` | `available` is false until the `ALEXA_*` variables are set |
| POST | `/voice/alexa/authorization` | USER | Agree to link Alexa (`/link-alexa`) | `clientId`, `redirectUri`, `state` | `200 { redirectUrl }` | Issues a single-use code, valid 5 minutes. `400` unless the client ID and redirect URI match the configuration exactly |
| DELETE | `/voice/alexa` | USER | Unlink every Alexa account | — | `204` | Ends all voice tokens |
| POST | `/voice/alexa/token` | PUBLIC | OAuth 2.0 token endpoint, called by Amazon | Form: `grant_type` = `authorization_code` (`code`, `redirect_uri`) or `refresh_token` (`refresh_token`). Client ID and secret as HTTP Basic or in the form | `200 { access_token, token_type, expires_in, refresh_token }` | Errors follow RFC 6749 (`{ error }`), not Problem Details. RL. Not in the OpenAPI document |
| POST | `/webhooks/alexa` | PUBLIC | Alexa skill requests | Alexa Skills Kit JSON | Alexa Skills Kit JSON | Section 11.3. RL. Not in the OpenAPI document |

### 8.14 Platform

| Method | Path | Auth | Purpose | Response |
|---|---|---|---|---|
| GET | `/actuator/health` | PUBLIC | Host health check | `200 { status: "UP" }` or `503`. No component details publicly |
| GET | `/api/v1/openapi.json` | PUBLIC in `dev`/`demo`; disabled in `prod` | Contract | OpenAPI document |

All other routes that are not under `/api/v1`, `/actuator` or a static asset return the React `index.html` (client-side routing). Unknown `/api/v1/*` routes return `404 NOT_FOUND` in Problem Details format, never the HTML page.

---

## 9. Internal Module Contracts

Modules communicate only through public service interfaces and domain events (ARCHITECTURE.md §4.3). These are not HTTP APIs, but their contracts are fixed here so module owners can work independently.

### 9.1 Public query and command interfaces

| Provider module | Interface | Operations | Used by |
|---|---|---|---|
| household | `HouseholdDirectory` | Get household (timezone, settings, disabled rules); list member IDs and names; check membership; get pantry staples | All modules |
| household | `HouseholdRuleSettings` | Replace the household's disabled rules | intelligence (`PUT /household/rules`) |
| pantry | `PantryQueryService` | Stock per ingredient in a given unit; items expiring within N days; low-stock items; the ingredient catalogue | recipes, intelligence, voice |
| pantry | `PantryCommandService` | Deduct quantity (earliest expiry first); add stock (with batch merge); restore a previous batch state (undo) | intelligence (R5, R9, undo) |
| recipes | `RecipeQueryService` | Top recipe for a meal type; recipes using an ingredient | intelligence (briefing, R6) |
| shopping | `ShoppingCommandService` | Add or merge item with source and `sourceKey`; remove a meal plan's contributions; count open items | intelligence (R1, R2), recipes (cancel), voice |
| tasks | `TaskCommandService` | Create rule task with `sourceKey` and reminder; create a task the user asked for by voice, with a reminder at the due time; delete task by meal plan. Suggested reminders (R7, R10) are created by the client with `POST /tasks` | intelligence (R3, undo), recipes (cancel meal), voice |
| tasks | `TaskQueryService` | Overdue, due-soon and next-unlocked-step tasks for a user; the user's cooking task per meal plan | intelligence (What's Next, briefing), recipes, voice |
| homecare | `ChoreQueryService` | Today's, overdue and yesterday-missed occurrences for a user | intelligence |
| wardrobe | `OutfitQueryService` | Today's best suggestion for a user (College/Office on weekdays, Casual at weekends) | intelligence (briefing) |
| wardrobe | `OutfitCommandService` | Undo a "Wear today" (remove the wear, restore last-worn dates) | intelligence (undo) |
| wardrobe | `PhotoStorage` | Check, store and delete a photo with the same rules as clothing photos | recipes (recipe photos) |
| notifications | `NotificationService` | Create notification with `dedupeKey` (push sent after commit) | All modules and jobs |
| tasks, homecare | `ReminderSource` (port defined by notifications) | Claim due reminders and mark them sent, returning the notifications to create | notifications (reminder dispatcher) |
| intelligence (interface in `common.web`) | `ActionBatchRecorder` | Start a batch for the current user action; record a change; add a suggestion; attach linked changes and suggestions to the response | recipes, pantry, shopping, tasks, wardrobe |

Rules:

- All operations take the household ID (and user ID where relevant) explicitly. Interfaces never read the HTTP request.
- Interfaces return module-specific read models, never JPA entities.
- Commands called from in-transaction rules run in the caller's transaction (ARCHITECTURE.md §4.4).

### 9.2 Domain events

| Event | Published by | Payload | Delivery |
|---|---|---|---|
| `PantryItemChanged` | pantry | householdId, pantryItemId, ingredientId, newTotal, unit, actionBatchId | In transaction |
| `PantryItemLowStock` | pantry | householdId, pantryItemId, ingredientId, total, threshold, actionBatchId | In transaction |
| `PantryItemExpiringSoon` | pantry (daily job) | householdId, pantryItemId, batchId, expiryDate | After commit |
| `RecipeScheduled` | recipes | householdId, userId, mealPlanId, recipeId, plannedDate, plannedTime, servings, actionBatchId | In transaction |
| `MealPlanCancelled` | recipes | householdId, mealPlanId, actionBatchId | In transaction |
| `MealCookedConfirmed` | recipes | householdId, userId, mealPlanId, deductions, actionBatchId | In transaction |
| `TaskCompleted` | tasks | householdId, userId, taskId, parentTaskId, mealPlanId, nextStepId | After commit |
| `TaskOverdue` | tasks (on read / daily job) | householdId, userId, taskId | After commit |
| `ChoreOccurrenceDue` | homecare (job) | householdId, occurrenceId, assigneeUserId | After commit |
| `ChoreMissed` | homecare (daily job) | householdId, occurrenceId, choreId, assigneeUserId | After commit |
| `ShoppingCompleted` | shopping | householdId, userId, items (ingredientId, quantity, expiryDate), actionBatchId | In transaction |
| `OutfitSelected` | wardrobe | householdId, userId, outfitId, wornOn | After commit |
| `PasswordChanged` | accounts | userId | In transaction (voice unlinks Alexa) |
| `MemberJoined` / `MemberRemoved` | household | householdId, userId | After commit; personal-data cleanup on `MemberRemoved` listens in transaction (DATABASE.md §5.1) |
| `HouseholdTimezoneChanged` | household | householdId | In transaction (tasks and homecare recompute reminder instants; devices recompute schedule runs) |

Event payloads contain IDs and values only, never names, emails or tokens.

### 9.3 Rule wiring

| Rule | Listens to | Calls | Returned to client as |
|---|---|---|---|
| R1 | `PantryItemLowStock` | `ShoppingCommandService` (source `LOW_STOCK`, key `R1:pantry_item:{id}`) | `linkedChanges` |
| R2 | `RecipeScheduled` | `PantryQueryService`, `ShoppingCommandService` (key `R2:meal_plan:{id}:ingredient:{id}`) | `linkedChanges` |
| R3 | `RecipeScheduled` | `TaskCommandService` (key `R3:meal_plan:{id}`) | `linkedChanges` |
| R4 | `TaskCompleted` with mealPlanId | — (client fetches deduction preview) | `suggestions` on complete |
| R5 | `MealCookedConfirmed` | `PantryCommandService` | `linkedChanges` |
| R6 | `PantryItemExpiringSoon` | `RecipeQueryService`, `NotificationService` | Notification |
| R7 | `TaskCompleted` with nextStepId | — | `suggestions` (`NEXT_STEP_REMINDER`) |
| R8 | `TaskOverdue` | — | `RescheduleOptions` via API |
| R9 | `ShoppingCompleted` | `PantryCommandService` | `linkedChanges` |
| R10 | `OutfitSelected` | — | `suggestions` (`IRON_OUTFIT`) |
| R11 | `ChoreMissed` | `NotificationService` | Notification |

Every rule checks `HouseholdDirectory` for disabled rules first and records a `rule_executions` row (FR-INT-02).

#### 9.3.1 How linked changes are undone

`POST /action-batches/{id}/undo` reverses each recorded change, newest first, through the owning module's public interface. A change with no way back gives `409 UNDO_CONFLICT` and nothing is undone.

| Change | Recorded as | Undone by |
|---|---|---|
| R1 item added to the list | `SHOPPING` `CREATE` on `shopping_items` | `ShoppingService.delete`. Stays on the list if someone has since added it by hand or for a recipe; `409 UNDO_CONFLICT` if already bought; nothing to do if already deleted |
| R2 missing ingredients | `SHOPPING` `UPDATE` on `shopping_item_sources`, state `{ mealPlanId }` | `ShoppingCommandService.removeMealPlanContributions` |
| R3 cooking task | `TASKS` `UPDATE` on `tasks`, state `{ mealPlanId }` | `TaskCommandService.deleteByMealPlan` |
| R5 cooked amounts | `PANTRY` `UPDATE` on `pantry_items`, state `{ ingredientId, deducted, unit }` | `PantryCommandService.addStock` (reason `UNDO`). Comes back as one batch without an expiry date until the pantry offers a batch restore |
| R9 restocked amounts | `PANTRY` `UPDATE` on `pantry_items`, state `{ ingredientId, added, addedUnit }` (also for a new item) | `PantryCommandService.deduct` (reason `UNDO`); `409 UNDO_CONFLICT` if some was already used |
| "Wear today" | `WARDROBE` `UPDATE` on `outfit_wears`, state `{ wornOn, lastWornOn, createdOutfit }` | `OutfitCommandService.undoWear` |

R3 and R9 record `UPDATE` rather than `CREATE` because a `CREATE` change carries no state (DATABASE.md §4.10), so their linked change `kind` is `UPDATED`.

`ActionBatchRecorder.start` stores the batch at once, because `pantry_log.action_batch_id` refers to it before a rule records its change. A batch without changes is never returned to the client.

---

## 10. External APIs and Integrations

### 10.1 Integration rules (all providers)

| Rule | Detail |
|---|---|
| Server-side only | Only the backend calls external APIs with credentials. The browser never holds a secret (Section 13.2) |
| Behind a port | Each provider is used through one interface with a real adapter and a fake adapter (ARCHITECTURE.md §11.1) |
| Outside transactions | No external call happens inside a database transaction. Calls happen after commit, or before the transaction for uploads |
| Timeouts | Every call has a connect and read timeout (values below). No call can hang a request thread |
| Retries | Only on network errors and HTTP 429/5xx, with exponential backoff and jitter, and only for safe operations |
| Simple circuit breaker | After 5 consecutive failures, the adapter skips calls for 60 seconds and returns "unavailable" immediately. Implemented in the adapter; no extra library |
| Minimal data | Send only the fields the provider needs (Section 14.1) |
| Logging | Log provider, operation, duration, outcome and request ID. Never log credentials, tokens, full payloads or personal data |
| Health | External providers are **not** part of `/actuator/health`, so a provider outage never marks the app unhealthy |

### 10.2 Firebase Cloud Messaging (push)

| Item | Detail |
|---|---|
| Purpose | Web push for reminders and alerts (FR-NOT-03, US-73) |
| Direction | Outbound from backend; FCM delivers to the browser's service worker |
| Server API | FCM HTTP v1 via the Firebase Admin SDK |
| Server auth | Firebase service account (secret, `FIREBASE_CREDENTIALS_JSON`) |
| Client setup | The frontend uses the **public** Firebase web config and VAPID public key to obtain an FCM token, then registers it with `POST /push-subscriptions` |
| When | After the notification row is committed (ARCHITECTURE.md §6.4), only if the type is enabled for the user (US-74) and the user has subscriptions |
| Payload | `title` (≤ 100 chars), `body` (≤ 300 chars), `targetPath`, `notificationId`, `type`. No email, user name of others beyond what the notification text already shows, or tokens |
| Message format | **Data-only** (all fields in `data`, no `notification` block): the service worker builds the notification itself, so a `notification` block would show it twice |
| Timeout / retry | 5 s; 1 retry on network error or 5xx/429 |
| Invalid token responses (`UNREGISTERED`, `INVALID_ARGUMENT`) | Delete that `push_subscriptions` row |
| Failure | Notification stays in the in-app centre (INT-01); `push_sent_at` stays null; logged as WARN |
| Rate | At most 1 push per notification per device. Daily jobs batch sends; no user can trigger pushes to others faster than the API rate limits allow |
| Service worker | Shows the notification; on click opens `targetPath` (validated to start with `/`) |

### 10.3 Cloudinary (images)

| Item | Detail |
|---|---|
| Purpose | Store and resize clothing photos and custom recipe images (FR-WARD-02, DR-08) |
| Direction | Backend → Cloudinary (signed upload and delete). Browser → Cloudinary CDN (read-only image URLs) |
| Auth | API key and secret, server only (`CLOUDINARY_URL`). **Unsigned uploads are disabled** in the Cloudinary account |
| Upload | Backend validates size and content type, then uploads with: folder `homi/{householdId}/wardrobe` (or `/recipes`), a random public ID (UUID, not the file name), metadata stripped, maximum dimension 1600 px |
| Delivery | The backend builds delivery URLs with fixed transformations: thumbnail 300 px, display 800 px, automatic format and quality (NFR-PERF-05) |
| Delete | After commit when an item, recipe, user or household is deleted. Failures are logged and handled by the weekly orphan cleanup (DATABASE.md §12) |
| Timeout / retry | Upload 15 s, 1 retry on network error; delete 5 s, 2 retries |
| Failure | Item or recipe saved without a photo; response `warnings: [IMAGE_UPLOAD_FAILED]` (PRD INT-02) |
| Privacy | Delivery URLs are public but unguessable. **[API DECISION NEEDED: API2]** |

### 10.4 Weather (ADR 0032)

| Item | Detail |
|---|---|
| Purpose | Weather-aware outfit suggestions (US-64) |
| Provider | Open-Meteo forecast, archive and geocoding APIs (no API key) |
| Data sent | Latitude and longitude of a city the user chose, and the city name typed in the search. **Never** the user's GPS location |
| City | Each user picks their own (`weather_cities`); a trip has its own city |
| Caching | In memory per city, 30 minutes (ARCHITECTURE.md §11.2) |
| Mapping | Weather codes, felt temperature and rain → `DayWeather`, scored by `Stylist`. Beyond 14 days: the same dates of last year (`TYPICAL`) |
| Timeout / retry | 3 s; no retry |
| Failure | `weather: null` and warning `WEATHER_UNAVAILABLE`; outfits are chosen without it (INT-03) |

### 10.5 Email (password reset, ADR 0012)

| Item | Detail |
|---|---|
| Purpose | Password reset email only |
| Provider | Any SMTP-compatible transactional email service |
| Auth | SMTP credentials (secret) over TLS |
| Content | Plain greeting, the reset link (Section 8.1), 30-minute expiry notice, and a note to ignore the email if the user didn't request it. No other personal data |
| Timeout / retry | 10 s; 1 retry |
| Failure | `/password-reset/request` still returns `202` (no account enumeration); the failure is logged, and the unused reset token expires normally |
| Abuse control | Rate limits in Section 12; at most 3 reset emails per account per hour |

### 10.6 AI provider (post-MVP only, PRD D7)

Not called in the MVP. When approved, it adds **one** endpoint:

| Method | Path | Auth | Purpose | Request | Response |
|---|---|---|---|---|---|
| POST | `/pantry/parse-text` | MEMBER | Turn typed text into draft pantry additions | `text` (1–500 chars) | `200 { drafts: [ { ingredient (IngredientRef or null), suggestedName, quantity (Quantity or null), confidence } ] }` |

Rules (ARCHITECTURE.md §12.2): drafts are **never saved automatically**; the user confirms through the normal `POST /pantry-items`. Only the typed text is sent to the provider. The model's output is validated against a fixed schema and the ingredient catalogue. Per-user limit is 20 requests per day, with a 10 s timeout. If the provider is unavailable, the endpoint returns `503 SERVICE_UNAVAILABLE` and the UI falls back to manual entry. The API key stays on the server.

---

## 11. Webhooks and Verification

### 11.1 Inbound webhooks

The only webhook is the Alexa skill (Section 11.3), which is off unless configured. Other providers need none:

| Provider | Why no webhook is needed |
|---|---|
| FCM | Send results (including invalid tokens) are returned synchronously in the send response |
| Cloudinary | Uploads are synchronous; no asynchronous processing is used |
| Weather, email | Request/response only |

No outbound webhooks are offered to third parties either.

The unauthenticated write surface is sign up, login, refresh, password reset and the two Alexa endpoints, which are rate-limited (Section 12).

### 11.2 Rules for any future webhook

If a webhook is added later (for example Cloudinary asynchronous moderation, or an email provider's bounce notifications), it must follow all of these rules:

| Rule | Requirement |
|---|---|
| Path | `/api/v1/webhooks/{provider}`, one path per provider |
| Authentication | No JWT. The request is authenticated **only** by verifying the provider's signature (e.g. HMAC-SHA256 of the raw body with a shared secret, or the provider's signed certificate scheme). Unsigned or invalid requests return `401` and are not processed |
| Raw body | The signature is checked against the exact raw bytes, before JSON parsing |
| Constant-time compare | Signature comparison must be constant-time |
| Replay protection | Reject requests whose signed timestamp is more than 5 minutes old; store processed event IDs for 24 hours and ignore duplicates |
| Fast response | Return `2xx` within 2 seconds; do any heavy work after responding (stored as a pending job row) |
| Idempotent | Processing the same event twice has no extra effect |
| Scope | The webhook may only act on resources identified by IDs that HOMI itself issued (e.g. a Cloudinary public ID found in our database), never on IDs or household IDs taken blindly from the payload |
| Secrets | Webhook secrets are environment variables, rotated if leaked |
| Rate limit | 60 requests per minute per provider path |
| Logging | Log event type, ID and outcome; never the full payload |

### 11.3 Alexa (ADR 0035)

`POST /webhooks/alexa` receives the skill's requests. The `voice` module:

- verifies Amazon's request signature and signing-certificate chain, the request timestamp (within 150 seconds) and the skill ID, exactly as required by the Alexa Skills Kit. Failures return `400`, as Amazon requires, instead of the `401` of Section 11.2;
- identifies the HOMI user only through the account-linking access token, never from other data in the request;
- answers three commands: add a reminder, add to the shopping list, and read today's tasks. It cannot edit or delete anything;
- uses `ALEXA:{requestId}` as the source key of what it creates, so a repeated request has no extra effect.

A request without a valid link gets Alexa's "link account" card. Setup and the interaction model are in [`alexa/`](alexa/README.md).

---

## 12. Rate Limiting

### 12.1 Limits

Implemented in-memory per instance (ARCHITECTURE.md §15.3). Limits are sliding windows.

| Scope | Key | Limit | Applies to |
|---|---|---|---|
| Authentication | Client IP | 10 per minute | `/auth/signup`, `/auth/login`, `/auth/password-reset/*` |
| Login per account | Email (hashed in memory) | Account lock after 5 failures in 15 min (FR-ACC-05) | `/auth/login` |
| Refresh | Client IP | 30 per minute | `/auth/refresh` |
| Password change | User | 5 per hour | `/auth/password` |
| Account deletion | User | 5 per hour | `DELETE /me` (the body has the password) |
| Reset emails | Account | 3 per hour (silently not sent beyond this; response still `202`) | `/auth/password-reset/request` |
| Join household | User | 10 per 15 minutes | `/households/join` (prevents invite-code guessing) |
| Photo upload | User | 30 per hour | `PUT /wardrobe/items/{id}/photo`, `PUT /recipes/{id}/photo` (shared limit) |
| AI recipe ideas | User | 20 per day | `POST /recipes/ideas` |
| Clothes from photos | User | 60 per hour | `POST /wardrobe/items/from-photo` |
| General API | User | 300 per minute | All other authenticated endpoints |
| Alexa | Client IP | 300 per minute | `/webhooks/alexa`, `/voice/alexa/token` (many users share Amazon's addresses) |
| Unauthenticated other | Client IP | 60 per minute | Any other public route under `/api/v1` |
| AI parsing (future) | User | 20 per day | `/pantry/parse-text` |

The client IP is taken from the hosting platform's trusted proxy header only. A client-supplied `X-Forwarded-For` is not trusted unless the platform sets it.

### 12.2 Responses

- Exceeding a limit returns `429 RATE_LIMITED` with `Retry-After` (seconds) and `retryAfterSeconds` in the body.
- Rate-limited responses include `RateLimit-Limit`, `RateLimit-Remaining` and `RateLimit-Reset` headers.
- Account lock returns `423 ACCOUNT_LOCKED` with `retryAfterSeconds`, using the same message for existing and non-existing emails so accounts cannot be discovered.

### 12.3 Client behaviour

The client must not retry a `429` before `Retry-After` has passed, and must show the DESIGN.md error state instead of retrying in a loop.

---

## 13. Environment Variables

### 13.1 Backend (server only)

Never exposed to the browser. Secrets are set in the host's secret store, never in files committed to the repository (ARCHITECTURE.md §13).

| Variable | Secret | Required | Description |
|---|:-:|---|---|
| `SPRING_PROFILES_ACTIVE` | | All | `dev`, `test`, `demo` or `prod` |
| `APP_BASE_URL` | | demo, prod | Public URL; used for reset links and cookie settings |
| `DB_URL` | | All | JDBC URL with TLS required |
| `DB_USERNAME`, `DB_PASSWORD` | ✓ (password) | All | Application role `homi_app` |
| `DB_MIGRATION_USERNAME`, `DB_MIGRATION_PASSWORD` | ✓ (password) | demo, prod | Flyway role `homi_owner` (DATABASE.md §9.3) |
| `JWT_SECRET` | ✓ | All | ≥ 32 random bytes, base64. App refuses to start if shorter |
| `JWT_ACCESS_TTL` | | Optional | Default `PT15M` |
| `REFRESH_TOKEN_TTL` | | Optional | Default `P7D` |
| `TRUSTED_PROXY_HEADER` | | demo, prod | Header the host uses for the real client IP (rate limiting). It must be one the client cannot set: `CF-Connecting-IP` on Render, never `X-Forwarded-For` there |
| `FIREBASE_CREDENTIALS_JSON` | ✓ | demo, prod | Firebase service account JSON |
| `CLOUDINARY_URL` | ✓ | demo, prod | Cloudinary API key and secret |
| `WEATHER_ENABLED` | | Optional | Default `true` (ADR 0032). `false`: outfits without weather |
| `WEATHER_BASE_URL` | | Optional | Forecast base URL. Default Open-Meteo |
| `MAIL_ENABLED` | | Optional | `true` to send password reset emails (ADR 0012). Default `false`: requests are accepted, nothing is sent |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_FROM` | | If mail enabled | SMTP settings |
| `MAIL_PASSWORD` | ✓ | If mail enabled | SMTP password |
| `AI_ENABLED`, `AI_API_KEY`, `AI_MODEL` | ✓ (key) | Optional | Recipe ideas and clothing photo tagging (ADR 0032). Default off: no recipe ideas, and clothing tags come from the photo's colours. `AI_MODEL` defaults to `claude-opus-5-6` |
| `ALEXA_SKILL_ID`, `ALEXA_CLIENT_ID`, `ALEXA_CLIENT_SECRET`, `ALEXA_REDIRECT_URIS` | ✓ (secret) | Optional | Alexa skill (ADR 0035, [setup](alexa/README.md)). Voice is off until all four are set. Redirect URIs are comma-separated |
| `LOG_LEVEL` | | Optional | Default `INFO` |

### 13.2 Frontend (public, build time)

These values are compiled into the JavaScript bundle and are **visible to anyone**. Only values designed to be public may be listed here.

| Variable | Description |
|---|---|
| `VITE_FIREBASE_API_KEY` | Firebase web API key (a public identifier, not a secret; restricted to the HOMI domain in the Firebase console) |
| `VITE_FIREBASE_PROJECT_ID` | Firebase project ID |
| `VITE_FIREBASE_MESSAGING_SENDER_ID` | FCM sender ID |
| `VITE_FIREBASE_APP_ID` | Firebase app ID |
| `VITE_FIREBASE_VAPID_KEY` | Web push VAPID **public** key |

Rules:

- The API base path is relative (`/api/v1`), so no API URL variable is needed with the single-origin deployment (AD1).
- CI fails the build if any `VITE_` variable name contains `SECRET`, `PASSWORD` or `PRIVATE`, or if a known secret variable value appears in the built files.
- Cloudinary, database, JWT, SMTP and AI credentials must **never** have a `VITE_` equivalent.

---

## 14. Data Privacy and Failure Handling

### 14.1 Data privacy in the API

| Rule | Implementation |
|---|---|
| Data minimisation in responses | Responses include only fields the screen needs. Other members appear as `UserRef` (name and colour); emails are never shown to other members (API1) |
| No internal fields | Password hashes, token hashes, `source_key`, `dedupe_key`, Cloudinary public IDs and internal audit columns are never returned |
| No personal data in URLs | IDs only. Emails, tokens and FCM tokens go in bodies; the reset token goes in a URL fragment |
| Scoped access | Section 4; other households' resources return `404` |
| Private modules | Tasks, wardrobe, favourites and notifications are visible only to their owner, including to the Owner role |
| External data sharing | FCM: notification text and route only. Cloudinary: the image and a random ID. Weather: city coordinates. Email: the user's email address and reset link. AI, only while enabled (ADR 0032): a clothing photo without location or camera data, and its category |
| Logs | Request logs contain method, path template, status, duration, request ID and user ID, but not bodies, query strings with personal data, or headers containing credentials. Emails are masked (ARCHITECTURE.md §14.3) |
| Deletion | `DELETE /me` and `DELETE /household` remove data as defined in DATABASE.md §5.1, including Cloudinary images |
| Browser storage | The frontend stores no personal data in `localStorage` or `sessionStorage` other than non-sensitive UI preferences. The access token stays in memory |
| Security headers | All responses send the headers in ARCHITECTURE.md §15.2; API responses add `Cache-Control: no-store` so shared devices do not cache personal data |

### 14.2 Failure handling: server

| Failure | Behaviour | Client sees |
|---|---|---|
| Validation error | Nothing written | `400` with `fieldErrors` |
| Business rule conflict | Nothing written | `409` with specific code |
| Any failure inside a cross-module transaction (Cook this, cooked confirmation, Done shopping, undo) | Whole transaction rolled back (NFR-REL-02) | One error; no partial changes |
| Duplicate submission | Idempotency key or unique constraints return the original result | Same success response |
| Database unavailable | Request fails fast (connection timeout 3 s) | `503 SERVICE_UNAVAILABLE` |
| FCM failure | Logged; in-app notification kept | Nothing (push silently missing) |
| Cloudinary failure | Item saved without image | Success + `IMAGE_UPLOAD_FAILED` warning |
| Weather failure | Suggestions without weather | Success + `WEATHER_UNAVAILABLE` warning |
| Email failure | Logged | Same `202` as success |
| Scheduled job failure for one household | Logged; the job continues with the next household; retried on the next run (idempotent) | Possibly a delayed reminder |
| Unexpected exception | Logged with stack trace and request ID | `500 INTERNAL_ERROR` with request ID |

### 14.3 Failure handling: client

| Response | Client behaviour (DESIGN §10.3) |
|---|---|
| Network error on `GET` | Retry up to 2 times with backoff (1 s, 3 s), then show the error state with Retry |
| Network error on `POST`/`PATCH`/`DELETE` | Retry automatically **only** for IK endpoints (same key); otherwise roll back the optimistic change and show an error toast |
| `400` | Map `fieldErrors` to fields; never retry |
| `401 TOKEN_EXPIRED` / `UNAUTHENTICATED` | One refresh, one retry; then login |
| `403 HOUSEHOLD_REQUIRED` | Clear cached data, route to onboarding (S4) |
| `403` other | Show "You don't have permission" state |
| `404` | Show "This item no longer exists" (PRD §13.1) |
| `409 STALE_VERSION` | Show the latest data from `current` and ask the user to re-apply their change |
| `409` other | Show the mapped message; refresh affected queries |
| `413`, `415` | Inline upload error (PRD §13.3) |
| `423` | Show lockout message with remaining time |
| `429` | Wait for `Retry-After`; show a gentle message |
| `5xx` | Error toast with Retry; optimistic change rolled back |
| `warnings` present | Show each warning's message as an info toast or inline note; the action still counts as successful |

---

## 15. API Decisions Requiring Approval

| ID | Decision | Options | Recommendation |
|---|---|---|---|
| **API1** | Can members see each other's email addresses? | A) No, names and avatar colours only · B) Owner can see members' emails · C) Everyone sees emails | **A**: not needed by any PRD feature; minimises personal data |
| **API2** | Clothing photo privacy | A) Public but unguessable Cloudinary URLs (MVP) · B) Authenticated/signed delivery URLs that expire | **A** for the MVP; B before opening to real users |
| **API3** | Custom-name shopping items on "Done shopping" | A) Removed from the list only, not added to pantry · B) Prompt to create a custom ingredient and add to pantry | **A**: keeps the flow fast; users can add to pantry manually |
| **API4** | Weather needs a household city (only if PRD D4 = A) | A) Add city and coordinates to households (schema + API change) · B) Keep D4 = B (manual season), no change | Replaced by ADR 0032 (proposed): a city per user |
| **API5** | Self-service account deletion (`DELETE /me`) | A) Include in MVP · B) Defer | **A**: small effort; good privacy practice |
| **API6** | Refresh-token reuse grace window (Section 3.3) | A) 10-second grace for multi-tab races · B) No grace (strict) | **A**: avoids random logouts with several tabs open |

---

*End of API.md v1.0*
