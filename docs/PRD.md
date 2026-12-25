# HOMI — Product Requirements Document

**Product:** HOMI — Smart Personal Household Assistant
**Tagline:** Your home. Your routine. Your life.
**Document status:** Draft v1.0, awaiting approval
**Last updated:** 10 December 2026
**Audience:** Development team (4 members), coding agent, project evaluators

> This PRD is the single source of truth for building HOMI. When this document and any other source disagree, this document wins. Items marked **[ASSUMPTION]** were inferred and should be confirmed. Items marked **[DECISION NEEDED]** must be approved before building the affected feature. All decisions are collected in [Section 14](#14-decisions-requiring-approval).

---

## Table of Contents

1. [Problem Statement](#1-problem-statement)
2. [Value Proposition](#2-value-proposition)
3. [Target Users](#3-target-users)
4. [Product Principles](#4-product-principles)
5. [Scope: MVP, Later and Out of Scope](#5-scope-mvp-later-and-out-of-scope)
6. [Roles and Permissions](#6-roles-and-permissions)
7. [Core User Journeys](#7-core-user-journeys)
8. [User Stories](#8-user-stories)
9. [Features and Functional Requirements](#9-features-and-functional-requirements)
10. [Pages and Screens](#10-pages-and-screens)
11. [Data Requirements](#11-data-requirements)
12. [Integrations](#12-integrations)
13. [Loading, Empty and Error States](#13-loading-empty-and-error-states)
14. [Decisions Requiring Approval](#14-decisions-requiring-approval)
15. [Assumptions](#15-assumptions)
16. [Non-Functional Requirements](#16-non-functional-requirements)
17. [Technical Constraints](#17-technical-constraints)
18. [Success Criteria](#18-success-criteria)
19. [Glossary](#19-glossary)

---

## 1. Problem Statement

Running a home involves many small, connected responsibilities: daily tasks, chores, groceries, meals, laundry and getting dressed. Today people manage these in separate places: to-do apps, notes, memory, family WhatsApp groups and the fridge itself.

This causes predictable failures:

- **Food is wasted** because nobody remembers what is in the kitchen or when it expires.
- **"What should we cook?"** is answered daily from scratch, ignoring what is already at home.
- **Shopping trips miss items** because the list is not linked to what is actually running out.
- **Multi-step chores stall**, for example laundry that is washed but left undried.
- **Household work is unevenly shared** and untracked between family members or flatmates.
- **Existing apps are isolated.** A to-do app does not know what is in the pantry, and a recipe app does not know what is in the kitchen.

The core problem is not a lack of tools. **The tools do not talk to each other.**

---

## 2. Value Proposition

HOMI is one application in which household modules share data and react to each other. **One user action updates every module it affects.**

**Example:** A user picks *Paneer Fried Rice* for dinner. HOMI then:

1. checks the pantry,
2. adds missing ingredients to the shopping list,
3. schedules cooking in today's tasks,
4. sends a reminder before cooking time, and
5. deducts the ingredients after the user confirms the meal was cooked.

| A normal app… | HOMI… |
|---|---|
| Tells you what you wrote down | Understands what you have and what needs doing |
| Shows a list of recipes | Shows recipes you can cook **now**, using food that expires soonest |
| Needs you to write a shopping list | Builds the shopping list from low stock and planned meals |
| Shows separate lists | Gives one answer to "What should I do next?" |

**Positioning statement:** For households that juggle daily chores, groceries and meals, HOMI is a household assistant that connects tasks, pantry, meals and wardrobe so that one decision updates everything. Unlike standalone to-do or recipe apps, HOMI understands the household as a whole.

---

## 3. Target Users

### 3.1 Primary Personas

| Persona | Description | Key needs |
|---|---|---|
| **P1: Independent Student / Young Professional** (e.g. "Arjun", 21, living in a PG or shared flat in Bengaluru) | Manages their own food, laundry and room for the first time. Short on time and budget. | Know what to cook with what they have, avoid food waste, not forget laundry, plan outfits for college or office |
| **P2: Household Organiser** (e.g. "Meera", 38, manages a family of four) | Runs the kitchen and coordinates chores across family members. | Track groceries and expiry, plan meals, assign chores to family members and see what is done |
| **P3: Flatmate Group** (3–4 people sharing a flat) | Share a kitchen and common chores. | A fair, visible chore split and one shared shopping list |

### 3.2 Secondary Users

- **Household Members:** family members or flatmates invited by an organiser who mainly complete assigned tasks and chores.

### 3.3 Not Target Users (for now)

- Commercial kitchens, hostels or property managers
- Users who need real smart-appliance control (see [Section 5.3](#53-out-of-scope))

**[ASSUMPTION]** The primary market is urban India, so recipes default to Indian cuisine, metric units and the Asia/Kolkata timezone.

---

## 4. Product Principles

1. **Connected over comprehensive.** Fewer features that work together beat many isolated ones.
2. **Suggest, don't force.** HOMI suggests changes such as stock deductions, reschedules and shopping-list additions. The user stays in control and every automatic change can be undone.
3. **Deterministic first.** All intelligence in the MVP is rule-based Java logic. AI APIs are optional extras and never required for a core flow.
4. **Fast data entry.** Adding a pantry item or a task must take seconds, or users will abandon the app.
5. **One home, many people.** Data belongs to a household, not just one user.

---

## 5. Scope: MVP, Later and Out of Scope

### 5.1 MVP (Phases 1 and 2, built in roughly 10–11 weeks)

| # | Module | MVP includes |
|---|---|---|
| M0 | **Accounts & Household** | Sign up, log in, log out, create a household, invite members with a join code, roles |
| M1 | **My Day** | Tasks (one-time and recurring), priorities, due times, task dependencies, task templates (e.g. Laundry), daily dashboard |
| M2 | **HomeCare** | Recurring chores, assignment to members, completion tracking, chore history |
| M3 | **Smart Pantry** | Inventory with quantity, unit, category, expiry, low-stock threshold; consumption tracking |
| M4 | **What's Cooking?** | Recipe library (seeded), filters, ingredient match score, expiry-priority ranking, missing-ingredient view, "Cook this" flow |
| M5 | **Shopping List** | Manual items, automatic items from low stock and selected recipes, mark as bought → restock pantry |
| M6 | **My Wardrobe** | Upload clothing photos, manual tagging, rule-based outfit suggestions by occasion, recently worn tracking |
| M7 | **HOMI Intelligence Engine** | Cross-module rules (Section 9.8), "What's Next?", Morning Briefing, smart rescheduling suggestions |
| M8 | **Notifications** | In-app notification centre and push notifications for reminders and alerts |
| M9 | **Smart Home (Simulated)** | Virtual devices with on/off state and schedules, no real hardware. **[DECISION NEEDED: D1]** |

### 5.2 Later (Phase 3, not in the MVP)

| Feature | Why it is deferred |
|---|---|
| Natural-language pantry input ("I bought 2 milk packets and 500g paneer") | Needs an AI API. Planned as the first post-MVP feature. **[DECISION NEEDED: D7]** |
| Alexa custom skill ("Alexa, ask HOMI what I need to do today") | **On hold by product decision.** The backend will expose the APIs it needs so it can be added later without rework. |
| Google Home integration | Depends on the voice decision |
| Household Learning (detecting routine patterns) | Needs weeks of usage data to be useful |
| Chore rotation between members | Nice to have; manual assignment covers the need |
| Receipt scanning | Not needed for the core flow |

### 5.3 Out of Scope

- Real smart-appliance control (Matter, vendor APIs, robot vacuums)
- Native Android or iOS apps (the MVP is a responsive web app)
- Online grocery ordering or payments
- Nutrition or calorie tracking
- Social features, sharing recipes publicly, community content
- User-generated public recipe marketplace
- Multi-language UI (MVP is English only)
- Offline mode
- Calendar sync (Google Calendar or Outlook)

---

## 6. Roles and Permissions

### 6.1 Roles

| Role | Description |
|---|---|
| **Owner** | Creates the household. Exactly one per household. Full control. |
| **Member** | Joins with an invite code. Uses all modules but cannot manage household settings or members. |

There is no restricted **Child** role in the MVP (D2, decided in ADR 0015).

### 6.2 Permission Matrix

| Action | Owner | Member |
|---|:---:|:---:|
| Edit household name and settings | ✅ | ❌ |
| Generate or revoke invite code | ✅ | ❌ |
| Remove a member | ✅ | ❌ |
| Transfer ownership | ✅ | ❌ |
| Delete household | ✅ | ❌ |
| Leave household | ❌ (must transfer ownership first) | ✅ |
| Create, edit or delete **own** personal tasks | ✅ | ✅ |
| View other members' personal tasks | ❌ | ❌ |
| Create or edit household chores | ✅ | ✅ |
| Delete household chores | ✅ | Only chores they created |
| Assign chores to any member | ✅ | ✅ |
| Complete a chore assigned to them | ✅ | ✅ |
| Complete a chore assigned to someone else | ✅ | ❌ |
| Add, edit or consume pantry items | ✅ | ✅ |
| Delete pantry items | ✅ | ✅ |
| Manage shopping list | ✅ | ✅ |
| Add custom recipes | ✅ | ✅ |
| Edit or delete custom recipes | ✅ | Only their own |
| Manage own wardrobe | ✅ | ✅ |
| View another member's wardrobe | ❌ | ❌ |
| Manage simulated devices | ✅ | ✅ |
| Edit automation rule settings (turn rules on or off) | ✅ | ❌ |

### 6.3 Data Visibility Rules

- **Shared with the household:** pantry, shopping list, chores, custom recipes, devices.
- **Private to each user:** personal tasks, wardrobe, outfits, notification settings.
- A user can belong to **only one household** in the MVP. **[ASSUMPTION]**
- A user must create or join a household before using any module.

---

## 7. Core User Journeys

### J1: Onboarding

1. User signs up with name, email and password.
2. User chooses **Create a household** (becomes Owner) or **Join with code** (becomes Member).
3. Owner sets the household name and, optionally, dietary preference and preferred cuisines.
4. Quick start offers three optional steps: add 5 pantry items, add a chore, upload a clothing item.
5. User lands on the **Home Dashboard**.

**Success:** user reaches the dashboard in under 2 minutes.

### J2: "What can I cook tonight?" (flagship journey)

1. User opens **What's Cooking?** and selects *Dinner*, *Vegetarian*, *Indian*.
2. HOMI shows recipes ranked by match score; recipes using soon-to-expire items rank higher and carry a badge.
3. User opens *Paneer Fried Rice*: 85% match, missing *spring onion*.
4. User taps **Cook this** and picks a time (e.g. 8:00 PM).
5. HOMI:
   - adds *spring onion* to the shopping list (tagged with the recipe),
   - creates a *Cook Paneer Fried Rice* task at 8:00 PM in My Day,
   - schedules a reminder 30 minutes before.
6. At 8:00 PM the user cooks, then marks the task done.
7. HOMI asks **"Update pantry?"** and shows the quantities to deduct, which the user can edit.
8. User confirms; pantry stock is reduced, and any item that falls below its threshold goes onto the shopping list.

### J3: Grocery restock

1. User opens the **Shopping List**, which contains items added manually, from low stock and from recipes, grouped by category.
2. In the store, the user ticks items as bought.
3. When the user taps **Done shopping**, HOMI asks for each ticked item's quantity (prefilled with a default) and expiry date (optional).
4. The items are added to the pantry or their stock is increased.

### J4: Laundry (dependent tasks)

1. User adds **Laundry** from templates.
2. HOMI creates a parent task with four ordered subtasks: *Wash → Dry → Fold → Put away*.
3. Only *Wash* can be completed; the others show as locked.
4. User completes *Wash*; HOMI suggests a *Dry* reminder in 60 minutes (user can accept, change or dismiss).
5. Once all subtasks are complete, the parent task completes automatically.

### J5: Household chores

1. Owner creates *Clean bathroom*: weekly on Saturday, assigned to Ravi.
2. Ravi gets a reminder on Saturday morning.
3. Ravi marks it done; the household sees it in chore history.
4. If it is not done by end of day, it shows as overdue on the dashboard and HOMI suggests a new time.

### J6: Morning routine

1. At the user's briefing time (default 7:30 AM), HOMI sends a push notification: "Your morning briefing is ready".
2. The dashboard shows: today's tasks and chores, items expiring in 2 days, low-stock items, a suggested meal and a suggested outfit.
3. User taps **What's Next?** and gets the top 3 actions to do now.

### J7: Getting dressed

1. User uploads photos of clothing and tags each one with category, colour, occasion and season.
2. User opens **Outfits**, selects *College*, and optionally a weather condition.
3. HOMI suggests 3 outfit combinations, excluding items worn in the last 3 days.
4. User picks one and marks it as **Wearing today**; it is logged as worn.
5. Optionally, HOMI creates an *Iron outfit* task for the evening before.

### J8: Missed task recovery

1. A task's due time passes without being completed.
2. HOMI marks it overdue and offers: **Later today** (next free slot), **Tomorrow, same time**, **Pick a time** or **Dismiss**.
3. User picks an option; the task moves and its reminder is rescheduled.

---

## 8. User Stories

**Priority key:** **P0** = required for the MVP demo. **P1** = MVP, but can slip if needed. **P2** = later.

Every story is considered done only when its acceptance criteria (AC) pass.

### 8.1 Accounts & Household

| ID | Story | Priority | Acceptance criteria |
|---|---|---|---|
| US-01 | As a new user, I want to sign up with email and password so I can use HOMI. | P0 | Email must be unique and valid; password at least 8 characters with a letter and a number; user is logged in after sign-up. |
| US-02 | As a user, I want to log in and stay logged in so I don't sign in every time. | P0 | Session persists for 7 days unless the user logs out; invalid credentials show a generic error. |
| US-03 | As a user, I want to create a household so my family can share data. | P0 | Creator becomes Owner; household has a name and a 6-character invite code. |
| US-04 | As a user, I want to join a household with an invite code. | P0 | A valid code adds the user as Member; an invalid or revoked code shows an error. |
| US-05 | As an Owner, I want to remove members and regenerate the invite code. | P1 | Removed members lose access immediately; the old code stops working. |
| US-06 | As a user, I want to reset my password if I forget it. | P1 | An emailed link, valid once for 30 minutes, lets the user choose a new password (D3, ADR 0012). |
| US-07 | As a user, I want to set my dietary preference, preferred cuisines and briefing time. | P1 | Saved preferences become the defaults for filters and the briefing. |

### 8.2 My Day

| ID | Story | Priority | Acceptance criteria |
|---|---|---|---|
| US-10 | As a user, I want to add a task with title, optional due date/time, priority and notes. | P0 | Only the title is required; the task appears in My Day for its date. |
| US-11 | As a user, I want to set a task to repeat daily, weekly, monthly or every N days. | P0 | The next occurrence is created when the current one is completed or its date passes. |
| US-12 | As a user, I want to mark a task as done or undo that. | P0 | The task moves to Completed; undo restores it. |
| US-13 | As a user, I want tasks with steps that must happen in order (e.g. laundry). | P0 | A step cannot be completed before the previous step; the parent completes when all steps are complete. |
| US-14 | As a user, I want to add tasks from templates (Laundry, Morning Routine, Evening Routine, Charge Devices). | P1 | Template creates the parent task and its steps in one action. |
| US-15 | As a user, I want reminders before a task is due. | P0 | Default 15 minutes before; user can choose none, 5, 15, 30 or 60 minutes. |
| US-16 | As a user, I want HOMI to suggest a new time for a missed task. | P1 | The options from J8 are shown. |

### 8.3 HomeCare

| ID | Story | Priority | Acceptance criteria |
|---|---|---|---|
| US-20 | As a household member, I want to create recurring chores (daily, weekly, monthly). | P0 | Chore has a title, frequency, optional day or time, optional assignee and category (Cleaning, Kitchen, Laundry, Plants, Pets, Maintenance, Other). |
| US-21 | As a household member, I want to assign a chore to a member. | P0 | Assignee sees it in their My Day on due dates. |
| US-22 | As a household member, I want to see pending, overdue and completed chores for the household. | P0 | A filterable chore board with status and assignee. |
| US-23 | As a household member, I want a history of who did what. | P1 | Shows completions for the last 30 days with member and time. |
| US-24 | As a user, I want appliance maintenance reminders (e.g. clean AC filter every 3 months). | P1 | Modelled as a chore in the *Maintenance* category with a long recurrence. |

### 8.4 Smart Pantry

| ID | Story | Priority | Acceptance criteria |
|---|---|---|---|
| US-30 | As a user, I want to add an item with name, quantity, unit, category and optional expiry date. | P0 | Item name autocompletes from the ingredient catalogue; unit defaults to the ingredient's standard unit. |
| US-31 | As a user, I want to set a low-stock threshold per item. | P0 | Defaults come from the ingredient catalogue; can be changed. |
| US-32 | As a user, I want alerts before food expires. | P0 | Alerts 2 days before expiry and on the expiry date. **[ASSUMPTION]** about the 2-day lead time. |
| US-33 | As a user, I want to see items grouped and filtered by category, expiring soon and low stock. | P0 | Filters work together; search by name. |
| US-34 | As a user, I want to quickly reduce or increase quantity. | P0 | +/- controls and a "Used it all" action. |
| US-35 | As a user, I want pantry stock deducted when I cook a recipe. | P0 | Deduction happens only after confirmation (J2 step 7), and the user can edit amounts. |

### 8.5 What's Cooking?

| ID | Story | Priority | Acceptance criteria |
|---|---|---|---|
| US-40 | As a user, I want to filter recipes by cuisine, diet, meal type, maximum prep time and difficulty. | P0 | Filters combine with AND; defaults come from preferences. |
| US-41 | As a user, I want to see which recipes I can make with what I have. | P0 | Each recipe shows a match % and an available/missing ingredient list. |
| US-42 | As a user, I want recipes that use food expiring soon to appear first. | P0 | Ranking follows FR-COOK-05. |
| US-43 | As a user, I want to tap "Cook this" to plan the meal. | P0 | Runs the cross-module flow from J2. |
| US-44 | As a user, I want to add my own recipes. | P1 | Custom recipes are visible to the whole household. |
| US-45 | As a user, I want to save favourite recipes. | P1 | Favourites filter. |

### 8.6 Shopping List

| ID | Story | Priority | Acceptance criteria |
|---|---|---|---|
| US-50 | As a user, I want to add items to a shared shopping list manually. | P0 | Item name, optional quantity and unit. |
| US-51 | As a user, I want low-stock items added automatically. | P0 | Added once; no duplicates while the item is still on the list. |
| US-52 | As a user, I want each item to show why it is on the list. | P1 | Source label: *Manual*, *Low stock*, or *For: [Recipe name]*. |
| US-53 | As a user, I want ticked items added to my pantry after shopping. | P0 | Follows J3. |

### 8.7 My Wardrobe

| ID | Story | Priority | Acceptance criteria |
|---|---|---|---|
| US-60 | As a user, I want to upload a photo of a clothing item and tag it. | P0 | Tags: category, primary colour, occasions (multiple), season. Photo is optional but encouraged. |
| US-61 | As a user, I want outfit suggestions for an occasion. | P0 | Up to 3 combinations following FR-WARD-04. |
| US-62 | As a user, I want HOMI to avoid suggesting clothes I wore recently. | P1 | Items worn in the last 3 days are excluded. **[ASSUMPTION]** about the 3-day window. |
| US-63 | As a user, I want to save outfits I like. | P1 | Saved outfits list. |
| US-64 | As a user, I want outfit suggestions that suit the weather. | P1 | Live forecast for the user's city (ADR 0032). |
| US-65 | As a user, I want a reminder to iron tomorrow's outfit. | P2 | Optional task created from J7 step 5. |

### 8.8 Intelligence, Dashboard and Notifications

| ID | Story | Priority | Acceptance criteria |
|---|---|---|---|
| US-70 | As a user, I want a "What's Next?" button that tells me the most important things to do now. | P0 | Returns up to 3 items per FR-INT-03 with a one-line reason each. |
| US-71 | As a user, I want a morning briefing. | P0 | Contents per FR-INT-04. |
| US-72 | As a user, I want a notification centre listing all alerts. | P0 | Unread count badge; mark as read; mark all as read. |
| US-73 | As a user, I want push notifications on my phone or browser. | P1 | Requires browser permission; respects per-type settings. |
| US-74 | As a user, I want to turn specific notification types on or off. | P1 | Settings per type (Section 9.9). |
| US-75 | As an Owner, I want to turn automation rules on or off. | P1 | Each rule in Section 9.8 has a toggle. |

### 8.9 Smart Home (Simulated)

| ID | Story | Priority | Acceptance criteria |
|---|---|---|---|
| US-80 | As a user, I want to add a virtual device (light, plug, fan, AC, robot vacuum, washing machine). | P1 | Device has a name, type and room. |
| US-81 | As a user, I want to turn a device on or off. | P1 | State changes and is logged. |
| US-82 | As a user, I want to schedule a device (e.g. vacuum at 11 AM every weekday). | P1 | State changes at the scheduled time. |

---

## 9. Features and Functional Requirements

Requirement IDs (FR-XXX-NN) must be referenced in tasks, commits and tests.

### 9.1 Accounts & Household (M0)

- **FR-ACC-01** Register with name, email and password. Emails are stored in lowercase and must be unique.
- **FR-ACC-02** Log in with email and password and receive an access token. Sessions last 7 days.
- **FR-ACC-03** Log out invalidates the session on the client.
- **FR-ACC-04** Passwords are stored as one-way hashes, never in plain text.
- **FR-ACC-05** After 5 failed login attempts in 15 minutes, lock that account for 15 minutes.
- **FR-HH-01** A user without a household can only access onboarding.
- **FR-HH-02** Creating a household makes the creator Owner and generates a unique 6-character alphanumeric invite code.
- **FR-HH-03** Joining with a valid code adds the user as Member.
- **FR-HH-04** The Owner can regenerate the code (the old one is invalidated), remove members and transfer ownership.
- **FR-HH-05** Every data request is scoped to the user's household. A user must never read or change another household's data.
- **FR-HH-06** Deleting a household requires typing the household name to confirm and permanently deletes all its data.
- **FR-HH-07** Household settings: name, timezone (default Asia/Kolkata), dietary preference, preferred cuisines, pantry staples list (FR-COOK-04).

### 9.2 My Day (M1)

- **FR-TASK-01** A task has: title (required, max 120 chars), notes (optional, max 1000), due date (optional), due time (optional), priority (Low/Medium/High, default Medium), status (Pending/Done), reminder offset, recurrence, owner.
- **FR-TASK-02** My Day shows the selected date's tasks in three groups: **Overdue**, **Today** (sorted by due time, then priority) and **Anytime** (no due time).
- **FR-TASK-03** Recurrence options: none, daily, specific weekdays, monthly on a day, every N days.
- **FR-TASK-04** When a recurring task is completed, or its date passes, the next occurrence is created. Missed occurrences do not pile up: only the latest missed one shows as overdue.
- **FR-TASK-05** A task can have ordered steps (subtasks). A step is **locked** until the previous step is done. Completing the last step completes the parent automatically.
- **FR-TASK-06** Undoing a step also re-opens the parent and locks all later steps.
- **FR-TASK-07** Built-in templates:
  - **Laundry:** Wash → Dry → Fold → Put away
  - **Morning Routine:** Make bed → Water plants → Prepare breakfast
  - **Evening Routine:** Charge devices → Plan tomorrow's outfit → Tidy kitchen
  - **Charge Devices:** single task, daily

  Users can edit the steps after creating a task from a template.
- **FR-TASK-08** Personal tasks are private to their owner. Chores appear in an assignee's My Day but remain chore records (Section 9.3).
- **FR-TASK-09** A date selector allows viewing past and future days.

### 9.3 HomeCare (M2)

- **FR-CHORE-01** A chore has: title, category, frequency (same options as FR-TASK-03), due time (optional), assignee (optional), created by, active flag.
- **FR-CHORE-02** Each due date of a chore generates a **chore occurrence** with status Pending, Done or Missed.
- **FR-CHORE-03** An occurrence not completed by 23:59 local time on its due date becomes **Missed** and appears as overdue for one more day, then remains in history as Missed.
- **FR-CHORE-04** The chore board shows today's and this week's occurrences, filterable by assignee, category and status.
- **FR-CHORE-05** Completing an occurrence records who completed it and when.
- **FR-CHORE-06** Unassigned chores can be completed by anyone in the household.
- **FR-CHORE-07** History shows the last 30 days with completion count per member.
- **FR-CHORE-08** Pausing a chore (active flag off) stops new occurrences.

### 9.4 Smart Pantry (M3)

- **FR-PAN-01** A pantry item has: ingredient (from the catalogue, or a custom name), quantity (decimal ≥ 0), unit, category, expiry date (optional), low-stock threshold, storage location (Fridge/Freezer/Shelf, optional), last updated by.
- **FR-PAN-02** Ingredient catalogue: a seeded list of at least 200 common ingredients, each with a canonical unit, default category and default low-stock threshold.
- **FR-PAN-03** Supported units: g, kg, ml, l, pcs, packet, dozen, tbsp, tsp. Simple conversions within the same dimension (g↔kg, ml↔l, pcs↔dozen) are supported. Conversion across dimensions (e.g. grams to pieces) is **not** supported. **[ASSUMPTION]**
- **FR-PAN-04** Adding an item that already exists with the same expiry date increases its quantity. A different expiry date creates a separate batch.
- **FR-PAN-05** Status rules:
  - **Expiring soon:** expiry ≤ 2 days away
  - **Expired:** expiry < today
  - **Low stock:** total quantity across all batches ≤ threshold
  - **Out of stock:** quantity = 0
- **FR-PAN-06** Items with quantity 0 stay visible as "Out of stock" for 7 days, then are hidden (still in the catalogue).
- **FR-PAN-07** Deductions use the batch with the earliest expiry date first.
- **FR-PAN-08** Every quantity change is recorded in a pantry log (who, what, change, reason: manual, cooked, shopping, expired).
- **FR-PAN-09** Expired items are not deleted automatically. The user is prompted to **Discard** or **Keep**.

### 9.5 What's Cooking? (M4)

- **FR-COOK-01** A recipe has: name, description, cuisine, diet (Vegetarian, Vegan, Eggetarian, Non-vegetarian), meal types (Breakfast, Lunch, Dinner, Snack, multiple allowed), prep time (minutes), difficulty (Easy/Medium/Hard), servings, ingredients (each with quantity, unit, **essential** flag), steps, image (optional), source (System or Custom).
- **FR-COOK-02** The system recipe library is seeded with at least 150 recipes from around the world, in 22 cuisines (ADR 0034). Every one has a photo.
- **FR-COOK-03** **Match score** = (required ingredients available in sufficient quantity ÷ total required ingredients) × 100. Pantry staples (FR-COOK-04) count as available.
- **FR-COOK-04** **Pantry staples:** a household-level list of items treated as always available (default: salt, water, sugar, cooking oil, turmeric, red chilli powder). Users can edit this list.
- **FR-COOK-05** **Ranking** (in order):
  1. Recipes missing any **essential** ingredient rank below all recipes that have every essential ingredient.
  2. Higher match score ranks higher.
  3. Recipes using any pantry item that expires within 2 days rank higher and show an "Uses expiring items" badge.
  4. Shorter prep time ranks higher.
- **FR-COOK-06** Each recipe card shows the match %, prep time, difficulty, diet icon, and the expiring-items badge if applicable.
- **FR-COOK-07** The recipe detail page lists every ingredient as **Available**, **Not enough** (shows have vs need) or **Missing**.
- **FR-COOK-08** **Cook this** flow:
  1. User chooses a date and time (defaults to the meal type's usual time: Breakfast 8:00, Lunch 13:00, Snack 17:00, Dinner 20:00) and servings.
  2. Ingredient quantities scale linearly with servings.
  3. The cross-module rules in Section 9.8 run.
- **FR-COOK-09** A **Meal Plan** view lists planned meals for the next 7 days. Users can cancel a planned meal; cancelling removes its cooking task and removes recipe-sourced shopping items that haven't been bought, after asking the user to confirm.
- **FR-COOK-10** All recipes are shown by default, whatever is in the pantry. The **Only from my pantry** toggle keeps those whose essential ingredients are all in the pantry (ADR 0034).
- **FR-COOK-11** **Find a recipe** (from the Meal plan) shows the household's own recipes first. HOMI can also suggest new recipes with AI, based on the pantry, diet, meal and what the user types. It suggests by itself only when the household has no recipes of its own. An idea is saved only when the user asks (ADR 0032).
- **FR-COOK-12** Every recipe shows its estimated nutrition per serving (calories, protein, carbs, fat, fibre) and its main benefits.
- **FR-COOK-13** A recipe can be adjusted before cooking: servings, spice level, and up to 6 extras (protein or veggies; toppings for sweet dishes). Extras respect the diet of the household. The plan, shopping list and pantry deduction follow the choices.
- **FR-COOK-14** Recipes can be filtered to high protein (at least 20 g per serving).

### 9.6 Shopping List (M5)

- **FR-SHOP-01** One shared list per household. Each item has: name/ingredient, quantity, unit, source (Manual, Low stock, Recipe), linked recipe (optional), added by, bought flag.
- **FR-SHOP-02** Items are grouped by ingredient category.
- **FR-SHOP-03** Adding an ingredient that is already on the list (and not bought) merges the quantities instead of creating a duplicate, keeping all source labels.
- **FR-SHOP-04** **Done shopping** moves bought items to the pantry using the J3 flow, then clears them from the list.
- **FR-SHOP-05** The list can be shared as plain text (copy to clipboard), for example to paste into WhatsApp.

### 9.7 My Wardrobe (M6)

- **FR-WARD-01** A clothing item has: photo (optional), name (optional), category (Top, Bottom, Dress/One-piece, Kurta or kurti set, Outerwear, Shoes, Accessory), type for tops, outerwear and accessories (e.g. Crop top, Blazer, Earrings; ADR 0032), primary colour (from a fixed palette of about 15 colours), occasions (College/Office, Casual, Party, Formal, Ethnic/Festive, Gym), seasons (Summer, Monsoon, Winter, All), last worn date.
- **FR-WARD-02** Photos: JPG, PNG or WEBP up to 5 MB, resized on upload.
- **FR-WARD-03** The wardrobe is a grid with filters by category, type, colour and occasion.
- **FR-WARD-04** **Outfit rules:**
  - A valid outfit is either **(Top + Bottom + Footwear)** or **(Dress/One-piece or Kurta set + Footwear)**, plus Outerwear and up to 3 different kinds of Accessory if available and suitable.
  - Every item must match the selected occasion.
  - Items must match the selected season or weather, if given.
  - Items worn in the last 3 days are excluded.
  - Colour compatibility uses a fixed compatibility table (e.g. neutrals go with everything; certain colour pairs are disallowed).
  - Combinations are ranked by colour compatibility, then by how long ago the items were last worn (longest first).
- **FR-WARD-05** Up to 3 suggestions are shown, with **Shuffle** to see more.
- **FR-WARD-06** **Wear today** logs the outfit and updates each item's last-worn date.
- **FR-WARD-07** If the wardrobe doesn't have enough items for a valid outfit, the screen shows which categories are missing.
- **FR-WARD-08** (ADR 0032) To add clothes, the user gives photos, the category and, where there is one, the type. HOMI works out the other tags, marks guesses for review, and lets the user correct them.
- **FR-WARD-09** (ADR 0032) The user can describe what they need in their own words. HOMI offers up to 3 options graded on the occasion and the weather, with pros and cons, and says what is worth adding to the wardrobe. Nothing is offered until the user asks. The occasion ranks first, then the weather; freshness and colours only decide between equals. Each option lists the layers and accessories that can be added to it. If fewer than 3 outfits follow FR-WARD-04, it may use recently worn clothes, or one piece from a related occasion, which it names.
- **FR-WARD-10** (ADR 0032) For a trip, HOMI plans an outfit for each day from the destination's weather and a packing list that shows how full the bag is. The user can swap single pieces, leave pieces at home, and mark the suitcase as packed, which keeps the outfits as they are.

### 9.8 HOMI Intelligence Engine (M7)

The engine is **rule-based and event-driven**. Modules publish events; rules listen and act. Each rule can be toggled on or off by the Owner (US-75). Every automatic action is shown to the user (toast or notification) with an **Undo** option.

#### 9.8.1 Events

| Event | Published when |
|---|---|
| PantryItemChanged | Pantry quantity or expiry changes |
| PantryItemLowStock | Item crosses below its threshold, or the last of an already low item is used |
| PantryItemExpiringSoon | Daily check finds an item expiring within 2 days |
| RecipeScheduled | User completes "Cook this" |
| MealCookedConfirmed | User confirms cooking |
| TaskCompleted | A task or step is marked done |
| TaskOverdue | A task's due time passes without completion |
| ChoreOccurrenceDue | A chore occurrence becomes due today |
| ChoreMissed | A chore occurrence becomes Missed |
| ShoppingCompleted | User taps Done shopping |
| OutfitSelected | User taps Wear today |

#### 9.8.2 Rules

| ID | Trigger | Action | Needs confirmation? |
|---|---|---|---|
| R1 | PantryItemLowStock | Add item to shopping list (source: Low stock) if not already there | No (undo available) |
| R2 | RecipeScheduled | Add missing or insufficient ingredients to shopping list (source: Recipe) | No (undo available) |
| R3 | RecipeScheduled | Create a "Cook [recipe]" task at the chosen time with a 30-minute reminder | No |
| R4 | Cooking task completed | Ask "Update pantry?" showing editable deductions | **Yes** |
| R5 | MealCookedConfirmed | Deduct ingredients (FR-PAN-07); this may then trigger R1 | Covered by R4 |
| R6 | PantryItemExpiringSoon | Notify the household and highlight recipes that use the item | No |
| R7 | TaskCompleted (a step with a next step) | Suggest a reminder for the next step (Laundry: Dry in 60 min; others: none) | **Yes** (suggestion) |
| R8 | TaskOverdue | Offer the reschedule options from J8 | **Yes** |
| R9 | ShoppingCompleted | Add bought items to the pantry | **Yes** (J3 confirmation screen) |
| R10 | OutfitSelected | Offer to create an "Iron outfit" task the evening before | **Yes** (P2) |
| R11 | ChoreMissed | Notify the assignee and Owner; offer to reschedule | **Yes** |

**FR-INT-01** Rules must be idempotent: running the same event twice must not create duplicate tasks or shopping items.

**FR-INT-02** Each rule execution is logged (event, rule, result, time) for debugging and the demo.

**FR-INT-03 "What's Next?"** returns up to 3 actions for the current user, chosen in this priority order:

1. Overdue tasks or chores assigned to the user (High priority first)
2. An unlocked next step of an in-progress task (e.g. "Move laundry to dryer")
3. Tasks or chores due within the next 60 minutes
4. Pantry items expiring today, paired with one recipe suggestion
5. Low-stock items, if the shopping list has 5 or more unbought items ("Time for a grocery run")
6. If nothing applies: "You're all caught up"

Each item shows a one-line reason (e.g. "Due in 40 min").

**FR-INT-04 Morning Briefing** is generated once per user per day at the user's briefing time (default 07:30) and contains:

- count and list of today's tasks and chores
- items expiring within 2 days
- count of low-stock items
- one top recipe suggestion for the next meal
- one outfit suggestion (if the wardrobe has enough items)
- yesterday's missed chores (if any)

The dashboard shows it until midnight. A push notification is sent if enabled.

**FR-INT-05 Smart rescheduling ("Later today")** picks the next 30-minute slot after now that has no task with a due time in My Day. If no slot exists before 22:00, the button reads "Tomorrow" instead.

### 9.9 Notifications (M8)

- **FR-NOT-01** Notification types:
  - Task reminder
  - Chore due
  - Chore missed
  - Expiry alert
  - Low stock
  - Cooking reminder
  - Morning briefing
  - Household (member joined or removed)
- **FR-NOT-02** All notifications are stored in the in-app notification centre for 30 days.
- **FR-NOT-03** Push notifications are sent if the user has granted browser permission and the type is enabled.
- **FR-NOT-04** Tapping a notification opens the related screen and item.
- **FR-NOT-05** The background scheduler checks for due reminders at least every minute. Reminders must be sent within 2 minutes of their scheduled time.
- **FR-NOT-06** No duplicate notification is sent for the same item and type within the same reminder window.
- **FR-NOT-07** Daily checks (expiry, missed chores, recurring generation) run at 00:05 household local time.

### 9.10 Smart Home: Simulated (M9)

**[DECISION NEEDED: D1]** Include in the MVP or move to Later.

- **FR-DEV-01** A virtual device has: name, type (Light, Plug, Fan, AC, Robot Vacuum, Washing Machine), room, state (On/Off) and last changed time.
- **FR-DEV-02** Users can toggle state; every change is logged with the user.
- **FR-DEV-03** Users can create simple schedules: device, action (On/Off), time, days of the week.
- **FR-DEV-04** The UI clearly labels devices as **Simulated**. No real hardware is controlled.
- **FR-DEV-05** Optional link: when a Laundry "Wash" step is started, offer to turn on the virtual washing machine.

---

## 10. Pages and Screens

**[ASSUMPTION]** HOMI is a responsive web app. It is designed mobile-first (360 px width and up) and also works on desktop. On mobile, navigation is a bottom tab bar; on desktop, a sidebar.

### 10.1 Navigation

The primary tabs are **Home**, **My Day**, **Kitchen**, **HomeCare** and **More**.

- **Kitchen** contains Pantry, What's Cooking?, Shopping List and Meal Plan.
- **More** contains Wardrobe, Smart Home, Notifications, Household and Settings.

### 10.2 Screen List

| # | Screen | Route (suggested) | Purpose | Key elements | Access |
|---|---|---|---|---|---|
| S1 | Landing | `/` | Explain HOMI and convert visitors | Tagline, 3 feature highlights, Sign up and Log in buttons | Public |
| S2 | Sign up | `/signup` | Create account | Name, email, password, password rules | Public |
| S3 | Log in | `/login` | Authenticate | Email, password, Forgot password link (D3) | Public |
| S4 | Household setup | `/onboarding/household` | Create or join a household | Two options: Create (name) or Join (6-char code) | Logged in, no household |
| S5 | Quick start | `/onboarding/start` | Optional first data | Add pantry items, add a chore, upload clothing; Skip | New users |
| S6 | Home Dashboard | `/home` | Daily overview | Greeting, **What's Next?** button, Morning Briefing card, today's task count, expiring items, low stock, suggested meal, suggested outfit | Members |
| S7 | What's Next? panel | Modal on S6 | Top 3 actions | Action cards with reason and quick-complete | Members |
| S8 | My Day | `/day` | Tasks for a date | Date selector; Overdue, Today and Anytime groups; add task button | Members |
| S9 | Task form | Modal | Create or edit a task | Title, notes, date, time, priority, reminder, recurrence, steps, template picker | Members |
| S10 | Task detail | `/day/task/:id` | View steps and progress | Steps with lock icons, complete buttons, edit, delete | Task owner |
| S11 | HomeCare board | `/homecare` | Household chores | Today / This week tabs, filters, chore cards with assignee avatar | Members |
| S12 | Chore form | Modal | Create or edit a chore | Title, category, frequency, time, assignee | Members |
| S13 | Chore history | `/homecare/history` | Accountability | 30-day list and per-member counts | Members |
| S14 | Pantry | `/kitchen/pantry` | Inventory | Search, filter chips (Expiring, Low stock, category, location), item rows with +/- controls | Members |
| S15 | Pantry item form | Modal | Add or edit an item | Ingredient autocomplete, quantity, unit, expiry, threshold, location | Members |
| S16 | What's Cooking? | `/kitchen/recipes` | Discover meals | Filter bar, ranked recipe cards with match %, nutrition and badges, Only from my pantry toggle | Members |
| S17 | Recipe detail | `/kitchen/recipes/:id` | Decide and plan | Image, meta, nutrition, customisation, ingredient availability list, steps, **Cook this** button, favourite | Members |
| S18 | Cook this sheet | Modal | Schedule the meal | Date, time, servings, summary of what HOMI will do | Members |
| S19 | Cooked confirmation | Modal | Confirm pantry deduction | Editable deduction list, Confirm and Skip buttons | Members |
| S20 | Meal Plan | `/kitchen/meals` | Next 7 days of meals | Day list with planned meals, cancel | Members |
| S20a | Find a Recipe | `/kitchen/recipes/find` | Choose what to cook next | Own recipes, AI ideas (FR-COOK-11), recipe book matches | Members |
| S21 | Custom recipe form | `/kitchen/recipes/new` | Add own recipe | All FR-COOK-01 fields | Members |
| S22 | Shopping List | `/kitchen/shopping` | Buy groceries | Grouped items with source labels, add input, tick boxes, Done shopping, Copy as text | Members |
| S23 | Restock confirmation | Modal | Add bought items to pantry | Item rows with quantity and expiry inputs | Members |
| S24 | Wardrobe | `/wardrobe` | Clothing grid | Filters, upload button, item cards | Members (own only) |
| S25 | Add or edit clothing | Modal | Upload photos | Add: photos, category and type. Edit: every tag | Members |
| S26 | Outfit options | `/wardrobe/outfits` | Get dressed | Request box, occasion, wishes, day, colour, forecast, 3 options with pros and cons, what to add, Wear today, Save | Members |
| S27 | Saved outfits | `/wardrobe/saved` | Reuse outfits | List of saved outfits | Members |
| S28 | Smart Home | `/devices` | Virtual devices | Devices grouped by room, toggles, "Simulated" label, add device | Members (D1) |
| S29 | Device detail | `/devices/:id` | Schedules and log | Schedules list, state log | Members |
| S30 | Notifications | `/notifications` | Notification centre | List, unread markers, Mark all read | Members |
| S31 | Household | `/household` | Manage household | Name, members list with roles, invite code (copy and regenerate), remove member, leave or delete household | Owner sees all; Member sees list and Leave |
| S32 | Settings | `/settings` | Personal preferences | Profile, password change, dietary preference, cuisines, briefing time, notification toggles, pantry staples (Owner), automation rule toggles (Owner) | Members |
| S33 | 404 / Not found | `*` | Handle bad routes | Message, back home link | All |
| S34 | Travel | `/wardrobe/travel` | Trips | List of trips, Plan a trip | Members (own only) |
| S35 | Trip | `/wardrobe/travel/:id` | Pack for a trip | Outfit per day, bag space, packing list | Members (own only) |

---

## 11. Data Requirements

These are logical data entities, not a final schema. The development team designs the physical schema from this.

### 11.1 Entities

| Entity | Key attributes | Relationships | Owned by |
|---|---|---|---|
| **User** | id, name, email, password hash, avatar colour, dietary preference, preferred cuisines, briefing time, notification settings, created at | belongs to one Household | — |
| **Household** | id, name, invite code, timezone, pantry staples, rule settings, created at | has many Users | — |
| **HouseholdMember** | user, household, role (Owner/Member), joined at | links User and Household | Household |
| **Task** | id, owner, title, notes, due date, due time, priority, status, reminder offset, recurrence rule, parent task, step order, source (Manual, Template, Recipe, Rule), linked meal plan, completed at | parent/child self-relation | User |
| **Chore** | id, household, title, category, recurrence rule, due time, assignee, created by, active | has many ChoreOccurrences | Household |
| **ChoreOccurrence** | id, chore, due date, status (Pending/Done/Missed), completed by, completed at | belongs to Chore | Household |
| **Ingredient** (catalogue) | id, name, aliases, category, canonical unit, default threshold, is system | used by PantryItem, RecipeIngredient, ShoppingItem | System + Household (custom) |
| **PantryItem** | id, household, ingredient, quantity, unit, expiry date, threshold, location, updated by, updated at | belongs to Household | Household |
| **PantryLog** | id, pantry item, change amount, reason, user, timestamp | belongs to PantryItem | Household |
| **Recipe** | id, name, description, cuisine, diet, meal types, prep time, difficulty, servings, steps, image URL, source, created by, household (custom only) | has many RecipeIngredients | System or Household |
| **RecipeIngredient** | recipe, ingredient, quantity, unit, is essential | links Recipe and Ingredient | — |
| **FavouriteRecipe** | user, recipe | — | User |
| **MealPlan** | id, household, recipe, date, time, servings, spice level, extras, status (Planned/Cooked/Cancelled), created by | links Recipe and the cooking Task | Household |
| **ShoppingItem** | id, household, ingredient or free-text name, quantity, unit, sources, linked meal plans, added by, bought, bought at | belongs to Household | Household |
| **ClothingItem** | id, owner, photo URL, name, category, colour, occasions, seasons, last worn | belongs to User | User |
| **Outfit** | id, owner, items, occasion, saved flag, worn dates | has many ClothingItems | User |
| **Device** | id, household, name, type, room, state, last changed by, last changed at | has many DeviceSchedules | Household |
| **DeviceSchedule** | id, device, action, time, days of week, active | belongs to Device | Household |
| **Notification** | id, user, type, title, body, link target, read, created at, sent via push | belongs to User | User |
| **PushSubscription** | id, user, device token, browser info, created at | belongs to User | User |
| **RuleExecutionLog** | id, household, event, rule ID, result, details, timestamp | — | Household |

### 11.2 Data Rules

- **DR-01** All timestamps are stored in UTC and displayed in the household timezone.
- **DR-02** Quantities are stored as decimals with up to 3 decimal places.
- **DR-03** Deleting a user removes their personal data (tasks, wardrobe, notifications). Household data they created stays, attributed to "Former member".
- **DR-04** Deleting a household deletes all household data permanently.
- **DR-05** Soft delete is **not** required for the MVP, except chores (paused via the active flag).
- **DR-06** Data retention:
  - Notifications: 30 days
  - Rule execution logs: 30 days
  - Pantry logs: 90 days
  - Completed tasks: 90 days
  - Chore history: 1 year
- **DR-07** Seed data required before the demo:
  - at least 200 catalogue ingredients
  - at least 150 recipes
  - the colour compatibility table
  - task templates
  - one demo household with realistic pantry, chores and wardrobe data
- **DR-08** Clothing photos are stored in object storage; the database stores only URLs.

### 11.3 Data Privacy

- Collect only name, email and the household data the user enters.
- No location tracking. Weather (D4) uses a city the user sets, not GPS.
- Passwords are never logged or returned by any API.
- No data is shared with third parties except the integrations listed in Section 12.

---

## 12. Integrations

| Integration | Purpose | MVP? | Notes |
|---|---|---|---|
| **Firebase Cloud Messaging (FCM)** | Web push notifications | ✅ Yes (P1) | Free tier. In-app notifications work even without it. |
| **Cloudinary** (or similar image storage) | Store and resize clothing photos | ✅ Yes | Free tier is enough. **[DECISION NEEDED: D5]** |
| **Weather API** (e.g. Open-Meteo, no API key) | Weather-aware outfits and trips | Optional | ADR 0032 |
| **Email service** (e.g. SMTP or a transactional email provider) | Password reset | Optional | Decided: included (D3, ADR 0012) |
| **AI / LLM API** | Natural-language pantry input | ❌ Later | **[DECISION NEEDED: D7]**. Must never be required for a core flow. |
| **Amazon Alexa Skills Kit** | Voice access to HOMI | ❌ On hold | The backend should expose clean endpoints for today's tasks, What's Next? and pantry status so a skill can be added later. |
| **Google Home** | Voice / device integration | ❌ Out | Depends on the voice decision. |
| **Real smart devices** | Appliance control | ❌ Out | Simulated only (M9). |

**Integration failure rules:**

- **INT-01** If FCM fails, the notification is still saved in the in-app centre.
- **INT-02** If image upload fails, the clothing item can be saved without a photo and the user is told why.
- **INT-03** If the weather API fails, the outfit screen falls back to a manual season selector with a small notice.
- **INT-04** No integration failure may block login, tasks, pantry, recipes or the shopping list.

---

## 13. Loading, Empty and Error States

### 13.1 Global Patterns

| State | Pattern |
|---|---|
| **Initial page load** | Skeleton placeholders shaped like the content (cards and list rows). No full-screen spinners after the first app load. |
| **Action in progress** | The button shows a spinner and is disabled to prevent double submission. |
| **Optimistic updates** | Task and chore completion, pantry +/- and shopping ticks update instantly and roll back with an error toast if the server rejects the change. |
| **Success feedback** | A short toast (3 s). Automatic rule actions include **Undo** (8 s). |
| **Validation error** | Inline message under the field; the form is not submitted; focus moves to the first invalid field. |
| **Network offline** | A persistent banner: "You're offline. Changes won't be saved." Write actions are disabled. |
| **Server error (5xx)** | Toast: "Something went wrong. Please try again." with a Retry button where applicable. |
| **Session expired (401)** | Redirect to login with the message "Your session expired. Please log in again." Return to the original page after login. |
| **Forbidden (403)** | "You don't have permission to do this." No data is shown. |
| **Not found (404)** | "This item no longer exists." with a link back to the list (e.g. a deleted task opened from a notification). |
| **Slow response (> 3 s)** | The skeleton stays, and a "Still loading…" text appears. |

### 13.2 Empty States (per screen)

Every empty state has a friendly line and one primary action.

| Screen | Empty-state message | Primary action |
|---|---|---|
| Home Dashboard (new user) | "Welcome to HOMI! Let's set up your home." | Open Quick start |
| What's Next? | "You're all caught up" | — |
| My Day | "Nothing planned for this day." | Add task / Use a template |
| HomeCare | "No chores yet. Share the load!" | Add chore |
| Chore history | "No completed chores in the last 30 days." | — |
| Pantry | "Your pantry is empty. Add what's in your kitchen to get recipe ideas." | Add item |
| Pantry (filtered) | "No items match these filters." | Clear filters |
| What's Cooking? (empty pantry) | "Add pantry items to see what you can cook." | Go to Pantry, or Browse all recipes |
| What's Cooking? (Only from my pantry, no match) | Says that the pantry doesn't cover a recipe yet | Show all recipes |
| What's Cooking? (filtered) | "No recipes match these filters." | Clear filters |
| Meal Plan | "No meals planned this week." | Find a recipe |
| Shopping List | "Your shopping list is empty." | Add item |
| Wardrobe | "Your wardrobe is empty. Add your first clothing item." | Upload item |
| Outfit suggestions (not enough items) | "Add at least one [missing categories] for [occasion] to get outfit ideas." | Upload item |
| Smart Home | "No devices yet. Add a virtual device to try automation." | Add device |
| Notifications | "No notifications yet." | — |
| Household (Owner, alone) | "It's just you for now. Invite your family or flatmates." | Copy invite code |

### 13.3 Feature-Specific Error States

| Situation | Behaviour |
|---|---|
| Sign up with an existing email | Inline: "An account with this email already exists." with a Log in link |
| Wrong login credentials | "Incorrect email or password." (never say which one is wrong) |
| Account locked (FR-ACC-05) | "Too many attempts. Try again in 15 minutes." |
| Invalid invite code | "This code isn't valid. Check with your household owner." |
| Completing a locked step | Button disabled; tooltip: "Finish '[previous step]' first." |
| Deducting more than available stock | Allowed down to 0; the user is warned: "You only had 150 g. Pantry set to 0." |
| Unit mismatch (recipe vs pantry, no conversion) | Ingredient shown as "Check quantity" (counts as available for the score); a deduction prompt asks for a manual amount |
| Photo too large or wrong type | "Photos must be JPG, PNG or WEBP under 5 MB." |
| Photo upload service down | "Couldn't upload the photo. You can save the item without one and add it later." |
| Push permission denied | Settings shows: "Push notifications are blocked in your browser. You'll still see them in HOMI." |
| Deleting something with dependents (e.g. a recipe in an upcoming meal plan) | Confirmation dialog explaining the impact |
| Concurrent edit (two members change the same pantry item) | Last write wins; the other user's screen refreshes on next load. **[ASSUMPTION]** acceptable for the MVP. |

---

## 14. Decisions Requiring Approval

| ID | Decision | Options | Recommendation | Impact if not decided |
|---|---|---|---|---|
| **D1** | Include **Smart Home (simulated)** in the MVP? | A) MVP as P1 · B) Move to Later | **A**: cheap to build and good for the demo, but it is the first item to cut if behind schedule | Blocks M9 and the S28–S29 screens |
| **D2** | Add a **Child** role? | A) No · B) Yes, restricted to own tasks and chores | **A** | Affects the permission model |
| **D3** | **Password reset** by email in the MVP? | A) Yes, via an email service · B) No; the Owner can't reset either, users re-register | **A** if an email provider is quick to set up; otherwise B, and state it as a known limitation | Blocks US-06 and the forgot-password link |
| **D4** | **Weather-aware outfits** | A) Live weather API by user-set city · B) Manual weather/season selector only | **A**, ADR 0032 (proposed) | Affects US-64 and the integrations |
| **D5** | **Image storage** provider | A) Cloudinary free tier · B) Local server storage · C) Other object storage | **A** | Blocks wardrobe uploads |
| **D6** | **Platform** | A) Responsive web app only · B) Web app + installable PWA · C) Native mobile | **B**: PWA adds little effort and improves push notifications on Android. **Decided: B (ADR 0021)** | — |
| **D7** | **Natural-language pantry input** timing and AI provider | A) Later (post-MVP) · B) MVP stretch goal | **A**. **AI recipe ideas decided in ADR 0032**; pantry input still open | Affects scope and cost |
| **D8** | **Recipe data source** | A) Team writes and seeds the recipes manually · B) Import from a free public recipe dataset (check its licence) | **A** (world cuisines, ADR 0034): full control over units and the essential flags | Blocks M4 testing |
| **D9** | **Personal task visibility** | A) Private to owner (current spec) · B) Visible to the household | **A** | Affects the permission matrix |
| **D10** | **Deployment target** for the demo | A) A free-tier cloud host · B) A college server · C) Local demo only | **A**, so evaluators and recruiters can access a live link | Affects the DevOps plan |
| **D11** | **App name "HOMI"** | Confirm, or choose an alternative | Confirm for the project, after a basic name/trademark search | Branding only |

