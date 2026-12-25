# HOMI — Design System & UX Specification

**Product:** HOMI — Smart Personal Household Assistant
**Document status:** Draft v1.0, awaiting approval
**Last updated:** 10 December 2026
**Depends on:** `PRD.md` v1.0, the product source of truth. Screen IDs (S1–S33), requirement IDs (FR-…, NFR-…) and decision IDs (D1–D11) refer to that document.

> This file is the single source of truth for how HOMI looks and behaves. Build new UI from the tokens and components defined here. If a screen needs something this document does not cover, add a reusable rule here first; never style a one-off. Items marked **[DESIGN DECISION NEEDED]** require approval, and are collected in [Section 16](#16-design-decisions-requiring-approval).

---

## Table of Contents

1. [Visual Direction](#1-visual-direction)
2. [Design Principles](#2-design-principles)
3. [Color](#3-color)
4. [Typography](#4-typography)
5. [Spacing, Layout and Shape](#5-spacing-layout-and-shape)
6. [Iconography and Imagery](#6-iconography-and-imagery)
7. [Components](#7-components)
8. [Navigation](#8-navigation)
9. [Forms](#9-forms)
10. [Loading, Empty and Error States](#10-loading-empty-and-error-states)
11. [Interactions and Motion](#11-interactions-and-motion)
12. [Responsive Behavior](#12-responsive-behavior)
13. [Accessibility](#13-accessibility)
14. [Content and Microcopy](#14-content-and-microcopy)
15. [Page-Level Layout Guidance](#15-page-level-layout-guidance)
16. [Design Decisions Requiring Approval](#16-design-decisions-requiring-approval)
17. [Review Checklist](#17-review-checklist)

---

## 1. Visual Direction

### 1.1 Concept: "A well-kept kitchen notebook"

HOMI should feel like the notebook an organised person keeps on the kitchen counter: warm paper, clear handwriting-level hierarchy, a few confident colours, and lists that are pleasant to tick off.

It is a **utility used several times a day**, not a marketing site. The interface should feel calm, practical and domestic, closer to a good Indian kitchen shelf (labelled jars, things in their place) than a tech dashboard.

### 1.2 What HOMI looks like

| Attribute | HOMI is | HOMI is not |
|---|---|---|
| Surface | Warm off-white paper, white cards with hairline borders | Cold grey dashboards, glassmorphism, frosted blur |
| Colour | One deep green brand colour; turmeric and chilli used only to mean something | Purple/blue gradients, rainbow module colours, neon |
| Depth | Flat, separated by borders and spacing; shadows only on floating layers | Heavy drop shadows on every card |
| Type | A soft serif for page titles only; a clean sans for everything else | Oversized hero type inside the app; all-caps headings |
| Density | Comfortable lists optimised for scanning and ticking | Sparse "bento" grids with large empty tiles |
| Personality | Plain, warm wording ("Running low", "You're all caught up") | Chatty AI tone, sparkles ✨, robots, "magic" language |
| Data | Real quantities, times and names shown directly | Decorative charts, vanity statistics |

### 1.3 Anti-patterns (do not use)

- Gradient backgrounds, gradient buttons or gradient text
- Sparkle or "AI magic" icons to mark intelligent features (use the **HOMI tag**, Section 7.13)
- Stock illustrations of smiling people, 3D blobs or isometric houses
- Cards inside cards inside cards
- Coloured shadows or glows
- Emoji as UI icons
- Centred body text in app screens
- Hover-only actions on touch screens
- Big numeric KPI tiles that do not lead to an action

---

## 2. Design Principles

Every design decision should be checkable against these principles, in priority order.

1. **Next action first.** Every screen answers "What can I do here right now?" The primary action is always visible without scrolling on mobile.
2. **Tick in one tap.** Completing a task, chore, shopping item or pantry adjustment is a single tap on a large target, with instant feedback and undo.
3. **Show the connection.** When one action changes another module (e.g. "Cook this" adds shopping items), say so plainly, show what changed and offer Undo. Users must never wonder where something came from.
4. **Colour means status, never decoration.** Turmeric means *attention soon*; chilli means *problem or destructive*; green means *done or primary*. If colour does not carry meaning, use ink.
5. **Same thing, same look.** A quantity, a due time, a member avatar or a status pill looks identical on every screen.
6. **Forgiving by default.** Prefer Undo over confirmation dialogs. Use confirmation only for permanent, destructive or multi-item changes (PRD NFR-UX-06).
7. **Calm, not empty.** Empty states teach the next step in one line; they are never blank and never cute for the sake of it.

---

## 3. Color

All colour combinations below have been checked against WCAG 2.1 contrast ratios. Ratios are listed so they are not broken by later edits.

### 3.1 Neutral palette

| Token | Hex | Use |
|---|---|---|
| `color.bg.canvas` | `#FAF7F2` | App background ("paper") |
| `color.bg.surface` | `#FFFFFF` | Cards, sheets, inputs, list containers |
| `color.bg.sunken` | `#F2EDE5` | Filter bars, segmented controls, read-only fields, skeletons, sidebar |
| `color.border.subtle` | `#E6DFD4` | Card borders, dividers between list rows (decorative only) |
| `color.border.strong` | `#8C8478` | Input borders, checkbox outlines, any border that identifies a control (3.46:1 on canvas, meets 3:1 for UI components) |
| `color.text.primary` | `#1F1B16` | Body text, headings (16.0:1 on canvas) |
| `color.text.secondary` | `#5C554C` | Supporting text, labels, metadata (6.9:1 on canvas) |
| `color.text.muted` | `#6F665B` | Placeholders, timestamps, disabled-but-readable text (5.3:1 on canvas, 4.8:1 on sunken) |
| `color.text.inverse` | `#FFFFFF` | Text on primary or dark fills |
| `color.overlay` | `#1F1B16` at 40% opacity | Behind modals and sheets |

### 3.2 Brand

| Token | Hex | Use |
|---|---|---|
| `color.primary` | `#2E6A4F` ("Curry leaf") | Primary buttons, active navigation, links, selected states, checkmarks, focus ring (6.4:1 on white; white text on it 6.4:1) |
| `color.primary.hover` | `#245840` | Hover and pressed state of primary |
| `color.primary.soft` | `#E6F0EA` | Selected chip background, active nav item background, completed-row tint (primary text on it 5.5:1) |

The primary green is the **only** brand colour. It must not be used for decoration (illustrations, backgrounds of large areas, borders of non-interactive cards).

### 3.3 Semantic status colours

Each status has a **strong** colour (text, icons, borders) and a **soft** colour (backgrounds). Text on a soft background always uses the matching strong colour or `color.text.primary`.

| Status | Strong | Soft | Means in HOMI | Examples |
|---|---|---|---|---|
| **Success** | `#2E6A4F` | `#E6F0EA` | Done, available, saved | Task done, ingredient available, "Pantry updated" |
| **Attention** ("Turmeric") | `#8A5A00` (text) / `#E0A526` (fills and icons only) | `#FBF0D9` | Needs attention soon | Expiring soon, low stock, due within 60 min, "Uses expiring items" badge |
| **Danger** ("Chilli") | `#B3261E` | `#FBE9E7` | Problem, overdue, destructive | Overdue, expired, missing essential ingredient, delete actions, form errors |
| **Info** ("Indigo") | `#3B5BA9` | `#E9EEF8` | Neutral system information | Simulated device notice, offline banner, tips |

Rules:

- `#E0A526` (turmeric fill) is never used for text. Text on a turmeric fill uses `color.text.primary` (7.8:1).
- A status colour is **always** paired with an icon or text label (Section 13).
- Never use two different status colours on the same element.

### 3.4 Domain status mapping

These mappings are fixed. Every module uses them the same way.

| Domain state | Colour | Icon | Label |
|---|---|---|---|
| Task / chore pending | Ink | Empty checkbox | — |
| Task / chore done | Success | Filled checkbox with check | "Done" (screen-reader only on rows) |
| Due within 60 min | Attention | Clock | "Due in 40 min" |
| Overdue / missed | Danger | Alert circle | "Overdue" / "Missed" |
| Step locked | Muted | Lock | "Finish 'Wash' first" |
| Pantry: expiring soon | Attention | Hourglass | "Expires in 2 days" / "Expires today" |
| Pantry: expired | Danger | Alert circle | "Expired" |
| Pantry: low stock | Attention | Arrow down | "Running low" |
| Pantry: out of stock | Muted | Empty circle | "Out of stock" |
| Ingredient available | Success | Check | "Have" |
| Ingredient not enough | Attention | Half circle | "Have 150 g · need 200 g" |
| Ingredient missing | Danger if essential, muted if not | Cross / dashed circle | "Missing" |
| Device on | Primary | Power | "On" |
| Device off | Muted | Power | "Off" |

### 3.5 Member colours

Each household member gets one avatar colour, assigned in join order. These are used **only** in avatars and assignee indicators.

| Token | Hex (fill) | Initial text |
|---|---|---|
| `member.1` | `#2E6A4F` | White |
| `member.2` | `#3B5BA9` | White |
| `member.3` | `#9A3F6B` | White |
| `member.4` | `#7A5200` | White |
| `member.5` | `#1F6F78` | White |
| `member.6` | `#6B4FA0` | White |
| `member.7` | `#A13D2D` | White |
| `member.8` | `#4E5B31` | White |
| `member.9` | `#5C554C` | White |
| `member.10` | `#2F4858` | White |

All member fills must keep white initials at ≥ 4.5:1. Avatars always show initials as well, so colour is never the only identifier.

### 3.6 Dark mode

Dark mode is **not** in the MVP (DD1, ADR 0022). All components must use tokens, never raw hex values, so that a dark theme can be added later by swapping token values.

---

## 4. Typography

### 4.1 Typefaces

| Role | Typeface | Fallback | Use |
|---|---|---|---|
| **Display** | Fraunces (soft-optical, weight 600) | Georgia, serif | Page titles (H1), dashboard greeting, empty-state headlines, landing page only |
| **UI** | DM Sans (400, 500, 600) | system-ui, "Segoe UI", Roboto, sans-serif | Everything else |
| **Numbers** | DM Sans with **tabular figures** | — | Quantities, times, counts, match % (so columns align and values don't jump when changing) |

Both fonts are free (Google Fonts, Open Font License) (DD2, ADR 0023).

Rules:

- The display serif is used **at most once per screen**. It is never used for buttons, labels, body text or numbers.
- Maximum of two weights visible in any single component.
- No italics except quoted user content (e.g. the recipe's note).
- No all-caps text, except the 2–4 letter HOMI tag (Section 7.13), which uses 0.04em letter spacing.

### 4.2 Type scale

Base size is 16 px. Line heights are set on a 4 px grid.

| Token | Size / line height | Weight | Font | Use |
|---|---|---|---|---|
| `type.display` | 32 / 40 | 600 | Display | Landing hero |
| `type.h1` | 26 / 32 | 600 | Display | Page title |
| `type.h2` | 20 / 28 | 600 | UI | Section headings within a page ("Overdue", "Expiring soon") |
| `type.h3` | 17 / 24 | 600 | UI | Card titles, sheet titles, recipe names on cards |
| `type.body` | 16 / 24 | 400 | UI | Default body, list row titles, inputs |
| `type.body.strong` | 16 / 24 | 500 | UI | Emphasis inside body, list row titles needing weight |
| `type.small` | 14 / 20 | 400 | UI | Metadata, helper text, secondary row info |
| `type.label` | 14 / 20 | 500 | UI | Form labels, button text (small), chip text, tab labels |
| `type.caption` | 12 / 16 | 500 | UI | Badge text, timestamps in dense places, bottom nav labels |

Rules:

- Body text is never smaller than 16 px on mobile. 12 px is allowed only for badges, captions and bottom-navigation labels.
- On mobile, `type.display` becomes 28 / 36 and `type.h1` becomes 24 / 32.
- Text must remain usable when the browser zooms to 200% (Section 13).
- Maximum line length for reading text (recipe steps, notes, descriptions) is 70 characters.

---

## 5. Spacing, Layout and Shape

### 5.1 Spacing scale

All spacing uses a 4 px base unit. Use only these values.

| Token | Value | Typical use |
|---|---|---|
| `space.1` | 4 px | Icon-to-text gap inside badges |
| `space.2` | 8 px | Gap between icon and label, between chips |
| `space.3` | 12 px | Vertical padding of list rows, gap inside cards |
| `space.4` | 16 px | Card padding (mobile), page side margins (mobile), gap between form fields |
| `space.5` | 20 px | Card padding (desktop) |
| `space.6` | 24 px | Gap between sections, page side margins (tablet and up) |
| `space.8` | 32 px | Gap between major page regions |
| `space.10` | 40 px | Top padding of empty states |
| `space.12` | 48 px | Landing page section spacing |

Rules:

- Related things are closer than unrelated things: spacing inside a group must be smaller than the spacing between groups.
- Section headings have `space.6` above and `space.3` below.

### 5.2 Layout grid

| Breakpoint | Name | Columns | Margins | Gutter | Navigation |
|---|---|---|---|---|---|
| 0–599 px | Mobile | 4 | 16 px | 16 px | Bottom tab bar |
| 600–1023 px | Tablet | 8 | 24 px | 16 px | Bottom tab bar |
| ≥ 1024 px | Desktop | 12 | 32 px | 24 px | Left sidebar (240 px) |

Content width rules:

- **Every page** uses the same container: max width 1120 px, so titles and content share the same left and right edges across the app.
- **Reading content** (recipe steps): max width 680 px, left-aligned inside that container.
- Room for the scrollbar is always reserved, so short and long pages line up.

### 5.3 Shape

| Token | Value | Use |
|---|---|---|
| `radius.sm` | 6 px | Badges, checkboxes, small chips, inputs |
| `radius.md` | 10 px | Buttons, cards, list containers, toasts |
| `radius.lg` | 16 px | Sheets, modals, image tiles |
| `radius.full` | 9999 px | Avatars, filter chips, toggles, the quantity stepper |

### 5.4 Elevation

Elevation is used **only for layers that float above the page**. In-page cards use borders, not shadows.

| Token | Use | Treatment |
|---|---|---|
| `elevation.0` | Cards, lists, inputs | 1 px `color.border.subtle`, no shadow |
| `elevation.1` | Sticky headers and bars when content scrolls under them | Bottom border `color.border.subtle` |
| `elevation.2` | Dropdowns, popovers, toasts, mobile FAB | Soft shadow: 0 4 px 12 px at 12% ink |
| `elevation.3` | Modals, sheets | Shadow: 0 12 px 32 px at 18% ink, plus overlay |

### 5.5 Borders and dividers

- List rows inside a card are separated by a 1 px `color.border.subtle` divider, inset to start at the text (not under the checkbox or icon).
- Never use both a divider and a gap between rows.

---

## 6. Iconography and Imagery

### 6.1 Icons

- **One icon set only:** Lucide (outline) (DD3, ADR 0024).
- Stroke width: 1.75 px.
- Sizes: 16 px (inside badges and small text), 20 px (default, inside buttons and rows), 24 px (navigation, empty states inside a 64 px circle).
- Icons inherit the text colour of their context unless they show status (Section 3.4).
- Every icon-only button has an accessible label and a visible tooltip on desktop.

### 6.2 Fixed icon meanings

To keep the product consistent, these icons mean one thing only.

| Meaning | Icon |
|---|---|
| Home | `house` |
| My Day | `calendar-check` |
| Kitchen | `cooking-pot` |
| HomeCare | `spray-can` |
| More | `menu` |
| Pantry | `archive` |
| Recipes | `chef-hat` |
| Shopping list | `shopping-basket` |
| Meal plan | `calendar-range` |
| Wardrobe | `shirt` |
| Smart Home | `plug` |
| Notifications | `bell` |
| Household | `users` |
| Settings | `settings` |
| Add | `plus` |
| Recurring | `repeat` |
| Locked step | `lock` |
| Reminder | `alarm-clock` |
| Expiring | `hourglass` |
| Overdue / error | `circle-alert` |
| HOMI action (automatic link) | `link-2` |
| Undo | `undo-2` |

### 6.3 Imagery

- **Recipe images:** square or 4:3, cropped to fill, `radius.lg`. In order: the household's own photo, HOMI's photo of that dish, a collage of its main ingredients, then a `color.bg.sunken` tile with the cuisine initials in `type.h3` muted text (ADR 0033).
- **Ingredient photos:** 40 px square, `radius.sm`, before the name in pantry, shopping and ingredient rows and in the ingredient autocomplete. No photo: the category icon on `color.bg.sunken`. They are decorative (`alt=""`), because the name is next to them.
- **Clothing photos:** square, `object-fit: contain` on `color.bg.sunken` so the whole garment is visible. Missing photo shows the category icon.
- **No illustrations** in the product UI. Empty states use a single icon in a 64 px `color.bg.sunken` circle.
- The landing page (S1) may use real product screenshots inside a simple device frame. No other decorative imagery.

---

## 7. Components

Each component below is the only allowed way to show that UI pattern. Sizes refer to mobile; desktop uses the same unless stated.

### 7.1 Buttons

| Variant | Appearance | Use | Limit |
|---|---|---|---|
| **Primary** | `color.primary` fill, white text | The one main action in a view (Save, Cook this, Done shopping) | **One per view** (one per screen, sheet or modal) |
| **Secondary** | White fill, `color.border.strong` 1 px border, ink text | Alternative actions (Cancel, Show all, Shuffle) | — |
| **Ghost** | No fill or border, primary text | Low-emphasis actions inside cards and toolbars (Edit, View all) | — |
| **Danger** | `color.danger` fill, white text | Confirming a destructive action, only inside a confirmation dialog | — |
| **Danger ghost** | No fill, danger text | Destructive entry points (Delete item, Remove member) | — |

Sizes:

| Size | Height | Padding | Text |
|---|---|---|---|
| Large | 48 px | 20 px horizontal | `type.body.strong` |
| Medium (default) | 44 px | 16 px horizontal | `type.label` |
| Small | 36 px (with a 44 px invisible touch area) | 12 px horizontal | `type.label` |

States: default, hover (desktop), pressed (darker by one step), focused (focus ring, Section 13), disabled (40% opacity, no pointer events, still readable), loading (spinner replaces the leading icon, label stays, button disabled).

Rules:

- Labels are verbs that say what happens: "Add to pantry", not "Submit" or "OK".
- Icons appear before the label, never after (except a chevron for "View all").
- Buttons never wrap to two lines; shorten the label instead.
- In forms and sheets, primary action sits on the right on desktop and is full width at the bottom on mobile, with secondary above or to its left.

### 7.2 Icon button

- 44 × 44 px touch target, 20 px icon.
- Ghost by default; `color.bg.sunken` circle on hover/pressed.
- Requires an accessible label.

### 7.3 Floating action button (FAB), mobile only

- 56 px circle, primary fill, white `plus` icon, `elevation.2`.
- Fixed 16 px above the bottom navigation, 16 px from the right edge.
- Only on screens whose primary action is "Add": My Day, HomeCare, Pantry, Shopping List, Wardrobe, Smart Home.
- On tablet and desktop the FAB is replaced by a primary "Add …" button in the page header.
- Hides while scrolling down and reappears on scroll up.

### 7.4 Checkbox ("tick")

The most-used control in HOMI. It must feel satisfying and be impossible to miss.

- 24 px visual box, `radius.sm`, 2 px `color.border.strong`. Touch target is the full 44 px row height.
- Checked: `color.primary` fill with a white check.
- Locked (dependent step): `color.bg.sunken` fill, `lock` icon, not interactive; tapping shows a tooltip explaining why.
- Checking a row animates the check (Section 11) and applies the done style: title gets `color.text.muted` and a strikethrough; the row moves to the "Completed" group after 1 s.

### 7.5 Inputs

| Type | Specification |
|---|---|
| Text input | 48 px height, white fill, 1 px `color.border.strong`, `radius.sm`, 12 px horizontal padding, `type.body` |
| Textarea | Same, minimum 3 lines, grows to 8 lines then scrolls |
| Select | Same as text input with a chevron; on mobile opens a native picker or bottom sheet list |
| Search | Text input with a leading `search` icon and a clear button when filled |
| Autocomplete (ingredients) | Text input with a dropdown list (`elevation.2`) of max 6 results; last item "Add '[typed text]' as new item". In a short sheet (the city field) the list sits in the page flow, so it is never cut off |
| Date and time | Native pickers on mobile; on desktop a text field with a calendar popover. Quick chips above: "Today", "Tomorrow", "This weekend" |
| Number + unit | Number field (numeric keyboard, tabular figures) joined to a unit select on its right |
| Toggle switch | 44 × 24 px track, primary when on; label on the left, switch on the right |
| Segmented control | 2–4 options, `color.bg.sunken` track, selected option white with `elevation.0` border |

### 7.6 Quantity stepper

Used for pantry quantity and servings.

- Pill shape (`radius.full`), 36 px tall, `color.bg.sunken` fill.
- Layout: `minus` button · value with unit (`type.body.strong`, tabular figures) · `plus` button. Each button has a 44 px touch area.
- Step size follows the unit: 1 for pcs / packet / dozen, 50 for g and ml, 0.25 for kg and l, 1 for servings.
- Tapping the value opens an inline number field for exact entry.
- Reaching 0 shows the "Out of stock" state and does not delete the item.

### 7.7 Chips

| Type | Use | Appearance |
|---|---|---|
| **Filter chip** | Filters on lists (Expiring, Low stock, Vegetarian, Dinner) | `radius.full`, 36 px tall, white fill, `color.border.strong` border. Selected: `color.primary.soft` fill, primary border and text, leading check icon |
| **Input chip** | Selected values in multi-select fields (occasions, seasons) | `color.bg.sunken` fill, with remove `x` |
| **Quick-pick chip** | Shortcuts above inputs ("Today", "Tomorrow", "+15 min") | Same as filter chip, never selected state |

Filter chips sit in one horizontally scrollable row on mobile, never wrapping to more than one line. A "Clear filters" ghost button appears at the end when any filter is active.

### 7.8 Badges and status pills

- Height 24 px, `radius.sm`, `type.caption`, 8 px horizontal padding, leading 16 px icon.
- Soft background with strong text from Section 3.3.
- Content is always a short label from Section 3.4. Badges are never interactive.
- Maximum two badges per list row or card; if more apply, show the most severe (Danger > Attention > Success > Info).

### 7.9 Avatar

- Sizes: 24 px (rows, assignee), 32 px (lists), 40 px (household screen).
- Circle in the member's colour (Section 3.5) with 1–2 white initials.
- Unassigned: dashed `color.border.strong` circle with a `user` icon.
- Avatar stacks show a maximum of 3, then "+N".

### 7.10 Cards and list containers

- **List container:** white surface, `radius.md`, 1 px subtle border; rows inside separated by inset dividers. This is the default for all lists.
- **Card:** white surface, `radius.md`, 1 px subtle border, padding `space.4` (mobile) / `space.5` (desktop). Used for grid items and dashboard sections.
- The whole card is the tap target when it opens a detail view; secondary actions inside it stop that tap.
- Cards are never nested. Inside a card, use rows or dividers.

### 7.11 List row (base)

The foundation for task, chore, pantry and shopping rows.

- Minimum height 56 px; padding `space.3` vertical, `space.4` horizontal.
- Layout: **leading** (checkbox, icon or avatar, 24 px) · **content** (title on one line in `type.body`, metadata line in `type.small` secondary) · **trailing** (badge, stepper, avatar or chevron).
- Titles truncate with an ellipsis after one line; the full title appears on the detail view.
- Metadata items are separated by " · ".
- Swipe actions on mobile are **not** used; all actions are visible or in an overflow menu, so they are discoverable and accessible.

### 7.12 Module-specific rows and cards

| Component | Built on | Content | Trailing |
|---|---|---|---|
| **Task row** | List row | Checkbox · title · "8:00 PM · Repeats daily · 2 of 4 steps" | Due/overdue badge |
| **Step row** | List row | Step number or lock · step title | — |
| **Chore row** | List row | Checkbox · title · "Every Saturday · Cleaning" | Assignee avatar; overdue/missed badge |
| **Pantry row** | List row | Category icon · item name · "Fridge · Expires 14 Dec" | Quantity stepper; status badge on the metadata line |
| **Shopping row** | List row | Checkbox · item name · quantity and unit · source label ("Low stock" or "For: Paneer Fried Rice") | — |
| **Recipe card** | Card | Image (4:3) · name (`type.h3`) · "25 min · Easy · Thai · Veg" · calories, protein and benefits per serving · Match meter | "Uses expiring items" badge on image corner |
| **Clothing tile** | Card, no padding | Square photo · name or category in `type.small` below | "Worn 2 days ago" caption |
| **Outfit card** | Card | 2–4 clothing photos in a row · occasion label | "Wear today" primary, "Save" ghost |
| **Device tile** | Card | Device icon · name · room | Toggle switch; "Simulated" info badge on the screen, not per tile |
| **Meal plan row** | List row | Day/time · recipe name · servings | Status: Planned / Cooked |

### 7.13 HOMI tag and linked-change notice

These identify anything HOMI created or changed automatically (PRD Section 9.8). They replace any "AI" or sparkle styling.

**HOMI tag**

- A small badge reading "HOMI" with a `link-2` icon, Info soft colours.
- Shown on items created by a rule: shopping items added from low stock or recipes, cooking tasks, suggested reminders.
- Tapping it opens a popover explaining why: "Added because Paneer Fried Rice is planned for today."

**Linked-change toast** (after a cross-module action)

- A toast listing what changed, one line per module, with module icons:
  - "Added 1 item to Shopping list"
  - "Scheduled cooking at 8:00 PM in My Day"
  - "Reminder set for 7:30 PM"
- One **Undo** action reverses all listed changes.
- Stays for 8 s (PRD Section 13), or until dismissed. It pauses while hovered or focused.

### 7.14 Match meter

Shows how well a recipe fits the pantry.

- A horizontal bar 6 px tall, `radius.full`, `color.bg.sunken` track, followed by the percentage (`type.label`, tabular).
- Fill colour: ≥ 80% primary; 40–79% turmeric fill; < 40% `color.border.strong`.
- If an essential ingredient is missing, the fill becomes `color.border.strong` and the label reads "Missing [ingredient]" in danger text, regardless of the percentage.
- The percentage is always shown as text; the bar is supplementary.

### 7.15 Ingredient availability list (recipe detail)

- A list container; each row has a status icon (Section 3.4), the ingredient name and the needed quantity, plus "have" quantity when not enough.
- Group order: Missing, Not enough, Available.
- A summary line at the top: "You have 6 of 7 ingredients".

### 7.16 What's Next card

The signature component of the dashboard.

- A card containing up to 3 action rows.
- Each row: priority number (1–3) in a 28 px `color.bg.sunken` circle · action text in `type.body.strong` · reason in `type.small` with the relevant status colour ("Due in 40 min") · one inline action (checkbox for tasks and chores, "Open" ghost button otherwise).
- Completing an item removes it with a 200 ms fade and loads the next one.
- When nothing applies, it shows the empty state "You're all caught up" with no button.

### 7.17 Morning Briefing card

- Header: "Good morning, [first name]" in `type.h3` and today's date in `type.small` muted.
- A list of short summary rows, each with an icon, one-line summary and chevron link to the relevant screen:
  - Today: "5 tasks, 2 chores"
  - Expiring: "Milk and spinach expire within 2 days"
  - Low stock: "4 items running low"
  - Meal idea: "Paneer Fried Rice for dinner · 85% match"
  - Outfit: thumbnail row of the suggested outfit
  - Missed yesterday: "1 chore missed"
- Rows with nothing to report are hidden, not shown as zero.
- Hidden after midnight; replaced by the next day's briefing at the briefing time.

### 7.18 Overlays

| Component | Mobile | Desktop | Use |
|---|---|---|---|
| **Bottom sheet** | Slides up from bottom, `radius.lg` top corners, drag handle, max 90% height, scrolls internally | Becomes a centred modal (max width 560 px) | All create/edit forms (S9, S12, S15, S18, S19, S23, S25), "Cook this" |
| **Dialog** | Centred, max width 400 px | Same | Confirmations only: title (the question), one sentence of consequence, Cancel (secondary) + action (primary or danger) |
| **Popover** | Anchored, `elevation.2` | Same | HOMI tag explanation, tooltips with content |
| **Overflow menu** | Bottom sheet list | Anchored dropdown | Secondary item actions (Edit, Duplicate, Delete) |

Rules:

- Never stack two overlays; close the first before opening another.
- Sheets and modals have a visible close button (`x`) top-right, and close on Escape and on overlay tap **unless** the form has unsaved changes. In that case, ask "Discard changes?"
- Focus moves into the overlay on open and returns to the triggering element on close.

### 7.19 Toasts and banners

| Component | Position | Duration | Use |
|---|---|---|---|
| **Toast** | Bottom centre above the bottom nav (mobile); bottom-left of the content area (desktop) | 3 s; 8 s if it has Undo | Feedback on a completed action |
| **Error toast** | Same | Stays until dismissed if it has Retry; otherwise 6 s | Failed actions |
| **Banner** | Full width, top of the content area, below the page header | Persistent until resolved or dismissed | Offline, push notifications blocked, simulated-devices notice |

- Maximum one toast visible; a new one replaces the old one.
- Toasts contain at most one action button.

### 7.20 Tabs and segmented controls

- **Tabs** (underline style, primary 2 px indicator) switch between views of the same content, for example HomeCare "Today / This week".
- **Segmented control** switches a mode inside a form or tool, for example the outfit occasion selector.
- Maximum 4 options in either. Labels are one or two words.

### 7.21 Date strip (My Day)

- Horizontally scrollable row of 7 days centred on the selected day.
- Each day: weekday (`type.caption`) above the date number (`type.h3`, tabular).
- Selected: primary fill, white text. Today (when not selected): primary text with a 4 px dot below.
- Days with overdue items show a danger dot.
- A "Today" ghost button appears when the selected day is not today.
- A calendar icon button opens a full date picker.

### 7.22 Page header

- Mobile: 56 px tall. Back button (on sub-pages) · page title (`type.h1`, left-aligned) · up to 2 icon buttons on the right (e.g. search, notifications).
- Desktop: title row with optional subtitle, primary action button on the right, then a filter row if the page has one.
- The title sits at the same height on every page, with or without a subtitle.
- Becomes sticky with `elevation.1` once content scrolls beneath it.

### 7.23 Skeletons, spinners and progress

- **Skeleton:** `color.bg.sunken` blocks matching the shapes of the real content (row heights, title widths at 60%, metadata at 40%). A gentle shimmer is allowed unless reduced motion is on (Section 11.4).
- **Inline spinner:** 16 px or 20 px, primary colour, used only inside buttons and small areas.
- **Upload progress:** linear bar inside the clothing tile being uploaded.
- Full-page spinners are not used after the first app load.

---

## 8. Navigation

### 8.1 Structure

This follows PRD Section 10.1.

| Primary destination | Contains |
|---|---|
| **Home** | Dashboard (S6), What's Next panel (S7) |
| **My Day** | Day view (S8), task detail (S10) |
| **Kitchen** | Pantry (S14), What's Cooking? (S16), Shopping List (S22), Meal Plan (S20), recipe detail and forms |
| **HomeCare** | Chore board (S11), chore history (S13) |
| **More** | Wardrobe (S24–S27), Smart Home (S28–S29), Notifications (S30), Household (S31), Settings (S32) |

### 8.2 Mobile and tablet: bottom tab bar

- 64 px tall plus the device's safe-area inset, white surface, top border `color.border.subtle`.
- 5 items, each with a 24 px icon and a `type.caption` label. Labels are always visible.
- Active: primary icon and label, plus a 32 × 4 px primary pill above the icon. Inactive: `color.text.secondary`.
- Badges: a danger dot on **My Day** when anything is overdue; a numeric badge on the notifications bell in the page header (not in the tab bar).
- Hidden while the keyboard is open and inside sheets.

### 8.3 Kitchen sub-navigation

- Inside Kitchen, a tabs row directly below the page header: **Pantry · Recipes · Shopping · Meal plan**.
- The Shopping tab shows the number of unbought items as a small count.
- On desktop, these also appear as indented items under Kitchen in the sidebar.

### 8.4 Desktop: left sidebar

- 240 px wide, `color.bg.sunken` background, full height, fixed.
- Top: HOMI wordmark (Fraunces, 22 px, primary) and household name (`type.small`, secondary).
- Navigation items: 40 px tall, `radius.md`, icon + label. Active item: `color.primary.soft` fill with primary text.
- Items from **More** are listed directly in the sidebar (no More menu on desktop), under a divider: Wardrobe, Smart Home, then Household and Settings at the bottom.
- Bottom: the current user's avatar and name, linking to Settings.
- Notifications are a bell icon in the page header on all sizes.

### 8.5 More screen (mobile)

A plain list container of links with icons: Wardrobe, Smart Home, Notifications, Household, Settings, then Log out as a danger ghost row at the bottom.

### 8.6 Navigation rules

- Every sub-page has a back button that returns to the previous screen and preserves its scroll position and filters.
- Opening an item from a notification lands on its detail screen; back goes to the notification list.
- Browser back always closes the top-most sheet before changing the page.
- The selected date in My Day and filters in Pantry and Recipes persist during the session.
- Deep links from notifications follow PRD FR-NOT-04.

---

## 9. Forms

### 9.1 Layout

- Single column, always. Fields stack with `space.4` between them.
- Labels sit above fields (`type.label`, `color.text.primary`). Placeholder text never replaces a label.
- Most fields in HOMI are optional, so mark the **optional** ones with "(optional)" after the label rather than starring required ones.
- Put the field the user must fill first at the top and autofocus it on desktop (not on mobile, to avoid the keyboard covering the form when it opens).
- Group long forms (custom recipe, task with recurrence) into titled sections. Advanced options (recurrence, reminder, steps) live in a collapsed "More options" section.
- Primary action is fixed at the bottom of a sheet on mobile, so it stays reachable above the keyboard.

### 9.2 Field-specific rules

| Field | Rule |
|---|---|
| Task title | Autofocus (desktop); submitting with Enter saves when it's the only filled field |
| Due date / time | Quick-pick chips first ("Today", "Tomorrow", "Tonight 8 PM"), full picker second |
| Recurrence | Segmented control: Never · Daily · Weekly · Monthly · Custom. Weekly shows weekday chips; Custom shows "Every [N] days" |
| Reminder | Chips: None · 5 · 15 · 30 · 60 min before (default 15) |
| Ingredient name | Autocomplete from catalogue (Section 7.5); choosing one fills unit, category and threshold defaults |
| Quantity + unit | Number field + unit select side by side; unit defaults to the ingredient's canonical unit |
| Expiry date | Quick chips: "No expiry", "+3 days", "+1 week", "+1 month", "Pick date" |
| Assignee | Avatar picker: horizontal row of member avatars plus "Unassigned" |
| Colour (clothing) | 15 swatches in a grid; each swatch has a text name as its label |
| Photo upload | Large drop area (desktop) / "Take photo" and "Choose from gallery" buttons (mobile); preview with replace and remove |

### 9.3 Validation

- Validate a field when it loses focus and again on submit. Do not show errors while the user is still typing the first time.
- An invalid field gets a danger border (2 px) and a message below it starting with an `circle-alert` icon, in danger text, written as what to do: "Enter a quantity above 0".
- On submit with errors: scroll to and focus the first invalid field; show a summary at the top of the form only if there are 3 or more errors.
- Server errors that relate to a field (e.g. email already exists) are shown inline on that field. Other server errors show as an error toast; the form keeps the user's input.
- Never clear a form after a failed submit. One exception: when someone else changed the item first (`409 STALE_VERSION`), the form loads the latest version and asks the user to make the change again (API.md §14.3).

### 9.4 Saving behaviour

- Forms save explicitly with the primary button. Exception: settings toggles and preferences save immediately and confirm with a 3 s toast "Saved".
- While saving, the primary button shows its loading state and the form is not editable.
- After a successful create, close the sheet, show a toast, and scroll the new item into view with a 1 s `color.primary.soft` highlight.

### 9.5 Authentication forms (S2, S3)

- Centred single card, max width 400 px, on the canvas background, HOMI wordmark above.
- Email fields use email keyboard and autocomplete attributes; password fields have a show/hide toggle.
- Password rules (PRD US-01) are visible below the field as a checklist that ticks as each rule is met.
- **Password reset (US-06, ADR 0012)** uses the same card. Log in has a "Forgot password?" link under the password field.
  - `/forgot-password`: email field and "Send reset link". The answer is always "If … has a HOMI account, we've sent it a link", so it never shows whether an account exists.
  - `/reset-password` (from the email): new password with the rules checklist, then back to Log in with a confirmation banner. A used, expired or incomplete link shows "This link doesn't work" and "Get a new link".

---

## 10. Loading, Empty and Error States

This section defines the visual treatment of PRD Section 13. The PRD defines what each message says; this document defines how it looks.

### 10.1 Loading

| Situation | Treatment |
|---|---|
| App start (first load) | HOMI wordmark centred on canvas with a small inline spinner below; max 1 s before showing skeletons |
| Page or list load | Skeleton of the real layout: header renders immediately, rows or cards as skeleton blocks (show 5 rows or 4 cards) |
| Loading more (pagination) | 2 skeleton rows at the end of the list |
| Slow (> 3 s) | Keep skeleton; add "Still loading…" in `type.small` muted text under the header |
| Button action | Button loading state (Section 7.1) |
| Optimistic actions (tick, stepper, shopping tick) | Update immediately, no loader; roll back with an error toast on failure |
| Image loading | `color.bg.sunken` placeholder of the final size, so layout does not jump |
| Recipe ranking | Recipe card skeletons; filters stay interactive |

### 10.2 Empty states

**Anatomy** (always this order, left-aligned on mobile, centred within the content column on desktop):

1. 64 px `color.bg.sunken` circle with the module's 24 px icon (Section 6.2) in `color.text.secondary`
2. Headline in `type.h3` (one line, from PRD Section 13.2)
3. Optional one-sentence explanation in `type.small` secondary
4. One primary or secondary button for the next step

Rules:

- Top padding `space.10`.
- Filtered-empty states (no results for the current filters) use a **secondary** "Clear filters" button and no icon circle, because the user already knows the area.
- Empty sections inside the dashboard are hidden rather than shown empty, except What's Next, which shows "You're all caught up".
- No emoji in empty states. **(Note:** this overrides the 🎉 in the PRD's "You're all caught up" copy.)

### 10.3 Errors

| Type | Treatment |
|---|---|
| Field error | Inline below the field (Section 9.3) |
| Action failed | Error toast with danger icon; "Try again" action when retrying makes sense |
| Section failed to load (one card on the dashboard) | The card shows a compact error: `circle-alert` icon, "Couldn't load expiring items", "Try again" ghost button. Other cards still work. |
| Whole page failed to load | Empty-state anatomy with `circle-alert` icon in danger soft circle, "Couldn't load your pantry", one-line reason if known, "Try again" secondary button |
| Offline | Info banner at the top: "You're offline. Changes won't be saved." Write actions are disabled with a tooltip explaining why |
| Session expired | Redirect to login; info banner on the login card with the PRD message |
| 403 | Page-level error state with `lock` icon, no data shown |
| 404 (item deleted) | Page-level error state with "This item no longer exists" and a "Back to [list]" button |
| 404 (route) | S33: display-font headline "Page not found", one sentence, "Go to Home" button |
| Integration degraded (push blocked, weather down, image upload failed) | Info banner or inline note at the point of use; never blocks the rest of the screen |

Error copy always says what happened and what to do next, in plain language, without codes, blame or exclamation marks.

---

## 11. Interactions and Motion

### 11.1 Motion principles

Motion is functional only. It shows where something came from or went, and confirms an action. Nothing animates on its own or loops (except loaders).

### 11.2 Motion tokens

| Token | Duration | Easing | Use |
|---|---|---|---|
| `motion.instant` | 100 ms | ease-out | Button press, hover, toggle thumb |
| `motion.quick` | 150 ms | ease-out | Checkbox tick, chip select, badge change |
| `motion.standard` | 200 ms | ease-out (enter), ease-in (exit) | Toast in/out, popovers, row removal, fades |
| `motion.sheet` | 280 ms | cubic-bezier(0.2, 0.8, 0.2, 1) | Bottom sheet and modal enter; exit at 200 ms |

No animation lasts longer than 300 ms, except the skeleton shimmer and the 1 s new-item highlight.

### 11.3 Defined interactions

| Interaction | Behaviour |
|---|---|
| **Tick a task, chore or shopping item** | Checkbox fills and the check draws in (`motion.quick`); title strikes through; after 1 s the row collapses (`motion.standard`) and moves to the Completed group. Toast "Marked done" with Undo. |
| **Complete a step** | Same as tick; the next step's lock icon fades out and its checkbox fades in (`motion.standard`). |
| **Complete the last step** | Parent task ticks automatically 300 ms after the last step, then follows the tick behaviour. |
| **Tap a locked step** | Row shakes horizontally once (4 px, 200 ms) and a tooltip shows "Finish '[step]' first". Shake is skipped with reduced motion. |
| **Pantry stepper** | Value changes instantly; tabular figures prevent jumping. Changes are sent to the server after 600 ms of no further taps (one request per burst). |
| **Status change from stepper** (e.g. drops to low stock) | Badge fades in (`motion.quick`); if a rule adds the item to the shopping list, show the linked-change toast. |
| **Cook this** | Sheet closes; linked-change toast appears listing every change (Section 7.13). |
| **Undo** | Reverses the change and restores the item in place with a 1 s highlight. |
| **Pull to refresh** (mobile lists) | Native-style spinner at the top; on completion, toast only if new data arrived. |
| **New item created** | Sheet closes; item scrolls into view with a 1 s `color.primary.soft` highlight fading out. |
| **Delete** | Row collapses (`motion.standard`); toast with Undo for single items. Bulk and permanent deletions use a confirmation dialog instead (PRD FR-HH-06, NFR-UX-06). |
| **Outfit shuffle** | Outfit cards cross-fade (`motion.standard`). No spinning or card-flip effects. |
| **Device toggle** | Thumb slides (`motion.instant`), label changes On/Off, small toast "Living room light turned on". |

### 11.4 Reduced motion

When the user's system requests reduced motion:

- Replace all slides, collapses and shakes with simple opacity fades of 100 ms or less.
- Disable the skeleton shimmer (static skeletons).
- Keep the new-item highlight, but without animation (it appears, then disappears after 1 s).

### 11.5 Feedback timing

- Visual response to any tap within 100 ms.
- If a server action takes longer than 400 ms, show the loading state.
- Never disable a button without explaining why (tooltip or helper text).

---

## 12. Responsive Behavior

### 12.1 Approach

Design mobile-first at 360 px. Every screen must work from 360 px to 1440 px and above. Breakpoints are listed in Section 5.2.

### 12.2 Component behaviour by breakpoint

| Element | Mobile (< 600) | Tablet (600–1023) | Desktop (≥ 1024) |
|---|---|---|---|
| Navigation | Bottom tab bar | Bottom tab bar | Left sidebar |
| Primary "Add" action | FAB | Button in page header | Button in page header |
| Create/edit forms | Bottom sheet | Centred modal (560 px) | Centred modal (560 px) |
| Overflow menus | Bottom sheet list | Dropdown | Dropdown |
| Filter chips | One scrollable row | Wrap to max 2 rows | Wrap to max 2 rows |
| Recipe grid | 1 column | 2 columns | 3 columns |
| Wardrobe grid | 3 columns | 4 columns | 6 columns |
| Outfit cards | 1 column, swipeable carousel with dots and visible next-card edge | 2 columns | 3 columns |
| Device grid | 2 columns | 3 columns | 4 columns |
| Dashboard | Single column, stacked | Calendar and clock stacked, then 2 columns | 2 columns: main (calendar, What's Next, to-do list, briefing) + side (time and weather, recipe, outfit, kitchen) |
| Recipe detail | Stacked: image, meta, ingredients, steps | Same | 2 columns: image + ingredients (sticky, left) and steps (right) |
| Tooltips | Shown on tap of an info icon | Hover and focus | Hover and focus |

### 12.3 Rules

- No horizontal page scrolling at any width. Only explicitly scrollable rows (chips, date strip, carousels) scroll horizontally.
- Touch targets stay at least 44 × 44 px at every size, including desktop.
- Text never shrinks below the type scale on large screens; layouts add columns instead of stretching lines.
- Respect safe-area insets (notches, home indicators) for the bottom tab bar, FAB, sheets and toasts.
- Landscape mobile: the bottom tab bar remains; sheets cap at 90% of the height and scroll.
- Hover effects are additions only; nothing is available on hover that is not also available on tap or focus.

---

## 13. Accessibility

HOMI targets **WCAG 2.1 Level AA** (PRD NFR-UX-02 to NFR-UX-05). These rules are requirements, not suggestions.

### 13.1 Perceivable

- **Contrast:** body and small text ≥ 4.5:1; large text (≥ 24 px, or ≥ 19 px bold) ≥ 3:1; control borders, focus indicators and meaningful icons ≥ 3:1. Use only the tokens in Section 3, which already meet this.
- **Colour is never the only signal.** Every status has an icon and a text label (Section 3.4). Avatars always show initials. Clothing colour swatches have text names.
- **Images:** recipe and clothing photos have alt text built from their data ("Blue denim jeans", "Paneer Fried Rice"). Decorative icons next to text are hidden from screen readers.
- **Zoom:** the layout works at 200% browser zoom and with text spacing increased, without loss of content.
- **Reflow:** content works at 320 px CSS width without two-dimensional scrolling.

### 13.2 Operable

- **Keyboard:** every action is reachable by keyboard in a logical order (left-to-right, top-to-bottom). No keyboard traps except intentional focus trapping inside open overlays.
- **Focus indicator:** 2 px `color.primary` outline with 2 px offset on every focusable element, visible on all backgrounds. Never remove it.
- **Skip link:** the first focusable element on every page is "Skip to main content".
- **Touch targets:** at least 44 × 44 px (PRD NFR-UX-04), with at least 8 px between adjacent targets.
- **Timing:** toasts with actions pause while hovered or focused, and Undo is also available in the item's overflow menu for 30 s, so users who miss the toast are not penalised.
- **Motion:** honour reduced motion (Section 11.4).
- **No gesture-only actions:** carousels have buttons as well as swipe; pull-to-refresh also has a refresh button in the overflow menu.

### 13.3 Understandable

- Page titles are unique and descriptive ("Pantry · HOMI").
- Form fields have visible labels that are programmatically linked to the field. Errors are linked to their field and announced.
- Destructive actions name the item affected: "Delete 'Clean bathroom'?" not "Are you sure?"
- Consistent naming: a feature is always called the same thing (Section 14.3).

### 13.4 Robust (screen readers)

- Use native elements for native behaviour (buttons, links, checkboxes, inputs). Custom controls (stepper, segmented control, date strip) expose the correct role, name, value and state.
- **Live regions:** toasts and the "Still loading…" message are announced politely; error toasts and form error summaries are announced assertively.
- **Checkbox rows:** the accessible name includes the title and due information: "Wash clothes, due 8:00 PM, step 1 of 4".
- **Locked steps** are announced as "Dry clothes, locked, finish Wash clothes first".
- **Quantity stepper** is announced as "Milk, 2 packets", and its buttons as "Decrease milk" and "Increase milk".
- **Match meter** is announced as "85 percent match, missing spring onion".
- Overlays use dialog semantics, have a title, trap focus, and return focus when closed.
- Heading levels follow the page structure without skipping (one H1 per page).

### 13.5 Testing requirement

Before a screen is marked done:

- Automated accessibility check passes with no serious or critical issues.
- Keyboard-only walkthrough of the screen's main journey succeeds.
- Screen-reader spot check (NVDA or VoiceOver) of the main journey succeeds.
- Checked at 360 px width and at 200% zoom.

---

## 14. Content and Microcopy

### 14.1 Voice

HOMI sounds like a calm, organised friend: short, specific and warm. It never sounds like a robot, a salesperson or a cheerleader.

| Do | Don't |
|---|---|
| "Milk is running low" | "Uh-oh! You're almost out of milk!!" |
| "Added 2 items to your shopping list" | "HOMI's AI has intelligently updated your list ✨" |
| "Finish 'Wash' first" | "Error: dependency not satisfied" |
| "Couldn't save. Check your connection and try again." | "Oops! Something went wrong 😢" |

### 14.2 Writing rules

- **Sentence case** everywhere (titles, buttons, labels): "Add pantry item", not "Add Pantry Item".
- Use **Indian English** spelling and conventions: "favourite", "colour", "organise".
- Address the user as "you". HOMI refers to itself as "HOMI" only in the HOMI tag and onboarding; elsewhere, describe the result ("Added …"), not the actor.
- Buttons are verbs; headings are nouns or short statements.
- No exclamation marks except in the single onboarding welcome.
- Numbers are always numerals: "3 tasks", not "three tasks".

### 14.3 Fixed terminology

| Use | Not |
|---|---|
| Task | To-do, item |
| Step | Subtask |
| Chore | Job, duty |
| Pantry | Inventory, stock |
| Shopping list | Grocery list, cart |
| Running low | Low inventory |
| Expires / expired | Best before, spoiled |
| Cook this | Make recipe, start cooking |
| Meal plan | Planner |
| Wardrobe | Closet |
| Outfit | Look, combination |
| Household | Family, team |
| Member | User |
| What's Next? | Suggestions, recommendations |
| Morning briefing | Daily summary |

### 14.4 Formats

| Data | Format | Example |
|---|---|---|
| Time | 12-hour with AM/PM | 8:00 PM |
| Relative date | Today, Tomorrow, Yesterday, then weekday within 6 days, then date | "Tomorrow, 8:00 PM", "Sat, 8:00 PM", "14 Dec" |
| Date (full) | Day Month Year | 14 Dec 2026 |
| Relative due | Within 24 h | "Due in 40 min", "Overdue by 2 h" |
| Quantities | Number, space, unit (lowercase metric abbreviations) | "200 g", "1.5 l", "6 pcs", "2 packets" |
| Decimals | Max 2 decimals, trailing zeros removed | "1.5 kg", not "1.50 kg" |
| Percent | Integer + % | "85%" |
| Durations | min / h | "25 min", "1 h 15 min" |

Times use the 12-hour format, which is more common in everyday use in India (DD4, ADR 0025).

---

## 15. Page-Level Layout Guidance

Layouts are described from top to bottom on mobile; desktop differences are noted. Every page uses the page header (Section 7.22) unless stated.

### 15.1 Public and onboarding

**S1 Landing**
- Simple top bar: wordmark left; "Log in" ghost and "Sign up" primary right.
- Hero: display headline "Your home, in one place", one-sentence value proposition, "Get started" primary button, one real product screenshot (dashboard on a phone).
- Three feature rows, each with an icon, a heading and one sentence: "Cook with what you have", "Share the chores", "Never forget the next step". Alternate screenshot left/right on desktop.
- A short "How it connects" strip showing the Cook-this example as 4 simple steps with icons (text, not an illustration).
- Footer: wordmark, project credit, links.
- No testimonials, pricing tables or fake statistics.

**S2 Sign up / S3 Log in** — see Section 9.5.

**S4 Household setup**
- Display-font heading "Set up your home".
- Two large selectable cards side by side (stacked on mobile): "Create a household" and "Join with a code". Selecting one reveals its single field and a primary button.
- Invite code input: 6 separate character boxes, auto-advance, paste support, uppercase.

**S5 Quick start**
- Heading "Let's get you started" and three task-style rows: "Add 5 things from your kitchen", "Add a household chore", "Add a clothing item". Each opens its normal form.
- Rows tick off when done. "Go to Home" primary at the bottom; "Skip for now" ghost.

### 15.2 S6 Home Dashboard

Mobile, top to bottom:

1. Page header (Section 7.22): greeting as the title ("Good evening, Sanjith"), date below; notifications bell on the right.
2. **Calendar** card: date strip (Section 7.21) and a line-up of up to 4 tasks and chores for the chosen day, by time; "Open My Day" ghost link opens that day.
3. **Time and weather** card: the current time, today's forecast for the user's city with one practical tip, the sun's path from midnight to midnight with sunrise and sunset, a marker for now, a dot for each timed task or chore, and the next one due. Without a city it shows the time and "Set city". The path uses ink and neutrals; a finished item's dot is green.
4. **What's Next** card (Section 7.16).
5. **To-do list** card: progress text "3 of 7 done" with a bar, tickable rows (max 6; overdue first, then by time), a collapsed **Completed** group, and "Add task".
6. **Morning briefing** card (Section 7.17) when available that day.
7. **Recipe for the day** card: today's planned meal, else a recipe that suits the pantry and changes daily; photo, match meter and "View recipe".
8. **Outfit for the day** card: the best outfit for today's usual occasion and the forecast, with "See outfits".
9. **Kitchen** card: expiring items (max 3 rows with badges), low-stock count, "Open Kitchen" link.

Desktop: two columns (7 and 5 of 12). First row: Calendar, Time and weather. Below, left: What's Next, To-do list, Morning briefing; right: Recipe, Outfit, Kitchen.

Rules: the briefing and Kitchen are hidden when they have nothing to show; the other cards say so in one line. No charts of statistics.

### 15.3 S8 My Day

1. Header "My Day"; date strip (Section 7.21) beneath it.
2. Groups in order, each with an `type.h2` heading and a count: **Overdue** (danger icon in heading), **Today** (timed tasks and chores, by time), **Anytime**, **Completed** (collapsed by default, shows count).
3. Chores assigned to the user appear in the same groups, marked with the HomeCare icon in their metadata line.
4. Tasks with steps show a progress label ("2 of 4 steps") and open S10.
5. FAB "Add task" (mobile); "Add task" header button (desktop) with a secondary "Use template" button beside it.

**S9 Task form (sheet):** title, date/time quick picks, priority segmented control (Low · Medium · High), then collapsed "More options": reminder, repeat, notes, steps (add/reorder/remove). Template picker opens as a list at the top of the sheet when started from "Use template".

**S10 Task detail:** title (h1), metadata row (due, repeat, priority badge), step list with progress text "2 of 4 done", notes, then Edit (secondary) and Delete (danger ghost) at the bottom.

### 15.4 S11 HomeCare

1. Header "HomeCare"; tabs **Today · This week**.
2. Filter chips: assignee avatars ("Everyone" default), category, status.
3. Chore rows grouped by day (This week) or by status (Today: Overdue, Pending, Done).
4. A compact "This week" strip above the list on This week tab: done count per member as avatar + number. No charts.
5. "History" ghost link in the header opens S13.
6. FAB "Add chore".

**S13 Chore history:** per-member summary row (avatar, name, "12 done · 1 missed") then a date-grouped list of completed and missed occurrences.

### 15.5 Kitchen

**S14 Pantry**
1. Header "Kitchen" with sub-tabs (Section 8.3).
2. Search field, then filter chips: Expiring · Running low · Fridge · Freezer · Shelf · category.
3. If any items are expiring or expired, an **"Use soon"** group appears first with an Attention-coloured heading and a "Find recipes" ghost link that opens recipes sorted for those items.
4. Remaining items grouped by category (Vegetables, Dairy, Grains, Spices, …), alphabetical inside each group.
5. Pantry rows (Section 7.12) with inline stepper.
6. Expired items show inline "Discard" and "Keep" ghost buttons (PRD FR-PAN-09).
7. FAB "Add item". The add sheet stays open after saving with an "Add another" option, for fast multi-item entry.

**S16 What's Cooking?**
1. Filter row: meal type segmented control (All · Breakfast · Lunch · Dinner · Snack), then chips for diet, High protein, prep time (≤ 15, ≤ 30, ≤ 60 min) and difficulty, and a scrolling row of cuisine chips. "All" is the default. Only the household's diet is preselected, as a chip the user can clear.
2. Result count line, with the **Only from my pantry** toggle at its right end (off by default).
3. Recipe card grid ordered by PRD FR-COOK-05.
4. "Find a new recipe" (opens S20a) and "Add recipe" (opens S21) in the header overflow menu.

**S17 Recipe detail**
1. Image, then name (h1), meta row (time · difficulty · diet · servings), favourite icon button.
2. Match summary: match meter and "You have 6 of 7 ingredients".
3. Nutrition per serving: calories, protein, carbs, fat and fibre, then benefit chips with the reason. Marked as an estimate.
4. "Make it yours": servings stepper, spice level (not for sweet dishes), and chips for extra protein and extra veggies, or toppings for sweet dishes (up to 6). The nutrition, ingredient list, "Cook this" and the shopping list follow the choices.
5. Ingredient availability list (Section 7.15).
6. Steps: numbered list, `type.body`, max 680 px wide.
7. Sticky bottom bar (mobile) / sticky in the left column (desktop): **Cook this** primary button.

**S18 Cook this (sheet):** date quick picks (Today · Tomorrow) and time (prefilled by meal type), servings stepper, then a "HOMI will:" preview list of exactly what will happen (items to add to shopping list, task to create, reminder time), then **Plan meal** primary. This preview is the same content as the linked-change toast.

**S19 Cooked confirmation (sheet):** title "Update pantry?", editable list of ingredient rows with steppers showing the amount to deduct and the amount left ("Used up. HOMI adds it to your Shopping list." when nothing is left), "Update pantry" primary, "Skip" secondary.

**S20 Meal plan:** 7-day list, each day a heading with planned meal rows (time, recipe, servings, spice and extras if chosen, status badge). Cancel is in each row's overflow menu and asks first (PRD FR-COOK-09), with "Keep meal" and "Cancel meal" as the buttons. "Find a recipe" is always on the page (opens S20a).

**S20a Find a recipe** (`/kitchen/recipes/find`, ADR 0032)
1. Meal segmented control, a "What do you feel like?" search field and **Suggest dinner ideas** (primary; the meal in the label follows the control).
2. "Your recipes" that match, then "Ideas from HOMI", then up to 6 matches "From the recipe book". Typed words search every meal.
3. Ideas load by themselves only when the household has no recipes of its own. While loading: skeleton cards and "This can take up to a minute". On failure: one line with "Try again"; the saved recipes stay usable.
4. An idea opens in a sheet with ingredients, steps and "Written by AI. Check the ingredients for allergies before you cook." Buttons: "Save recipe" and **Save and plan** (saves, then opens S18). No sparkle or robot styling.

**S21 Custom recipe form:** full page (not a sheet, because it is long), sections: Basics, Ingredients (repeating rows: ingredient autocomplete, quantity + unit, "Essential" toggle), Steps (numbered textareas), Photo (optional, the photo upload of Section 9.2, previewed at 4:3 like the recipe image). Save in a sticky bottom bar. The photo uploads after the recipe is saved, so a failed upload keeps the recipe and says so.

**S22 Shopping list**
1. Header with "Copy as text" icon button.
2. Inline "Add an item" text field at the top of the list (Enter adds; no sheet needed for simple items).
3. Items grouped by category; each row shows its source label (Section 7.12) and HOMI tag where relevant.
4. Ticked items move to a "In basket" group at the bottom (not removed).
5. Sticky bottom bar when at least one item is ticked: **Done shopping (3)** primary.

**S23 Restock confirmation (sheet):** one row per bought item with quantity + unit and expiry quick-chips, prefilled; "Add to pantry" primary. An item typed in by hand has an "Add to pantry" switch, off by default (ADR 0020); turning it on shows the same fields plus a category. If nothing goes to the pantry, the primary button is "Clear from list".

### 15.6 Wardrobe

**S24 Wardrobe:** tabs **Items · Outfits · Travel · Saved**; a "Check tags" badge on guessed items; filter chips (category, colour, occasion), with a second row of kinds once a category that has them is chosen; clothing tile grid; FAB "Add clothing".

**S25 Clothing (sheet):** adding asks for photos (up to 12 of one kind), the category and, for tops, outerwear and accessories, the kind (accessories are split into Jewellery and Other accessories), then lists what HOMI saw with an edit button each. Editing shows the photo, category and kind chips, colour swatches, occasions, seasons, warmth, "Good in the rain" and name (ADR 0032).

**S26 Outfit options:** a request box ("What are you dressing for?"), then only the weather panel and a prompt until the user searches. After that, the weather panel for the city and day (feels like, condition, low and high, chance of rain, wind), then controls that show what HOMI understood: occasion, wishes, day and colour. A note says when the occasion had to be guessed. Up to 3 cards with photos, a bar each for occasion and weather, pros and cons, "Layers you can add" and "Accessories you can add" (owned pieces as chips, ideas for the rest), "Wear today" (today only) and "Save"; "Show other options" below. "Worth adding to your wardrobe" lists missing pieces with an Upload button (FR-WARD-07).

**S27 Saved outfits:** list of outfit cards with last-worn date; overflow menu to remove.

**S34 Travel:** trip cards; "Plan a trip" sheet with city, dates, bag and what the user will do there.

**S35 Trip:** day cards (forecast, occasion, outfit, pros and cons) and the bag (size, space bar, tips, tick list of clothes and essentials); side by side on desktop, stacked on phones. "Change pieces" on a day opens a sheet to swap, add or take off single pieces; such a day shows "Your pick". "Leave out" on a piece plans the trip without it, and "Staying home" brings it back. "Mark suitcase as packed" asks first when something isn't ticked, then keeps the outfits as they are and hides the controls that change them until "Unpack to make changes".

### 15.7 S28 Smart Home (simulated)

- Info banner (persistent, not dismissible): "These are simulated devices for demonstration. No real appliances are controlled."
- Devices grouped by room headings, device tile grid.
- **S29 Device detail:** state with a large toggle, schedules list with "Add schedule", activity log (time, user, change).
- FAB "Add device".

### 15.8 S30 Notifications

- Header with "Mark all read" ghost button.
- Grouped by Today, Yesterday, Earlier.
- Row: type icon (status-coloured where relevant), title, one-line body, relative time; unread rows have a primary 8 px dot and `type.body.strong` title.
- Tapping opens the linked screen and marks it read.

### 15.9 S31 Household

- Household name (h1) with Edit (Owner only).
- **Invite** card (Owner): large code in tabular figures with letter spacing, "Copy code" secondary, "Regenerate" ghost (with confirmation dialog).
- Members list: avatar, name, role badge, overflow menu (Owner: Remove, Make owner).
- Bottom: "Leave household" (Members) or "Delete household" (Owner), both danger ghost, both confirmed. Delete requires typing the household name (PRD FR-HH-06).

### 15.10 S32 Settings

- Single-column list of sections: Profile, Password, Food preferences, Morning briefing time, Notifications (one toggle per type), and Owner-only sections: Pantry staples (input chips), Automation rules (one toggle per rule with a one-line plain description of what it does).
- Toggles save instantly (Section 9.4).
- **Delete account** (ADR 0013) is the last section: a danger ghost button and a confirmation that asks for the password and says what is deleted. An Owner with other members sees "Go to Household" instead, because ownership must be transferred first. S4 has the same button for people without a household.
- If push permission is blocked, an info banner appears at the top of the Notifications section (PRD Section 13.3).

### 15.11 S33 Not found

Display-font "Page not found", one sentence, "Go to Home" primary button. Uses the app shell if the user is logged in.

---

## 16. Design Decisions Requiring Approval

| ID | Decision | Options | Recommendation | Status |
|---|---|---|---|---|
| **DD1** | Dark mode | A) Not in MVP, tokens ready · B) Build for MVP | **A** | **A**, ADR 0022 |
| **DD2** | Typefaces | A) Fraunces + DM Sans · B) DM Sans only (no serif) · C) System fonts only (fastest load) | **A**; B if the team finds the serif too decorative | **A**, ADR 0023 |
| **DD3** | Icon set | A) Lucide · B) Phosphor · C) Material Symbols | **A** | **A**, ADR 0024 |
| **DD4** | Time format | A) 12-hour · B) 24-hour · C) User setting | **A** | **A**, ADR 0025 |
| **DD5** | Brand colour | A) Curry-leaf green `#2E6A4F` · B) Alternative to be proposed | **A** | **A**, ADR 0026 |
| **DD6** | PWA app icon and splash | A) Wordmark "H" on curry-leaf green · B) Commission a simple logo | **A** for the MVP (depends on PRD D6) | **A**, ADR 0027 |
| **DD7** | Emoji in copy | A) None in UI (this document) · B) Allow in empty states, as in the PRD | **A**; update PRD copy to match | **A**, ADR 0028 |

---

## 17. Review Checklist

Use this checklist in every pull request that changes UI.

**Consistency**
- [ ] Uses only tokens from Sections 3–5 (no raw hex, sizes or spacing)
- [ ] Uses existing components from Section 7; any new pattern was added to this document first
- [ ] One primary button per view
- [ ] Fixed terminology (Section 14.3) and formats (Section 14.4)
- [ ] Status colours follow the domain mapping (Section 3.4) and always have an icon and label

**States**
- [ ] Loading, empty, filtered-empty and error states are implemented (Section 10)
- [ ] Optimistic actions roll back with an error toast on failure
- [ ] Automatic changes show the HOMI tag or linked-change toast with Undo

**Responsive**
- [ ] Works at 360 px, 768 px and 1280 px
- [ ] No horizontal page scroll; safe areas respected

**Accessibility**
- [ ] Keyboard-only walkthrough passes; focus visible everywhere
- [ ] Touch targets ≥ 44 × 44 px
- [ ] Screen-reader names for icon buttons, steppers, checkboxes and meters
- [ ] Reduced motion respected
- [ ] Automated accessibility check: no serious or critical issues

---

*End of DESIGN.md v1.0*
