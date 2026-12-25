# ADR 0007 — D8: Recipe data is written and seeded by the team

- **Status:** Accepted by the decision owner (Person 3), 10 December 2026. Confirmed by the team, 25 December 2026 (consulted: team).
- **Decides:** PRD §14 D8
- **Changed by:** ADR 0034 (size and mix of the library)

## Decision

Option **A**: the team writes the system recipe library by hand (at least 60 recipes, about 60% Indian, the rest Indo-Chinese, Italian, Mexican and Continental) in `backend/src/main/resources/db/seed/R__seed_recipes.sql`.

## Consequences

- Full control over units and essential flags, so every recipe ingredient's unit is convertible to the ingredient's canonical unit (checked by a test).
- No licence review needed. Recipe text is original.
- Images are not seeded; the UI shows the fallback (DESIGN §6.3). (Changed by ADR 0033: photos ship with the frontend.)
