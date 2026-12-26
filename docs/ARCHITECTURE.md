# HOMI — Architecture

**Product:** HOMI — Smart Personal Household Assistant
**Document status:** Draft v1.0, awaiting approval
**Last updated:** 10 December 2026
**Depends on:** `PRD.md` v1.0 (product), `DESIGN.md` v1.0 (UX and visual design)

> This document defines **how HOMI is built**. The PRD defines *what* to build and DESIGN.md defines *how it looks and behaves*. If this document conflicts with either of them on product behaviour, they win. On technical matters, this document wins.
>
> References: requirement IDs (FR-…, NFR-…), screen IDs (S1–S33), PRD decisions (D1–D11) and design decisions (DD1–DD7). Architecture decisions needing approval are marked **[ARCH DECISION NEEDED: ADx]** and collected in [Section 17](#17-architecture-decisions-requiring-approval).

---

## Table of Contents

1. [Architecture Summary](#1-architecture-summary)
2. [Tech Stack and Reasoning](#2-tech-stack-and-reasoning)
3. [System Context and Deployment Topology](#3-system-context-and-deployment-topology)
4. [Backend Architecture](#4-backend-architecture)
5. [Frontend Architecture](#5-frontend-architecture)
6. [Data Flow](#6-data-flow)
7. [Folder Structure](#7-folder-structure)
8. [Database and Data Access](#8-database-and-data-access)
9. [Authentication and Authorization](#9-authentication-and-authorization)
10. [API Architecture](#10-api-architecture)
11. [External Services](#11-external-services)
12. [AI Architecture](#12-ai-architecture)
13. [Environment Configuration](#13-environment-configuration)
14. [Error Handling and Observability](#14-error-handling-and-observability)
15. [Security Boundaries](#15-security-boundaries)
16. [Testing and Deployment](#16-testing-and-deployment)
17. [Architecture Decisions Requiring Approval](#17-architecture-decisions-requiring-approval)
18. [MVP vs Future Scalability](#18-mvp-vs-future-scalability)

---

## 1. Architecture Summary

HOMI is a **modular monolith**: one Spring Boot application, one PostgreSQL database, and one React single-page app. In production the React build is served by the same Spring Boot application, so there is **one deployable unit**.

| Concern | Choice |
|---|---|
| Shape | Modular monolith with strict module boundaries |
| Deployables | 1 application container + 1 managed PostgreSQL database |
| Module communication | In-process service interfaces and Spring application events |
| Cross-module "intelligence" | Rule engine module listening to domain events (PRD §9.8) |
| Background work | Spring `@Scheduled` jobs inside the same application |
| Frontend | React SPA, TypeScript, served as static files by Spring Boot |
| Auth | Short-lived JWT access token in memory + rotating refresh token in an httpOnly cookie |
| External services | Firebase Cloud Messaging (push), Cloudinary (images); optional weather and email |
| Explicitly not used in MVP | Microservices, Kubernetes, message brokers, Redis, separate API gateway, GraphQL, WebSockets, AI SDKs |

**Guiding rule:** add infrastructure only when a measured problem requires it. Every "not used" item above has a documented trigger for adding it later ([Section 18](#18-mvp-vs-future-scalability)).

---

## 2. Tech Stack and Reasoning

### 2.1 Backend

| Technology | Version | Purpose | Reasoning |
|---|---|---|---|
| Java | 21 (LTS) | Language | Team requirement; long-term support; records and pattern matching simplify DTOs and rules |
| Spring Boot | 3.x (latest stable) | Application framework | Batteries included: web, security, data, scheduling, events, validation, actuator. One framework covers all MVP needs |
| Spring Web (MVC) | — | REST API | Simple, blocking model is enough for 50 concurrent users. WebFlux would add complexity for no benefit |
| Spring Security | — | Authentication, authorization | Standard, well-documented, integrates with method-level checks |
| Spring Data JPA + Hibernate | — | Data access | Fast CRUD development; repositories are easy for a student team to learn |
| Spring Validation (Jakarta Bean Validation) | — | Input validation | Declarative validation on request DTOs |
| Spring Scheduling | — | Reminders, daily jobs | Built in; no external job system needed for one instance |
| Spring Application Events | — | Module communication, rule engine | In-process, transactional, no broker to run |
| Spring Boot Actuator | — | Health checks, metrics | Needed for deployment health checks |
| springdoc-openapi | — | OpenAPI/Swagger docs | PRD NFR-MAIN-02 |
| Flyway | — | Database migrations | PRD NFR-MAIN-03; plain SQL migrations are easy to review |
| JJWT or Spring Security OAuth2 Resource Server (JWT) | — | Token signing and validation | Use Spring's built-in JWT support (Nimbus); avoid an extra library where possible |
| Firebase Admin SDK | — | Sending push notifications | Official SDK for FCM |
| Cloudinary Java SDK | — | Image upload | Official SDK (per PRD D5) |
| Maven | — | Build | Chosen for familiarity and simpler build files (AD2, ADR 0017) |

### 2.2 Frontend

| Technology | Purpose | Reasoning |
|---|---|---|
| React 18+ | UI library | Team requirement |
| TypeScript | Language | Catches API-contract mistakes at compile time; contract types are generated from OpenAPI (AD4, ADR 0029) |
| Vite | Build and dev server | Fast, minimal configuration; dev proxy to the backend avoids CORS in development |
| React Router | Routing | Standard; supports nested layouts for the app shell |
| TanStack Query | Server state, caching, optimistic updates | Handles loading, error, retry, cache invalidation and rollback (DESIGN §10–11) with little custom code |
| React Hook Form | Forms | Lightweight, performant, works with schema validation |
| Zod | Client-side validation schemas | Mirrors server validation for inline errors (DESIGN §9.3). Server remains the authority |
| CSS Modules + CSS custom properties | Styling | Tokens from DESIGN.md become CSS variables; no styling framework to learn (AD5, ADR 0030) |
| Radix UI primitives (Dialog, Popover, Dropdown Menu, Tooltip, Tabs only) | Accessible behaviour for overlays | Correct focus trapping and ARIA without building it by hand (DESIGN §13). Unstyled; styled with our tokens |
| Lucide React | Icons | Per DESIGN DD3 |
| Firebase JS SDK (messaging only) | Push token and service worker | Required for web push |
| openapi-typescript | Generates API types from the backend's OpenAPI spec | Keeps frontend and backend contracts in sync |

**Deliberately not used:** Redux or other global state libraries (TanStack Query + React context is enough), component libraries such as MUI or Chakra (they would fight the design system), Next.js or server-side rendering (no SEO need inside the app; it adds a Node server), Tailwind (see AD5).

### 2.3 Data and Infrastructure

| Technology | Purpose | Reasoning |
|---|---|---|
| PostgreSQL 16 | Primary database | Team requirement; relational data with strong constraints is a good fit; supports JSON columns where needed |
| Docker + Docker Compose | Local development and packaging | One command starts the database; the app ships as one image |
| GitHub + GitHub Actions | Source control, CI/CD | Free for student projects; runs tests on every pull request |
| Managed PostgreSQL (free tier) | Production database | No database administration; backups are described in Section 8.6. Provider per AD3 |
| Container hosting (free/low tier) | Production app | One container, HTTPS included. Provider per AD3 / PRD D10 |

### 2.4 Testing

| Tool | Layer |
|---|---|
| JUnit 5 + Mockito + AssertJ | Backend unit tests |
| Spring Boot Test + MockMvc | Backend API tests |
| Testcontainers (PostgreSQL) | Backend integration tests against a real database |
| ArchUnit (test scope only) | Enforces module boundaries (Section 4.3) |
| Vitest + React Testing Library | Frontend unit and component tests |
| Mock Service Worker (MSW) | Mocked API for frontend tests and early frontend development |
| Playwright + axe-core | End-to-end journeys J1–J8 and automated accessibility checks |

---

## 3. System Context and Deployment Topology

### 3.1 System context

```mermaid
flowchart LR
    U[User browser / PWA] -- HTTPS --> APP[HOMI application<br/>Spring Boot + React static files]
    APP -- JDBC over TLS --> DB[(PostgreSQL)]
    APP -- HTTPS --> FCM[Firebase Cloud Messaging]
    APP -- HTTPS --> CLD[Cloudinary]
    APP -. optional .-> WX[Weather API]
    APP -. optional .-> MAIL[Email provider]
    FCM -- Web push --> U
    U -- HTTPS image delivery --> CLD
```

### 3.2 Production topology (MVP)

| Component | Count | Notes |
|---|---|---|
| Application container | **1** | Serves the API under `/api/**` and the React build for all other routes. Runs the scheduler. |
| PostgreSQL | 1 managed instance | Daily `pg_dump` backup, run manually (Section 8.6) |
| Cloudinary | SaaS | Clothing and recipe images |
| FCM | SaaS | Push delivery |

**Why one instance is enough:** the target is 500 users and 50 concurrent users (NFR-SCALE-01). A single modest container comfortably handles this. One instance also means scheduled jobs run exactly once without distributed locking.

**Why serve the frontend from Spring Boot:** same origin for UI and API means no CORS configuration, simpler cookie security, one deployment and one URL. (AD1, decided in ADR 0031)

### 3.3 Local development topology

| Process | How it runs | Port |
|---|---|---|
| PostgreSQL | Docker Compose | 5432 |
| Backend | IDE or Maven, `dev` profile | 8080 |
| Frontend | Vite dev server, proxies `/api` to 8080 | 5173 |

Developers who only work on the frontend can run against MSW mocks without the backend.

---

## 4. Backend Architecture

### 4.1 Module map

Each module owns its tables, entities, business rules and API. Modules map directly to the PRD.

| Module | PRD | Owns |
|---|---|---|
| `accounts` | M0 | Users, credentials, refresh tokens, login lockout, password reset |
| `household` | M0 | Households, memberships, roles, invite codes, household settings, pantry staples |
| `tasks` | M1 | Tasks, steps, recurrence, templates, task reminders |
| `homecare` | M2 | Chores, chore occurrences, chore history |
| `pantry` | M3 | Ingredient catalogue, pantry items (batches), pantry log |
| `recipes` | M4 | Recipes, recipe ingredients, favourites, meal plans, recipe ranking |
| `shopping` | M5 | Shopping items and their sources |
| `wardrobe` | M6 | Clothing items, outfits, outfit engine, wear log |
| `devices` | M9 | Simulated devices, schedules, state log |
| `intelligence` | M7 | Rule engine, rule settings, rule execution log, action batches (undo), What's Next, Morning Briefing, rescheduling suggestions |
| `notifications` | M8 | Notifications, push subscriptions, notification preferences, FCM sending |
| `voice` | ADR 0035 | Alexa skill endpoint, account linking |
| `common` | — | Security, error handling, time and clock, IDs, request context, base configuration. **No business logic.** |

### 4.2 Layers inside each module

Every business module follows the same four layers. This is deliberately simple and is the same pattern everywhere, so any team member can work in any module.

| Layer | Package | Contains | May depend on |
|---|---|---|---|
| **API** | `<module>.api` | REST controllers, request/response DTOs, DTO mappers | Application layer of the same module |
| **Application** | `<module>.application` | Services (use cases), transaction boundaries, authorization checks, event publishing, the module's **public interface** for other modules | Domain and persistence of the same module; **public interfaces** and **events** of other modules |
| **Domain** | `<module>.domain` | JPA entities, enums, value objects, domain rules (e.g. step locking, match score), domain events | Nothing outside the module except `common` |
| **Persistence** | `<module>.persistence` | Spring Data repositories, custom queries | Domain of the same module |

Rules:

- Controllers contain no business logic. They validate input, call one service method and map the result.
- Entities are **never** returned from controllers. Always map to response DTOs.
- Transactions start in the application layer (`@Transactional` on service methods), never in controllers.
- Pure business calculations (match score, recipe ranking, outfit combination, recurrence next date, What's Next priority) live in plain Java classes with no Spring or database dependencies, so they are trivially unit-testable.

### 4.3 Module boundary rules

These rules keep the monolith modular so it can be split later if ever needed.

1. A module may only use another module through:
   - that module's **public service interface** in its `application` package (e.g. `PantryQueryService`), or
   - that module's **published events** in its `domain.events` package.
2. A module must **never** use another module's repositories or entities, or write to its tables.
3. Cross-module references in the database are by ID only. Foreign keys across modules are allowed for integrity, but JPA relationships (`@ManyToOne` etc.) across modules are not.
4. `common` must not depend on any business module.
5. These rules are enforced by an ArchUnit test that fails the build on violation.

### 4.4 Intelligence engine design

The engine implements PRD §9.8 (events, rules R1–R11, What's Next, Morning Briefing).

**Event publishing:** business modules publish domain events (e.g. `PantryItemLowStock`, `RecipeScheduled`) through Spring's event publisher from inside their service transaction.

**Two kinds of listeners:**

| Kind | Runs | Used for | Why |
|---|---|---|---|
| **In-transaction listener** (synchronous) | Inside the publishing transaction | Rules whose changes must succeed or fail together with the triggering action: R1, R2, R3, R5, R9 | NFR-REL-02: "Cook this" must never be half-done |
| **After-commit listener** | After the transaction commits successfully | Notifications, suggestions and logging: R6, R7, R8, R11, and all push notifications | A notification must never be sent for an action that was rolled back; a failing push must not roll back the user's action |

**Rule structure:** each rule is one class with:
- the event type it handles,
- a check that it is enabled for the household (rule settings, US-75),
- an idempotency key (FR-INT-01),
- the action, executed through other modules' public service interfaces.

**Idempotency (FR-INT-01):** every rule-created record carries a `source_key` (e.g. `R2:mealplan:{id}:ingredient:{id}`) protected by a unique database constraint. A duplicate event therefore cannot create a duplicate record.

**Undo (PRD §9.8, DESIGN §7.13):** every user action that triggers automatic changes creates an **action batch** with an ID. Each rule-created change is recorded against that batch (what was created or changed, and the previous value). The undo endpoint reverses all changes in the batch in one transaction. Undo is available for 30 minutes (DESIGN §13.2 needs at least 30 seconds). Batches are deleted after 30 days.

**Linked-change summary:** the response of any action that triggers rules includes the action batch ID and a list of human-readable changes. The frontend shows them in the linked-change toast without a second request.

**What's Next and Morning Briefing** are read-only query services in `intelligence`. They call other modules' query interfaces, apply the priority rules from FR-INT-03 / FR-INT-04 in plain Java, and return a view model. Morning Briefing content is computed on request (it is cheap); a scheduled job only decides **when to send the push notification**.

### 4.5 Scheduled jobs

All jobs run inside the application with Spring scheduling, use the injected clock (testable), and are idempotent.

| Job | Frequency | Owner module | Work |
|---|---|---|---|
| Reminder dispatcher | Every 60 s | `notifications` | Find reminders due now (tasks, chores, cooking), create notifications, send push. FR-NOT-05 |
| Daily household rollover | Every 15 min, acting on households whose local time has just passed 00:05 | `tasks`, `homecare`, `pantry` (each registers its own work) | Generate recurring task and chore occurrences, mark missed chores, find expiring items. FR-NOT-07 |
| Morning briefing sender | Every 5 min | `intelligence` | Send the briefing push to users whose briefing time has arrived and who haven't received it today |
| Device schedule runner | Every 60 s | `devices` | Apply simulated device schedules |
| Cleanup | Daily at 03:00 UTC | `common` coordinating each module | Apply retention rules (DR-06), delete expired refresh tokens and old action batches |

**Duplicate prevention (NFR-REL-01):** each notification has a `dedupe_key` (e.g. `task-reminder:{taskId}:{dueAt}`) with a unique constraint. If a job runs twice or restarts mid-run, the second attempt fails the unique check and is skipped.

### 4.6 Time handling

- The application runs in UTC. All instants are stored as `timestamptz`.
- Each household has an IANA timezone (default `Asia/Kolkata`).
- "Calendar" values the user picks (a task's due date, a chore's day, an expiry date) are stored as local `date` and local `time` plus the household timezone, because they mean a day in the user's life, not an instant. The scheduler converts them to instants when it needs them.
- A single injectable `Clock` is used everywhere instead of reading the system time directly, so time-based logic can be tested.

---

## 5. Frontend Architecture

### 5.1 Structure

The frontend is organised **by feature**, mirroring the backend modules, plus a shared design system.

| Area | Responsibility |
|---|---|
| `app` | Application entry, providers (query client, auth), router, app shell (bottom tab bar / sidebar per DESIGN §8), route guards |
| `design-system` | Tokens as CSS variables, and every component from DESIGN §7 (Button, Checkbox, QuantityStepper, ListRow, Sheet, Toast, EmptyState, Skeleton, etc.). No business logic or API calls |
| `features/<feature>` | Pages, feature components, API hooks and form schemas for one PRD module |
| `lib` | API client, auth token handling, date/quantity formatting (DESIGN §14.4), error mapping, push registration |
| `api/generated` | Types generated from the backend OpenAPI spec. Never edited by hand |

Rules:

- A feature may import from `design-system`, `lib` and `api/generated`, but **not** from another feature's internals. Shared UI goes into `design-system`; shared logic into `lib`.
- Pages compose components; components do not fetch data themselves except through their feature's hooks.
- No hard-coded colours, sizes or spacing. Only tokens (DESIGN §17 checklist).

### 5.2 State management

| State type | Where it lives |
|---|---|
| Server data (tasks, pantry, recipes…) | TanStack Query cache. Each feature defines query keys and hooks |
| Authenticated user and access token | Auth context, in memory only |
| Form state | React Hook Form, local to the form |
| UI state (open sheet, selected tab) | Component state, or the URL when it should survive navigation (selected date, filters per DESIGN §8.6) |
| Toasts | A small toast context provided by the design system |

There is no global store library.

### 5.3 Server communication

- One API client wraps `fetch`. It:
  - prefixes `/api/v1`,
  - attaches the access token,
  - sends a request ID header,
  - on `401`, calls the refresh endpoint **once**, retries the original request, and on a second failure redirects to login (DESIGN §10.3),
  - converts error responses (Section 10.4) into a typed error object.
- **Optimistic updates** (DESIGN §11.3) are implemented with TanStack Query: ticks, stepper changes and shopping ticks update the cache immediately and roll back on error with an error toast.
- **Stepper batching:** quantity changes are debounced for 600 ms and sent as one **delta** request (e.g. "change by −2"), never as an absolute value. This avoids lost updates when two members edit together.
- After any action that returns linked changes, the client invalidates the queries of every affected module (e.g. after "Cook this": shopping list, My Day, meal plan).
- Data is refreshed on window focus and on navigation (PRD A10: no real-time sync).

### 5.4 Routing and guards

| Guard | Applies to | Behaviour |
|---|---|---|
| Public | S1–S3 | Logged-in users are sent to Home |
| Authenticated | Everything else | Not logged in → login, then return to the requested URL |
| Needs household | All app screens except onboarding | No household → S4 |
| Owner only (UI) | Owner sections of S31, S32 | Hidden for Members. **Real enforcement is on the server** |

Routes follow the paths in PRD §10.2. Each feature's pages are code-split so the initial download stays small (NFR-PERF-03).

### 5.5 PWA and push

- A web app manifest and a minimal service worker make HOMI installable (PRD D6).
- The service worker handles **push messages only** in the MVP. It does not cache API responses (offline mode is out of scope; DESIGN §10.3 shows an offline banner instead).
- Push permission is requested only after a user action in Settings or after onboarding, never on first page load.

---

## 6. Data Flow

### 6.1 Standard request

```mermaid
sequenceDiagram
    participant B as Browser
    participant F as Security filters
    participant C as Controller
    participant S as Service
    participant R as Repository
    participant DB as PostgreSQL
    B->>F: HTTPS request + access token
    F->>F: Validate token, load user + household membership
    F->>C: Authenticated request with HouseholdContext
    C->>C: Validate DTO
    C->>S: Call use case
    S->>S: Authorize (role, ownership)
    S->>R: Query scoped by household ID
    R->>DB: SQL
    DB-->>R: Rows
    R-->>S: Entities
    S-->>C: Result
    C-->>B: Response DTO (JSON)
```

### 6.2 Cross-module flow: "Cook this" (PRD J2)

```mermaid
sequenceDiagram
    participant B as Browser
    participant RC as recipes API
    participant RS as MealPlanService
    participant EV as Event publisher
    participant IN as intelligence rules
    participant SH as shopping
    participant TK as tasks
    participant NT as notifications
    B->>RC: POST cook (recipe, date, time, servings, idempotency key)
    RC->>RS: scheduleMeal(...)
    Note over RS,TK: One database transaction
    RS->>RS: Create MealPlan + ActionBatch
    RS->>EV: publish RecipeScheduled
    EV->>IN: R2 (in-transaction)
    IN->>SH: add missing ingredients (source = recipe)
    EV->>IN: R3 (in-transaction)
    IN->>TK: create cooking task + reminder
    RS-->>RC: MealPlan + batch ID + list of changes
    Note over RS,NT: Transaction commits
    EV->>NT: after-commit listeners (logging, any notifications)
    RC-->>B: 201 Created with linked-change summary
    B->>B: Show linked-change toast with Undo, invalidate affected queries
```

If any step fails, the whole transaction rolls back and the user sees one error. Nothing is half-done.

### 6.3 Cooked confirmation (R4 → R5 → R1)

1. User completes the cooking task → `tasks` publishes `TaskCompleted` with the linked meal plan ID.
2. After commit, the client shows the confirmation sheet (S19). The deduction preview comes from a read endpoint in `recipes`, which asks `pantry` for current stock.
3. User confirms → `recipes` marks the meal plan Cooked and publishes `MealCookedConfirmed`.
4. R5 (in-transaction) asks `pantry` to deduct the quantities, earliest expiry first (FR-PAN-07).
5. `pantry` publishes `PantryItemLowStock` for any item crossing its threshold, or used up while already low → R1 (in-transaction) adds it to the shopping list.
6. The response lists all changes; the client shows them with one Undo.

### 6.4 Reminder flow

1. The reminder dispatcher finds items due in the current window.
2. For each, it creates a notification with a dedupe key (duplicates are skipped).
3. After commit, it sends a push through FCM to all of the user's registered devices.
4. FCM failures are logged. A token that FCM reports as invalid is deleted. The in-app notification remains either way (INT-01).

### 6.5 Image upload flow

1. Browser sends the image as multipart to `POST /api/v1/wardrobe/items/{id}/photo`.
2. Backend checks size (≤ 5 MB) and real file type (by content, not just the extension).
3. Backend uploads to Cloudinary in a household-scoped folder, with resizing applied by Cloudinary.
4. Backend stores only the public ID and delivery URL (DR-08).
5. The browser loads images directly from Cloudinary's CDN using size-specific transformation URLs (thumbnails ≤ 100 KB, NFR-PERF-05).

---

## 7. Folder Structure

### 7.1 Repository (monorepo)

```
homi/
├── README.md                    # How to run locally, team roles, links to docs
├── docs/
│   ├── PRD.md
│   ├── DESIGN.md
│   ├── ARCHITECTURE.md
│   └── adr/                     # Short records of approved decisions (AD1, D1, DD1…)
├── backend/
├── frontend/
├── docker-compose.yml           # Local PostgreSQL (and optional full stack)
├── Dockerfile                   # Multi-stage: build frontend, build backend, run JRE
├── .env.example                 # Every variable from Section 13, no real values
├── .gitignore                   # Includes .env and Firebase credential files
└── .github/
    ├── workflows/
    │   ├── ci.yml               # Build + test on every pull request
    │   └── deploy.yml           # Deploy main branch
    └── pull_request_template.md # Includes the DESIGN.md §17 checklist
```

### 7.2 Backend

```
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/homi/
    │   │   ├── HomiApplication.java
    │   │   ├── common/
    │   │   │   ├── config/          # Clock, Jackson, OpenAPI, scheduling, static file routing
    │   │   │   ├── security/        # Filter chain, JWT service, HouseholdContext, current-user resolver
    │   │   │   ├── error/           # Exception types, global exception handler, error codes
    │   │   │   ├── web/             # Request ID filter, pagination types
    │   │   │   ├── events/          # Base domain event type
    │   │   │   └── time/            # Household time helpers
    │   │   ├── accounts/
    │   │   │   ├── api/
    │   │   │   ├── application/
    │   │   │   ├── domain/
    │   │   │   └── persistence/
    │   │   ├── household/           # same four layers
    │   │   ├── tasks/
    │   │   ├── homecare/
    │   │   ├── pantry/
    │   │   ├── recipes/
    │   │   ├── shopping/
    │   │   ├── wardrobe/
    │   │   ├── devices/
    │   │   ├── intelligence/
    │   │   │   ├── api/
    │   │   │   ├── application/     # WhatsNextService, BriefingService, UndoService
    │   │   │   ├── rules/           # One class per rule: R1…R11
    │   │   │   ├── domain/          # ActionBatch, RuleSetting, RuleExecution
    │   │   │   └── persistence/
    │   │   └── notifications/
    │   │       ├── api/
    │   │       ├── application/
    │   │       ├── domain/
    │   │       ├── persistence/
    │   │       └── push/            # FCM adapter
    │   └── resources/
    │       ├── application.yml
    │       ├── application-dev.yml
    │       ├── application-test.yml
    │       ├── application-prod.yml
    │       ├── db/migration/        # V1__accounts.sql, V2__household.sql, …
    │       ├── db/seed/             # R__seed_ingredients.sql, R__seed_recipes.sql, R__seed_templates.sql
    │       └── static/              # React build copied here at package time (not committed)
    └── test/
        └── java/com/homi/
            ├── architecture/        # ArchUnit module-boundary test
            ├── support/             # Testcontainers base class, test data builders, fixed clock
            └── <module>/            # Mirrors main: unit and integration tests per module
```

Each business module's `domain` package has an `events/` subpackage for its published events.

### 7.3 Frontend

```
frontend/
├── package.json
├── vite.config.ts
├── index.html
├── public/
│   ├── manifest.webmanifest
│   ├── firebase-messaging-sw.js
│   └── icons/
└── src/
    ├── main.tsx
    ├── app/
    │   ├── App.tsx
    │   ├── providers/           # QueryClient, AuthProvider, ToastProvider
    │   ├── router.tsx
    │   ├── guards/
    │   └── shell/               # AppShell, BottomTabBar, Sidebar, PageHeader
    ├── design-system/
    │   ├── tokens.css           # All DESIGN.md tokens as CSS variables
    │   ├── global.css
    │   └── components/          # Button/, Checkbox/, QuantityStepper/, ListRow/, Sheet/, Toast/, EmptyState/, Skeleton/, …
    ├── features/
    │   ├── auth/
    │   ├── onboarding/
    │   ├── household/
    │   ├── dashboard/
    │   ├── tasks/
    │   ├── homecare/
    │   ├── pantry/
    │   ├── recipes/
    │   ├── shopping/
    │   ├── wardrobe/
    │   ├── devices/
    │   ├── notifications/
    │   └── settings/
    │       # each feature: pages/, components/, api/ (query hooks), schemas/ (Zod), index.ts
    ├── lib/
    │   ├── apiClient.ts
    │   ├── auth/
    │   ├── format/              # dates, times, quantities (DESIGN §14.4)
    │   ├── errors/
    │   └── push/
    ├── api/
    │   └── generated/           # OpenAPI types (generated)
    └── test/
        ├── msw/                 # Mock handlers
        └── setup.ts
e2e/                             # Playwright tests (at repo root or inside frontend/)
```

---

## 8. Database and Data Access

### 8.1 Conventions

| Item | Convention |
|---|---|
| Table names | Plural snake_case, prefixed by nothing (e.g. `pantry_items`, `chore_occurrences`) |
| Primary keys | UUID (version 7 or random), generated by the application. Not guessable, safe to expose in URLs |
| Household scoping | Every household-owned table has a non-null `household_id` column with an index |
| User-owned tables | Non-null `user_id` (tasks, clothing, notifications) |
| Timestamps | `created_at`, `updated_at` as `timestamptz` on every table |
| Money | None in the product |
| Quantities | `numeric(12,3)` (DR-02) |
| Enums | Stored as `text` with a check constraint (simpler to migrate than PostgreSQL enum types) |
| Multi-value attributes | Join tables (e.g. clothing occasions) for anything filtered on; `text[]` only for simple lists like recipe meal types |
| Soft delete | Not used, except the chore `active` flag (DR-05) |
| Optimistic locking | A `version` column on entities edited through forms (tasks, chores, recipes, household settings) to return a clear conflict error instead of silently overwriting |

### 8.2 Constraints that enforce product rules

| Rule | Database mechanism |
|---|---|
| Unique email (FR-ACC-01) | Unique index on lower-cased email |
| One household per user (A2) | Unique constraint on `household_members.user_id` |
| One Owner per household | Partial unique index on `household_members(household_id) where role = 'OWNER'` |
| Unique invite code (FR-HH-02) | Unique index |
| No duplicate rule-created records (FR-INT-01) | Unique `source_key` per table |
| No duplicate notifications (FR-NOT-06) | Unique `dedupe_key` |
| One unbought shopping entry per ingredient (FR-SHOP-03) | Partial unique index on `(household_id, ingredient_id) where bought = false` |
| One chore occurrence per chore per date | Unique `(chore_id, due_date)` |
| Quantity never negative | Check constraint `quantity >= 0` |

### 8.3 Data access rules

1. **All household data access goes through queries that include `household_id`.** Repository methods take the household ID as a parameter (e.g. "find by ID and household ID"). Finding by ID alone is not allowed for household-owned data. This is the main protection against cross-household leaks (FR-HH-05).
2. The household ID always comes from the server-side `HouseholdContext` (Section 9.4), **never** from the request body or URL.
3. Use derived queries and JPQL for normal access. Use native SQL only for the recipe ranking query and reports where it is clearly simpler or faster, and keep it in the repository.
4. Avoid N+1 queries: list endpoints use fetch joins or projections. Hibernate SQL logging is enabled in `dev` to spot them.
5. Lists are paginated (default 50, max 100) where they can grow: pantry, notifications, chore history, pantry log, recipes.
6. `open-in-view` is disabled so lazy loading cannot happen outside transactions.

### 8.4 Recipe ranking implementation

Ranking (FR-COOK-03 to FR-COOK-05) is computed **in Java, in memory**, per request:

1. Load the household's pantry stock (aggregated per ingredient, converted to canonical units) and pantry staples.
2. Load candidate recipes matching the filters (one query with ingredients).
3. A pure `RecipeMatcher` class computes match score, essential-missing flag and expiring-item usage for each recipe.
4. Sort and paginate.

With at most ~500 recipes and ~200 pantry items this takes milliseconds (NFR-PERF-02). No caching is needed for the MVP.

### 8.5 Migrations and seed data

- **Versioned migrations** (`V{n}__description.sql`) create and change schema. Once merged to `main`, a migration is never edited; changes need a new migration (DESIGN/PRD NFR-MAIN-03).
- Migration numbers are allocated per module in blocks to avoid merge clashes between team members (e.g. accounts V100–V199, household V200–V299, …). **[ARCH DECISION NEEDED: AD6]**
- **Seed data** (DR-07): ingredient catalogue, system recipes, task templates and the colour compatibility table are repeatable migrations (`R__…`), re-applied when their content changes. They must be written as "insert or update" so they are safe to re-run.
- **Demo household data** is loaded only in the `dev` and `demo` profiles, never in `prod`.

### 8.6 Backups and retention

- During the evaluation period, Person 2 runs `docker/postgres/backup.sh` once a day and keeps each dump for 4 weeks in private storage (NFR-REL-03, DATABASE.md §13.2). Neon's free plan has no scheduled backups and keeps only 6 hours of history (ADR 0019).
- Before each production deployment that includes a migration, take a manual snapshot.
- Retention rules (DR-06) are applied by the cleanup job (Section 4.5).

---

## 9. Authentication and Authorization

### 9.1 Token model

| Token | Format | Lifetime | Stored where | Purpose |
|---|---|---|---|---|
| **Access token** | Signed JWT (HMAC-SHA256), contains user ID, issue and expiry times only | 15 minutes | Browser **memory** only (never localStorage) | Sent as `Authorization: Bearer` on API calls |
| **Refresh token** | Random 256-bit opaque value | 7 days (PRD US-02) | **httpOnly, Secure, SameSite=Strict cookie** scoped to `/api/v1/auth`; the server stores only a hash | Obtains a new access token |

**Why this model:** the access token in memory is not reachable by other sites and disappears when the tab closes. The refresh token in an httpOnly cookie cannot be read by JavaScript, so an XSS bug cannot steal the long-lived credential. Storing refresh tokens server-side allows logout and revocation.

**Refresh token rotation:** every refresh issues a new refresh token and invalidates the old one. If an already-used refresh token is presented again, all of that user's refresh tokens are revoked (token theft detection).

**Role and household are not stored in the JWT.** They are loaded from the database on every request (Section 9.4), so removing a member or transferring ownership takes effect immediately (PRD US-05).

### 9.2 Flows

| Flow | Behaviour |
|---|---|
| Sign up | Validate, hash password, create user, issue tokens. User has no household yet |
| Log in | Check lockout (FR-ACC-05), verify password hash, issue tokens. Wrong email and wrong password give the same error and take similar time |
| Page reload | The SPA calls refresh on start-up; if the cookie is valid, a new access token is issued |
| Refresh | Validate the cookie's hash, rotate, return a new access token |
| Log out | Revoke the refresh token, clear the cookie; the client drops the access token |
| Password change | Revoke all refresh tokens except the current session's |
| Password reset (if PRD D3 = A) | Single-use, random, hashed reset token, valid 30 minutes, emailed as a link. Using it revokes all sessions. The request endpoint always responds "If an account exists, we've sent an email" |

### 9.3 Password and lockout

- Passwords are hashed with **bcrypt** (cost factor 12) via Spring Security's password encoder (NFR-SEC-02).
- Rules: minimum 8 characters with a letter and a number (US-01); maximum 72 bytes (a bcrypt limit).
- Failed attempts are counted per account in the database. After 5 failures in 15 minutes, the account is locked for 15 minutes (FR-ACC-05).
- Login and password-reset endpoints are also rate-limited per IP address (simple in-memory counter, Section 15.3).

### 9.4 Authorization model

Authorization happens in **three layers**:

| Layer | Where | What it checks |
|---|---|---|
| **1. Authentication filter** | Security filter chain | Valid access token → loads the user and their membership (household ID, role) into a request-scoped `HouseholdContext` |
| **2. Household gate** | Security configuration | All endpoints except auth and onboarding require a household. Requests without one return `403` with code `HOUSEHOLD_REQUIRED` |
| **3. Service-level checks** | Application services | Role checks (Owner-only actions) and ownership checks (own tasks, own wardrobe, own custom recipes, assigned chore) per the PRD §6.2 permission matrix |

Rules:

- **Every** permission in PRD §6.2 is enforced in the service layer, even when the UI hides the button.
- **Scoping:** household-owned data is always loaded with the context's household ID (Section 8.3). A record from another household is reported as `404 Not Found`, not `403`, so IDs from other households cannot be probed.
- **Private data** (personal tasks, wardrobe, notifications) is loaded by both household ID and user ID.
- Authorization logic is centralised in one policy class per module (e.g. `ChorePolicy`), so the rules are easy to find and test.

### 9.5 Permission enforcement map

| PRD rule | Enforced by |
|---|---|
| Owner-only household management | Role check in `household` services |
| Member can delete only own chores | `ChorePolicy`: Owner or `created_by = current user` |
| Complete a chore assigned to someone else | `ChorePolicy`: Owner, assignee, or anyone if unassigned (FR-CHORE-06) |
| Edit/delete only own custom recipes | `RecipePolicy` |
| Personal tasks private (D9) | Task queries always filter by `user_id` |
| Wardrobe private | Wardrobe queries always filter by `user_id` |
| Rule toggles Owner-only (US-75) | Role check in `intelligence` settings service |
| Owner cannot leave without transferring | `household` service validation |

---

## 10. API Architecture

### 10.1 Style and conventions

| Aspect | Convention |
|---|---|
| Style | REST over HTTPS, JSON bodies |
| Base path | `/api/v1` |
| Versioning | URL major version. Breaking changes require `/api/v2`; additive changes do not |
| Resource naming | Plural nouns, kebab-case (`/pantry-items`, `/chore-occurrences`) |
| Actions that aren't CRUD | Sub-resource verbs as POST (`/meal-plans/{id}/cook-confirmation`, `/shopping/complete`) |
| IDs | UUIDs in paths |
| Dates and times | ISO 8601. Instants in UTC (`2026-12-10T14:30:00Z`); local dates and times as plain `2026-12-10` and `20:00` |
| Field names | camelCase |
| Nulls | Absent optional fields are omitted or `null`; never empty strings to mean "none" |
| Pagination | `?page=0&size=50`; response contains `items`, `page`, `size`, `totalItems`, `totalPages` |
| Filtering and sorting | Query parameters named after fields (`?status=PENDING&category=DAIRY&sort=expiryDate`) |
| Documentation | Generated OpenAPI at `/api/v1/openapi.json`; Swagger UI enabled in `dev` and `demo` only |

### 10.2 Status codes

| Code | Use |
|---|---|
| 200 | Successful read or update |
| 201 | Created (with the created resource in the body) |
| 204 | Successful delete or action with no body |
| 400 | Validation error |
| 401 | Missing, invalid or expired access token |
| 403 | Authenticated but not permitted (including `HOUSEHOLD_REQUIRED`) |
| 404 | Not found **or belongs to another household** |
| 409 | Conflict: stale version, duplicate, invalid state transition (e.g. completing a locked step) |
| 413 | Upload too large |
| 415 | Unsupported image type |
| 423 | Account locked |
| 429 | Rate limit exceeded |
| 500 | Unexpected server error |
| 503 | A required external dependency is unavailable (rare; most integrations degrade instead) |

### 10.3 Idempotency

Actions that trigger cross-module changes accept an `Idempotency-Key` header (a client-generated UUID): "Cook this", cooked confirmation, Done shopping and Undo. The server stores the key with the result for 24 hours; a repeated request with the same key returns the original result instead of repeating the action. This protects against double taps and network retries.

**Implementation:** controllers of IK endpoints wrap their one service call in `common.web.IdempotentRequests.execute(context, request, action)`. It claims the key in its own transaction (so a concurrent retry gets `409 REQUEST_IN_PROGRESS`), then runs the action and stores its response in **one** transaction, so an action never commits without its stored result. A failed action rolls back completely and releases the key. Rows are deleted after 24 hours by the daily cleanup job (Section 4.5).

### 10.4 Error response format

All errors use **RFC 9457 Problem Details** (supported natively by Spring), with two extra fields:

| Field | Meaning |
|---|---|
| `type` | Stable URI per error type |
| `title` | Short, human-readable summary |
| `status` | HTTP status code |
| `detail` | Plain-language explanation safe to show the user |
| `instance` | Request path |
| `code` | Stable machine-readable error code (e.g. `STEP_LOCKED`, `INVITE_CODE_INVALID`, `EMAIL_TAKEN`) |
| `requestId` | Matches the server log entry |
| `fieldErrors` | For validation errors only: list of `{ field, code, message }` |

The frontend maps `code` and `fieldErrors` to the exact messages in PRD §13 and DESIGN §10.3. It never displays raw server text for unknown errors; it shows the generic message instead.

### 10.5 Action responses with linked changes

Endpoints that can trigger rules return, in addition to the main resource:

- `actionBatchId`: used by `POST /api/v1/action-batches/{id}/undo`
- `changes`: list of `{ module, kind, summary, targetId }` used for the linked-change toast (DESIGN §7.13)

### 10.6 Endpoint overview

This is the resource map. Exact request and response shapes are defined in the OpenAPI spec, which is the contract between frontend and backend.

| Module | Main endpoints |
|---|---|
| **Auth** | `POST /auth/signup` · `POST /auth/login` · `POST /auth/refresh` · `POST /auth/logout` · `POST /auth/password` (change) · `POST /auth/password-reset/request` · `POST /auth/password-reset/confirm` |
| **Me** | `GET /me` · `PATCH /me` (profile, preferences, briefing time) · `GET/PUT /me/notification-settings` |
| **Household** | `POST /households` · `POST /households/join` · `GET /household` · `PATCH /household` · `POST /household/invite-code/regenerate` · `DELETE /household/members/{userId}` · `POST /household/transfer-ownership` · `POST /household/leave` · `DELETE /household` · `GET/PUT /household/pantry-staples` |
| **Tasks** | `GET /tasks?date=` · `POST /tasks` · `GET/PATCH/DELETE /tasks/{id}` · `POST /tasks/{id}/complete` · `POST /tasks/{id}/reopen` · `POST /tasks/{id}/reschedule` · `GET /task-templates` · `POST /tasks/from-template` · `GET /tasks/{id}/reschedule-options` |
| **HomeCare** | `GET/POST /chores` · `PATCH/DELETE /chores/{id}` · `GET /chore-occurrences?from=&to=&assignee=&status=` · `POST /chore-occurrences/{id}/complete` · `POST /chore-occurrences/{id}/reopen` · `GET /chores/history` |
| **Pantry** | `GET /ingredients?query=` · `GET/POST /pantry-items` · `PATCH/DELETE /pantry-items/{id}` · `POST /pantry-items/{id}/adjust` (delta) · `POST /pantry-items/{id}/discard` · `GET /pantry-items/{id}/log` |
| **Recipes** | `GET /recipes?mealType=&diet=&cuisine=&maxPrep=&difficulty=&availableOnly=&highProtein=` (ranked) · `GET /recipes/{id}` (with availability) · `POST/PATCH/DELETE /recipes/{id}` (custom) · `PUT/DELETE /recipes/{id}/favourite` · `POST /recipes/{id}/cook` · `GET /meal-plans?from=&to=` · `DELETE /meal-plans/{id}` · `GET /meal-plans/{id}/deduction-preview` · `POST /meal-plans/{id}/cook-confirmation` |
| **Shopping** | `GET/POST /shopping-items` · `PATCH/DELETE /shopping-items/{id}` · `POST /shopping/complete` · `GET /shopping/export` (plain text) |
| **Wardrobe** | `GET/POST /wardrobe/items` · `PATCH/DELETE /wardrobe/items/{id}` · `POST/DELETE /wardrobe/items/{id}/photo` · `GET /outfits/suggestions?occasion=&season=` · `POST /outfits/wear` · `GET/POST /outfits/saved` · `DELETE /outfits/saved/{id}` |
| **Devices** | `GET/POST /devices` · `PATCH/DELETE /devices/{id}` · `POST /devices/{id}/state` · `GET/POST /devices/{id}/schedules` · `PATCH/DELETE /device-schedules/{id}` · `GET /devices/{id}/log` |
| **Intelligence** | `GET /whats-next` · `GET /briefing/today` · `POST /action-batches/{id}/undo` · `GET/PUT /household/rules` (Owner) |
| **Notifications** | `GET /notifications` · `POST /notifications/{id}/read` · `POST /notifications/read-all` · `POST /push-subscriptions` · `DELETE /push-subscriptions/{id}` |
| **Platform** | `GET /actuator/health` (public, minimal) |

All paths above are under `/api/v1`.

### 10.7 Voice (Alexa, ADR 0035)

The `voice` module has its own endpoint for the Alexa skill. It verifies Amazon's signature, finds the user through account linking and calls the public interfaces of `tasks`, `shopping` and `pantry`. Its tokens are separate from HOMI's sessions and are accepted only there (API.md §8.13, §11.3).

---

## 11. External Services

### 11.1 Integration pattern

Every external service is accessed through an **interface (port) in the owning module** with one implementation (adapter). This keeps vendor SDKs out of business logic, allows a fake implementation in tests and local development, and makes providers replaceable.

| Port | Module | MVP adapter | Dev/test adapter |
|---|---|---|---|
| `PushSender` | notifications | FCM (Firebase Admin SDK) | Logs to console |
| `ImageStorage` | wardrobe (shared by recipes) | Cloudinary SDK | Local filesystem under a dev folder |
| `WeatherProvider` | wardrobe | Open-Meteo over HTTPS (ADR 0032) | Off, or a fake in tests |
| `GarmentAnalyzer` | wardrobe | Claude Messages API over HTTPS, only with `AI_ENABLED` and a key (ADR 0032) | Tags from the photo's pixels |
| `EmailSender` | accounts | SMTP or a transactional email provider (ADR 0012) | Logs that an email was not sent, never the link (Section 14.3) |
| `PantryTextParser` | pantry | **None in MVP** (Section 12) | — |

### 11.2 Service details

| Service | Calls made | Timeouts and retries | Failure behaviour |
|---|---|---|---|
| **FCM** | Send to each of the user's device tokens after commit | 5 s timeout; no retry in the request path; failures logged | In-app notification is still saved (INT-01). Invalid tokens are deleted |
| **Cloudinary** | Upload with resizing, delete on item deletion | 15 s timeout for upload; 1 retry on network error | Item saved without photo; user sees the DESIGN §10.3 message (INT-02) |
| **Weather** (optional) | Daily forecast for the user's or the trip's city; cached in memory per city for 30 minutes | 3 s timeout; no retry | Outfits without weather, with a notice (INT-03) |
| **Clothing recognition** (optional) | One photo per added garment | Timeout; no retry | Tags from the photo's pixels, marked for review |
| **Email** (optional) | Password reset email | 10 s timeout; 1 retry | Generic "try again later" message; reset token is invalidated |

**Rule (INT-04):** no external call happens inside a database transaction, and no external failure may block login, tasks, pantry, recipes or shopping.

### 11.3 Credentials

- Firebase service-account JSON and the Cloudinary secret are provided only through environment variables or the hosting provider's secret store (Section 13). They are never committed.
- The frontend receives only **public** values: the Firebase web config and VAPID public key. Image upload never goes directly from the browser to Cloudinary, so no Cloudinary credential reaches the browser.

---

## 12. AI Architecture

### 12.1 MVP: no AI, with two optional exceptions

The MVP needs **no AI or LLM services** (PRD §17 constraint, PRD D7). The two optional uses, both off by default, are recipe ideas and tagging clothing photos (both ADR 0032); outfits, requests and trips are still planned by plain Java rules. All "intelligence" (recipe matching, outfit suggestions, What's Next, Morning Briefing, rescheduling, cross-module rules) is deterministic Java logic, which is predictable, testable, free and explainable in a viva.

**Recipe ideas:** `RecipeIdeaService` asks the `RecipeIdeaGenerator` port in the `recipes` module; `ClaudeRecipeIdeaGenerator` calls the Claude Messages API over HTTPS with Spring's `RestClient` (no SDK).

| Design rule | How |
|---|---|
| Nothing is saved without the user | The endpoint only returns ideas. "Save" uses the normal `POST /recipes` |
| Model output is untrusted | Answer constrained to a JSON schema, then checked again: limits, units, duplicates, the household's diet, no meat in a meat-free dish |
| No personal data | Sent: ingredient names, what is in stock, diet, favourite cuisines and the typed wish. Never names, emails or IDs |
| Prompt injection | Instructions are fixed on the server, the kitchen is sent as JSON data, and the output can only ever become a suggestion |
| Off by default | Without `AI_ENABLED=true` and a key, or if the provider fails, the endpoint answers `503` and the page shows saved recipes |
| Cost | 20 requests a day per user; 90 s timeout; asked for by a tap, or once when the household has no recipes of its own |

### 12.2 Post-MVP: natural-language pantry input

When approved (PRD D7), AI is introduced for **one narrow job**: turning text like "I bought 2 packets of milk and 500 g paneer" into a draft list of pantry additions.

| Design rule | Reason |
|---|---|
| Behind the `PantryTextParser` port in the `pantry` module | Provider can change; tests use a fake |
| Provider-agnostic adapter calling the chosen LLM API over HTTPS | No vendor lock-in |
| Model is asked for a strict JSON structure (item name, quantity, unit); the response is validated against that schema and the ingredient catalogue | Never trust model output as-is |
| **Output is a draft only.** The user reviews and confirms in the normal add-items screen before anything is saved | PRD principle "Suggest, don't force"; protects data quality |
| Only the typed text is sent: no user name, email or household data | Privacy (PRD §11.3) |
| Feature-flagged; disabled automatically if the API key is missing or the provider errors | Core flows never depend on AI (INT-04) |
| Per-user daily limit (e.g. 20 requests) and request timeout of 10 s | Cost and abuse control |
| Input length limit (e.g. 500 characters); prompt instructions are fixed on the server and the user text is passed only as data | Reduces prompt-injection risk; the output can only ever create draft pantry items |

### 12.3 Other future AI uses (not planned)

Pattern-based "Household Learning" is listed in PRD §5.2. Clothing recognition is built (ADR 0032). If approved later, they follow the same rules: a port in the owning module, suggestions only, user confirmation, feature flag.

---

## 13. Environment Configuration

### 13.1 Profiles

| Profile | Used for | Differences |
|---|---|---|
| `dev` | Local development | Local Docker database, console adapters for push/email, local image storage, SQL logging, Swagger on, demo data seeded |
| `test` | Automated tests | Testcontainers database, fake adapters, fixed clock |
| `demo` | Shared demo/staging environment | Real FCM and Cloudinary, demo data seeded, Swagger on |
| `prod` | Production | Real services, no demo data, Swagger off, minimal actuator exposure |

### 13.2 Configuration rules

- Configuration follows the **12-factor** approach: everything that differs between environments comes from environment variables.
- `application.yml` holds safe defaults; profile files override them; **secrets are never in any file in the repository**.
- `.env.example` lists every variable with a description and a fake value. Developers copy it to `.env` (git-ignored).
- The application **fails to start** in `demo` and `prod` if a required variable is missing or the JWT secret is shorter than 32 bytes.

### 13.3 Variables

| Variable | Required in | Description |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | all | `dev`, `demo` or `prod` |
| `APP_BASE_URL` | demo, prod | Public URL, used in email links and cookie settings |
| `DB_URL` | all | JDBC URL to PostgreSQL |
| `DB_USERNAME` / `DB_PASSWORD` | all | Database credentials (secret) |
| `JWT_SECRET` | all | At least 32 random bytes, base64 (secret) |
| `JWT_ACCESS_TTL` | optional | Default 15 minutes |
| `REFRESH_TOKEN_TTL` | optional | Default 7 days |
| `FIREBASE_CREDENTIALS_JSON` | demo, prod | Service-account JSON (secret) |
| `CLOUDINARY_URL` | demo, prod | Cloudinary connection string (secret) |
| `WEATHER_ENABLED` | optional | Default `true` (ADR 0032) |
| `MAIL_ENABLED`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | if PRD D3 = A | Email settings (password is secret) |
| `AI_ENABLED`, `AI_API_KEY`, `AI_MODEL` | optional | Recipe ideas and clothing photo tagging (ADR 0032; key is secret) |
| `LOG_LEVEL` | optional | Default `INFO` |
| `VITE_FIREBASE_*` (apiKey, projectId, messagingSenderId, appId, vapidKey) | build time | **Public** Firebase web config for the frontend |

---

## 14. Error Handling and Observability

### 14.1 Backend error handling

- Business code throws a small set of typed exceptions, each mapped to one HTTP status and an error code:

| Exception | Status | Example codes |
|---|---|---|
| `ValidationException` (plus Bean Validation failures) | 400 | `VALIDATION_FAILED` |
| `NotFoundException` | 404 | `TASK_NOT_FOUND` |
| `ForbiddenException` | 403 | `OWNER_ONLY`, `HOUSEHOLD_REQUIRED` |
| `ConflictException` | 409 | `STEP_LOCKED`, `STALE_VERSION`, `ALREADY_MEMBER`, `OWNER_CANNOT_LEAVE` |
| `AccountLockedException` | 423 | `ACCOUNT_LOCKED` |
| `RateLimitedException` | 429 | `TOO_MANY_REQUESTS` |
| `ExternalServiceException` | logged; mapped per Section 11.2 | `IMAGE_UPLOAD_FAILED` |

- One global exception handler converts all exceptions into the Problem Details format (Section 10.4).
- Unexpected exceptions return a generic 500 with the request ID. The stack trace is logged, **never** returned (NFR-SEC-07).
- Database unique-constraint violations from idempotency keys are caught and treated as "already done", not as errors.
- Error codes are listed in one place in `common/error` and documented in OpenAPI so the frontend can map them.

### 14.2 Frontend error handling

| Situation | Handling |
|---|---|
| Field validation | Zod schema inline first; server `fieldErrors` mapped onto the same fields |
| Action error | Error toast with the mapped message; optimistic changes rolled back |
| Query error | Section-level or page-level error state (DESIGN §10.3) with Retry |
| 401 | Single silent refresh; then redirect to login with return URL |
| Network offline | Detected from browser events; offline banner, write actions disabled |
| Unexpected render error | An error boundary per route shows the page-level error state, so one broken screen does not break the app shell |

### 14.3 Logging

- Structured JSON logs in `demo` and `prod`; readable text in `dev`.
- Every request gets a request ID (accepted from the client header or generated), included in all log lines and in error responses.
- Log levels: `INFO` for business events (user signed up, rule executed), `WARN` for handled problems (external service failed), `ERROR` for unexpected exceptions.
- **Never logged:** passwords, tokens, cookies, authorization headers, reset links, full email bodies, image contents (NFR-MAIN-05). Emails are masked (`s***@gmail.com`).
- Rule executions are also stored in the `rule_executions` table (FR-INT-02) for debugging and the demo.

### 14.4 Monitoring (MVP level)

- `GET /actuator/health` for the host's health check (database connectivity included; details hidden publicly).
- The hosting provider's built-in log viewer and CPU/memory graphs are sufficient for the MVP.
- Scheduled jobs log a one-line summary per run (items processed, duration).
- A free uptime monitor pings the health endpoint during the evaluation period (NFR-REL-04).

---

## 15. Security Boundaries

### 15.1 Trust zones

| Zone | Trust level | Rule |
|---|---|---|
| Browser (React app) | **Untrusted** | All UI checks are for user experience only. Every rule is re-checked on the server |
| API boundary (Spring Security filter chain) | Enforcement point | Authentication, CORS/origin rules, rate limits, request size limits |
| Application services | Trusted | Authorization (role, ownership, household scope) and business validation |
| Database | Trusted, private | Reachable only from the application, over TLS, with a least-privilege user |
| External services | Semi-trusted | Responses validated; timeouts set; failures contained |
| AI provider (recipe ideas) | **Untrusted output** | Output treated as user input: validated and confirmed by the user |

### 15.2 Controls

| Threat | Control |
|---|---|
| Cross-household data access (the biggest risk) | Household ID only from server context; all queries scoped; `404` for other households' IDs; dedicated integration tests that try to access another household's resources on every endpoint (PRD §18.1 item 4) |
| Stolen tokens | Short-lived access token in memory; httpOnly refresh cookie with rotation and reuse detection; HTTPS only |
| Cross-site request forgery | API authenticates with the `Authorization` header (not sent automatically by browsers). The refresh cookie is `SameSite=Strict` and scoped to auth paths; refresh additionally requires a custom request header |
| Cross-site scripting | React escapes output by default; no rendering of raw HTML from users; strict Content Security Policy (self, Cloudinary images, Firebase endpoints) |
| SQL injection | JPA parameter binding only; no string-built SQL |
| Brute-force login | Account lockout (FR-ACC-05) + per-IP rate limit on auth endpoints |
| Malicious uploads | Server-side size limit (5 MB), content-type sniffing (JPG/PNG/WEBP only), images stored and served by Cloudinary, never by our server |
| Mass assignment | Request DTOs contain only fields a user may set; entities are never bound directly from requests |
| ID enumeration | Random UUIDs; uniform `404` |
| Sensitive data exposure | DTOs never include password hashes or tokens; logs redacted (Section 14.3) |
| Secrets leakage | Environment variables only; `.env` and credential files git-ignored; secret scanning enabled on the GitHub repository |
| Clickjacking and other browser attacks | Security headers: `Content-Security-Policy`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, `Strict-Transport-Security` |
| Vulnerable dependencies | Dependabot alerts and weekly update pull requests for Maven and npm |
| Request flooding | Maximum request body 6 MB; rate limits per user and per IP |

### 15.3 Rate limits (MVP)

Implemented as a simple in-memory counter in a servlet filter. This is valid because there is only one instance; see Section 18 for scaling.

| Scope | Limit |
|---|---|
| Login, signup, password reset (per IP) | 10 requests per minute |
| Join household with code (per user) | 10 attempts per 15 minutes |
| All other API calls (per user) | 300 requests per minute |
| Image uploads (per user) | 30 per hour |

### 15.4 CORS

With the single-origin deployment (AD1), CORS is **disabled** (same origin). In development, the Vite proxy makes requests same-origin too. If AD1 is changed to separate hosting, allow exactly one configured frontend origin, with credentials, and nothing else.

---

## 16. Testing and Deployment

### 16.1 Test strategy

| Level | Tool | Scope | Target |
|---|---|---|---|
| **Unit** (backend) | JUnit 5, Mockito | Pure logic: match score, ranking, outfit rules, recurrence, step locking, What's Next priority, every rule R1–R11 | ≥ 60% coverage of `application` and `domain` packages (NFR-MAIN-01); 100% of listed logic classes |
| **Integration** (backend) | Spring Boot Test, MockMvc, Testcontainers PostgreSQL | Each endpoint's happy path, validation, permissions; cross-module flows (Cook this, cooked confirmation, Done shopping, Undo); scheduler idempotency; migrations apply cleanly | Every endpoint |
| **Security** (backend) | Integration tests | For every household-scoped endpoint: a user from household B gets `404` for household A's resource. Owner-only endpoints reject Members | 0 failures (PRD §18.3) |
| **Architecture** | ArchUnit | Module boundary rules (Section 4.3) | Build fails on violation |
| **Component** (frontend) | Vitest, React Testing Library, MSW | Design-system components (states, keyboard, ARIA); feature components with mocked API | All design-system components |
| **End-to-end** | Playwright | Journeys J1–J8 against the full stack in Docker | All 8 journeys |
| **Accessibility** | Playwright + axe-core | Every page in the E2E run | No serious or critical issues (DESIGN §13.5) |
| **Manual** | Checklists | Screen-reader spot checks, 360 px / 200% zoom, DESIGN §17 checklist | Per screen before done |

Test data rules:

- Tests create their own data through builders; they never depend on seed demo data.
- Time-dependent tests use the fixed clock.
- External services are always faked in automated tests.

### 16.2 Branching and reviews

- `main` is always deployable and protected.
- Feature branches named `feature/<module>-<short-description>`; pull requests into `main`.
- Each pull request needs: passing CI, one approval from a teammate in another role (NFR-MAIN-04), and the DESIGN.md §17 checklist for UI changes.
- Commit messages reference requirement IDs (e.g. `FR-PAN-07: deduct earliest-expiry batch first`).

### 16.3 Continuous integration (every pull request)

1. Backend: compile, unit tests, integration tests (Testcontainers), ArchUnit, coverage report.
2. Frontend: install, type-check, lint, unit/component tests, production build.
3. Contract check: regenerate OpenAPI types; fail if the generated types differ from the committed ones.
4. Build the Docker image (not pushed).

End-to-end tests run on pull requests to `main` that touch more than one module, and nightly.

### 16.4 Build and packaging

- A **multi-stage Dockerfile**:
  1. builds the React app,
  2. copies the build into the backend's static resources and builds the Spring Boot jar,
  3. produces a small runtime image with only a Java 21 JRE and the jar, running as a **non-root** user.
- The image is tagged with the Git commit SHA.

### 16.5 Deployment

| Step | Detail |
|---|---|
| Trigger | Merge to `main` (after CI passes) |
| Environments | `demo` (auto-deploy from `main`) and `prod` (manual promotion of a tested image). For a student project, these may be one environment; see AD3 |
| Migrations | Flyway runs automatically at application start-up. Migrations must be backward-compatible with the previous version (add columns before using them; remove columns in a later release) |
| Rollout | Host performs a health-checked replace: the new container must pass `/actuator/health` before traffic switches |
| Rollback | Redeploy the previous image tag. Because migrations are backward-compatible, the old version still works with the new schema |
| Secrets | Set in the host's secret settings, never in the workflow file |
| Post-deploy check | Automated smoke test: health endpoint, login with a test account, load Home |

**Hosting (AD3, PRD D10, decided in ADR 0019):** a free Render web service with a free Neon PostgreSQL database, kept awake by an external health-check monitor. The criteria were: any provider that offers (a) container deployment from GitHub with HTTPS, (b) a managed PostgreSQL with daily backups, and (c) a free or student tier. Avoid providers whose free tier sleeps the app if live reminders are needed during evaluation, since a sleeping app cannot run scheduled jobs.

---

## 17. Architecture Decisions Requiring Approval

| ID | Decision | Options | Recommendation |
|---|---|---|---|
| **AD1** | Deployment shape | A) Single deployable: Spring Boot serves the React build · B) Separate static frontend host + API host | **A**: one URL, no CORS, simpler cookies, one deployment |
| **AD2** | Build tool | A) Maven · B) Gradle | **A**: more familiar, simpler for the team |
| **AD3** | Hosting provider (app + database) | Choose per criteria in Section 16.5 | Decide with PRD D10; must not sleep during the evaluation period |
| **AD4** | Frontend language | A) TypeScript · B) JavaScript | **A**: generated API types prevent contract bugs between Person 1 and Persons 2–4 |
| **AD5** | Styling approach | A) CSS Modules + CSS variables · B) Tailwind CSS with DESIGN tokens in its config | **A**: no extra tool to learn; tokens map 1:1 to CSS variables |
| **AD6** | Migration numbering | A) Number blocks per module · B) Timestamp-based versions | **A**: avoids clashes across 4 developers, easy to read |
| **AD7** | Undo window | A) 30 minutes · B) 30 seconds (only while the toast or menu is visible) | **A**: generous, and still simple to implement |

---

## 18. MVP vs Future Scalability

### 18.1 What the MVP includes

Everything in Sections 1–16: one container, one database, in-process events and scheduler, in-memory rate limiting and weather cache, AI only for optional recipe ideas, optional Alexa voice commands (ADR 0035).

### 18.2 What changes when HOMI grows

Each item below is **out of scope for the MVP**. It has a clear trigger, so the team knows when to act instead of building it early.

| Future need | Trigger | Change |
|---|---|---|
| **More than one application instance** | Sustained CPU > 70%, or a requirement for zero-downtime with redundancy | Add ShedLock (database-backed) so each scheduled job runs on only one instance; move rate limiting to a shared store; move the weather cache to a shared cache. Sessions already work across instances (stateless access tokens, refresh tokens in the database) |
| **Reliable event delivery** | After-commit work (push notifications) must survive crashes | Add a transactional outbox table (or Spring Modulith's event publication registry) and a retry worker |
| **Slow dashboard or ranking queries** | p95 latency > 500 ms (NFR-PERF-01) | First add indexes and query tuning; then cache recipe data and ingredient catalogue in memory; only then consider Redis |
| **Database load** | Database CPU consistently high | Larger instance; read replica for heavy read endpoints |
| **Real-time updates between members** | User feedback that refresh-on-focus is not enough | Server-Sent Events for "household changed" signals (simpler than WebSockets) |
| **More voice (Google Home, more commands)** | Product approval | Another adapter in the `voice` module (Section 10.7) |
| **Natural-language input** | PRD D7 approved | `PantryTextParser` adapter (Section 12.2) |
| **Real smart-device control** | Product approval and suitable device APIs | Replace the simulated device adapter with provider adapters behind a `DeviceController` port; add per-provider OAuth |
| **Native mobile apps** | Product approval | The REST API is already client-agnostic; add mobile push via the same FCM project |
| **Extracting a service** | A module needs independent scaling or a separate team | Module boundaries (Section 4.3) and event contracts make extraction possible. Not expected for this product's scale |
| **Multiple households per user** | Product approval | Remove the unique membership constraint; add household selection to the access context |
| **Observability at scale** | Multiple instances or real users | Central log aggregation, metrics dashboards and alerting |

### 18.3 Things that should stay simple even at larger scale

- Keep the modular monolith unless a specific module proves it needs separate scaling.
- Keep rule logic deterministic, with AI limited to suggestions the user confirms.
- Keep a single REST API as the contract for all clients.

---

*End of ARCHITECTURE.md v1.0*
