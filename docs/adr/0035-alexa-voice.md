# ADR 0035 — Alexa voice commands

- **Status:** Proposed. Built on the `feature/alexa` branch at a maintainer's request, 26 December 2026. Needs team approval before it is merged.
- **Changes:** PRD §5 and §11 ("Alexa: on hold"), API.md §11.3 ("only read endpoints"), AGENTS.md §4.1 (no new modules) and US-15 (reminder offsets).

## Decision

HOMI gets a custom Alexa skill with three commands: add a reminder, add to the shopping list, and hear today's tasks.

- A new `voice` module owns the skill endpoint and account linking. It uses only the public interfaces of `tasks`, `shopping`, `pantry` and `household`.
- **Voice can create data**, not only read it. It cannot edit or delete anything.
- **Account linking** is the OAuth 2.0 authorization code grant, with HOMI as the authorization server. The user signs in to HOMI and agrees on `/link-alexa`. Alexa gets opaque tokens that work only for voice requests, never on the rest of the API.
- **Reminders** are HOMI tasks with a reminder at the due time, so US-15 gains the offset 0 ("At the time"). They arrive as HOMI notifications; the Echo does not speak them.
- Voice is off until its four `ALEXA_*` variables are set, so other environments are unaffected.

## Consequences

- Two new public endpoints. The webhook is authenticated by Amazon's signature, the token endpoint by the client secret.
- Invalid webhook requests get `400`, not the `401` of API.md §11.2: Amazon requires it. Repeated requests are harmless because each command has a unique source key, so no event IDs are stored.
- Refresh tokens are not rotated and do not expire. Amazon may retry a refresh, and losing the answer would silently unlink the user. Unlinking in Settings, changing or resetting the password, and deleting the account end them.
- Everyone who can talk to a linked Echo acts as the linked user. The consent page says so.
- The interaction model is in `docs/alexa`. It is changed there first, then pasted into the Alexa console.