---

## 15. Assumptions

| ID | Assumption |
|---|---|
| A1 | Users are in India; defaults are Asia/Kolkata, metric units, Indian-heavy recipes and English. |
| A2 | One user belongs to exactly one household. |
| A3 | A household has at most 10 members. |
| A4 | Users enter pantry data manually; no barcode or receipt scanning. |
| A5 | "Expiring soon" means within 2 days. |
| A6 | Recently worn clothes are excluded for 3 days. |
| A7 | A recipe with at least 20 g of protein per serving counts as high protein (ADR 0034). |
| A8 | Unit conversion only works within the same dimension (weight, volume, count). |
| A9 | Last-write-wins is acceptable for concurrent edits. |
| A10 | Real-time sync between members (e.g. live updates without refreshing) is not required; data refreshes on navigation and pull-to-refresh. |
| A11 | The team has 4 developers and roughly 10–11 weeks, so scope is fixed to Section 5.1. |
| A12 | The supported browsers are the latest two versions of Chrome, Edge, Firefox and Safari (desktop and mobile). |

---

## 16. Non-Functional Requirements

### 16.1 Performance

- **NFR-PERF-01** 95% of API requests return in under 500 ms under the target load (NFR-SCALE-01).
- **NFR-PERF-02** Recipe ranking for a household returns in under 1 second with 500 recipes and 200 pantry items.
- **NFR-PERF-03** The first meaningful screen loads in under 3 seconds on a mid-range Android phone over 4G.
- **NFR-PERF-04** Lists longer than 50 items are paginated or virtualised.
- **NFR-PERF-05** Uploaded images are resized and served at display size (thumbnails no larger than about 100 KB).

