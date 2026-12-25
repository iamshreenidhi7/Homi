# ADR 0034 — World recipes, nutrition and customising a recipe

- **Status:** Proposed, 26 December 2026. Built at the product owner's request; the team has not confirmed it yet.
- **Changes:** ADR 0007 (size and mix of the recipe library), PRD FR-COOK-02 and FR-COOK-10, assumption A7

## Decision

**Library.** The team still writes the recipes by hand, now 191 in 22 cuisines from every continent people live on. `CONTINENTAL` stays for general European dishes, so existing recipes and preferences keep their cuisine.

**All recipes by default.** The list no longer hides weak pantry matches. The **Only from my pantry** toggle (`availableOnly`) keeps recipes whose essential ingredients are all in stock. The household's diet is still preselected, because it says what people can eat; it is a visible chip that can be cleared. Preferred cuisines are not preselected, because they would hide most of the library.

**Nutrition.** Catalogue ingredients store nutrition per 100 g, 100 ml or piece. The server adds up a recipe and divides by its servings, so the numbers follow the customisation and custom recipes get them too. They are estimates and the UI says so. Ingredients without values count as zero, and "not more than" benefits (such as low fat) are then not claimed. High protein means at least 20 g per serving; the other thresholds are in `NutritionBenefit`.

**Customising.** Servings, spice level and up to 6 extras are chosen on the recipe page. They are saved on the meal plan, not on the recipe, so the library stays the same for everyone. The shopping list and the pantry deduction use the adjusted ingredients. Sweet dishes offer toppings instead of protein and veggies, and no spice level.

## Consequences

- One migration: more allowed cuisines, `recipes.is_sweet`, nutrition columns on `ingredients`, and `spice_level` and `extras` on `meal_plans`. Existing rows stay valid.
- The `showAll` query parameter is gone; the list needs no replacement for it.
- A new cuisine, spice level or extra needs a migration, the enum, the labels and the mock data.
- Every library recipe needs a photo of its own and a credit (ADR 0033). A test checks both.