### 16.2 Security

- **NFR-SEC-01** All traffic uses HTTPS in deployed environments.
- **NFR-SEC-02** Passwords are hashed with a modern adaptive algorithm such as bcrypt.
- **NFR-SEC-03** Every API endpoint except sign up, log in and password reset requires authentication.
- **NFR-SEC-04** Household and ownership checks run on the server for every request (FR-HH-05). Client-side checks are only for UI.
- **NFR-SEC-05** All input is validated on the server, and queries are parameterised.
- **NFR-SEC-06** Secrets (database password, token signing key, API keys) live in environment variables and are never committed to the repository.
- **NFR-SEC-07** Error responses never expose stack traces or internal details.
- **NFR-SEC-08** Uploads are checked by file type and size on the server.

### 16.3 Reliability

- **NFR-REL-01** Scheduled jobs must not send duplicate reminders if they run twice or the server restarts.
- **NFR-REL-02** Rule actions that change several modules (e.g. "Cook this") succeed or fail together; there is no half-completed state.
- **NFR-REL-03** The database is backed up daily in the deployed environment.
- **NFR-REL-04** Target uptime is 99% during the evaluation and demo period. **[ASSUMPTION]**

### 16.4 Usability and Accessibility

- **NFR-UX-01** Core actions (add task, add pantry item, complete chore) take no more than 3 taps from the relevant screen.
- **NFR-UX-02** Text meets WCAG 2.1 AA colour contrast.
- **NFR-UX-03** All interactive elements are keyboard accessible and have accessible labels.
- **NFR-UX-04** Touch targets are at least 44 × 44 px.
- **NFR-UX-05** Status is never shown by colour alone; icons or text accompany colour.
- **NFR-UX-06** Destructive actions require confirmation.

### 16.5 Scalability

- **NFR-SCALE-01** Target load for the MVP: 500 registered users, 50 concurrent users. No horizontal scaling is required.
- **NFR-SCALE-02** The backend is a **modular monolith**: one deployable application with clear module boundaries (accounts, tasks, homecare, pantry, recipes, shopping, wardrobe, devices, intelligence, notifications). Modules communicate through events and service interfaces, never through another module's database tables.

### 16.6 Maintainability and Quality

- **NFR-MAIN-01** Backend business logic (services and rules) has at least 60% unit test coverage. The recipe ranking, outfit rules and every rule R1–R11 have dedicated tests.
- **NFR-MAIN-02** The API is documented with OpenAPI/Swagger and kept current.
- **NFR-MAIN-03** Schema changes are made only through versioned migrations.
- **NFR-MAIN-04** Every pull request needs one review from a teammate in another role.
- **NFR-MAIN-05** Logs are structured and include a request ID; personal data and passwords are never logged.

### 16.7 Compatibility

- **NFR-COMP-01** Works on screens 360 px wide and up.
- **NFR-COMP-02** Works on the browsers in A12.

---

## 17. Technical Constraints

These are fixed by the team and are not open for the coding agent to change.

| Layer | Choice |
|---|---|
| Backend language | Java 21 |
| Backend framework | Spring Boot (Spring Security, Spring Data JPA, Spring Scheduler, Spring application events) |
| Architecture | Modular monolith (NFR-SCALE-02). **No microservices.** |
| Database | PostgreSQL |
| Migrations | Flyway |
| Authentication | Token-based (JWT) |
| Frontend | React (responsive, mobile-first) |
| Push notifications | Firebase Cloud Messaging |
| Image storage | Per D5 |
| Containerisation | Docker / Docker Compose for local development and deployment |
| API style | REST + JSON, documented with OpenAPI |

**Constraint:** No AI or LLM API may be required by any MVP flow. AI recipe ideas (FR-COOK-11, ADR 0032) are optional.

---

## 18. Success Criteria

### 18.1 MVP Completion (Definition of Done)

The MVP is complete when **all** of these are true:

1. All **P0** user stories pass their acceptance criteria.
2. Journeys **J1–J8** can be completed end-to-end on a deployed build without developer help.
3. Rules **R1–R9 and R11** work and are covered by automated tests.
4. Two users in the same household see the same shared data, and a user in another household cannot access it (verified by tests).
5. Every screen in Section 10 has its loading, empty and error states from Section 13.
6. Seed data (DR-07) is loaded, and the demo household is ready.
7. There are no open critical or high-severity bugs.
8. API documentation is published, and the README explains how to run the project locally.

### 18.2 Product Success Metrics

These are measured after launch with test users, for example 20+ classmates or families over 2 weeks.

| Metric | Target |
|---|---|
| Onboarding completion (sign up → dashboard) | ≥ 80% |
| Time to first useful recipe suggestion (new user) | ≤ 5 minutes |
| Users who add ≥ 10 pantry items in their first week | ≥ 50% |
| Recipe suggestions that lead to "Cook this" | ≥ 15% of recipe detail views |
| Weekly active users after 2 weeks | ≥ 40% of sign-ups |
| Chore completion rate in active multi-member households | ≥ 70% |
| Users reporting HOMI helped reduce food waste or forgotten tasks (survey) | ≥ 60% |
| Average user rating in survey | ≥ 4 / 5 |

### 18.3 Technical Success Metrics

| Metric | Target |
|---|---|
| API p95 latency | < 500 ms |
| Reminder delivery delay | < 2 minutes |
| Duplicate reminders or shopping items from rules | 0 in testing |
| Backend service test coverage | ≥ 60% |
| Cross-household data leaks in tests | 0 |

---

## 19. Glossary

| Term | Meaning |
|---|---|
| **Household** | A group of users sharing pantry, chores, shopping list and devices |
| **Task** | A personal to-do item owned by one user |
| **Step** | An ordered subtask of a task; locked until the previous step is done |
| **Chore** | A recurring household responsibility that can be assigned to a member |
| **Chore occurrence** | One dated instance of a recurring chore |
| **Pantry staple** | An ingredient treated as always available for recipe matching |
| **Essential ingredient** | A recipe ingredient without which the recipe can't reasonably be made |
| **Match score** | Percentage of a recipe's required ingredients available in sufficient quantity |
| **Rule** | A deterministic "when X happens, do Y" behaviour of the Intelligence Engine |
| **What's Next?** | Feature that returns the top 3 actions for the user right now |
| **Morning Briefing** | Daily summary generated at the user's chosen time |
| **Simulated device** | A virtual appliance whose state exists only in HOMI |

---

*End of PRD v1.0*
