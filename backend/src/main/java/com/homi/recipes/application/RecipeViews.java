package com.homi.recipes.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.homi.pantry.application.PantryQueryService.IngredientRef;
import com.homi.pantry.application.Unit;
import com.homi.recipes.domain.AvailabilityState;
import com.homi.recipes.domain.Cuisine;
import com.homi.recipes.domain.Customisation;
import com.homi.recipes.domain.Diet;
import com.homi.recipes.domain.Difficulty;
import com.homi.recipes.domain.MealPlanStatus;
import com.homi.recipes.domain.NutritionBenefit;
import com.homi.recipes.domain.RecipeExtra;
import com.homi.recipes.domain.SpiceLevel;

import jakarta.annotation.Nullable;

/** Read models returned by the recipes services; the web layer maps them to API.md §7 schemas. */
public final class RecipeViews {

    private RecipeViews() {
    }

    /**
     * {@code RecipeCard} (API.md §7.6): what the ranked list and the morning briefing show. The base
     * {@code servings} is only part of the recipe detail.
     */
    public record RecipeCard(UUID id, String name, Cuisine cuisine, Diet diet, List<MealType> mealTypes,
            int prepMinutes, Difficulty difficulty, @JsonIgnore int servings, @Nullable String imageUrl, boolean isCustom,
            boolean isFavourite, int matchScore, List<String> missingEssential, boolean usesExpiringItems,
            int availableCount, int requiredCount, @Nullable Nutrition nutrition) {
    }

    /**
     * {@code Nutrition} (API.md §7.6): an estimate for one serving, worked out from the ingredients (FR-COOK-12).
     *
     * @param isComplete false when an ingredient has no nutrition data, so the real values are higher
     */
    public record Nutrition(int calories, double proteinG, double carbsG, double fatG, double fibreG, double ironMg,
            int calciumMg, int vitaminCMg, List<NutritionBenefit> benefits, boolean isComplete) {
    }

    /** What a member can choose for this recipe (FR-COOK-13). No spice levels for a sweet dish. */
    public record RecipeOptions(List<SpiceLevel> spiceLevels, List<ExtraOption> extras) {
    }

    public record ExtraOption(RecipeExtra extra, RecipeExtra.Kind kind, Diet diet, IngredientRef ingredient,
            BigDecimal amountPerServing, Unit unit) {
    }

    /** {@code Recipe} (API.md §7), with availability and nutrition for the servings and customisation asked for. */
    public record RecipeDetail(RecipeCard card, String description, List<String> steps, int baseServings,
            List<RecipeLine> ingredients, List<AvailabilityLine> availability, UUID createdByUserId, boolean canEdit,
            int version, Customisation customisation, RecipeOptions options) {
    }

    /** {@code RecipeIngredient} (API.md §7.6) at the recipe's base servings. */
    public record RecipeLine(IngredientRef ingredient, BigDecimal quantity, Unit unit, boolean isEssential) {
    }

    /** {@code IngredientAvailability} (API.md §7). {@code have} is null when not stocked or not convertible. */
    public record AvailabilityLine(IngredientRef ingredient, BigDecimal needed, Unit unit, BigDecimal have,
            AvailabilityState state, boolean isEssential) {
    }

    /** {@code MealPlan} (API.md §7). The cooking task ID is added by the web layer from the tasks module. */
    public record MealPlanView(UUID id, UUID recipeId, String recipeName, LocalDate plannedDate, LocalTime plannedTime,
            int servings, Customisation customisation, MealPlanStatus status, UUID createdByUserId, Instant cookedAt) {
    }

    /** {@code DeductionPreview} (API.md §7) for "Update pantry?" (S19, R4). */
    public record DeductionPreview(UUID mealPlanId, List<DeductionLine> lines) {
    }

    /**
     * One editable deduction. {@code deduct} is in the recipe's unit; {@code currentlyHave} and
     * {@code remainingAfter} are in the pantry item's unit and null when not stocked or when the
     * units cannot be converted.
     */
    public record DeductionLine(UUID pantryItemId, IngredientRef ingredient, BigDecimal deduct, Unit deductUnit,
            BigDecimal currentlyHave, BigDecimal remainingAfter, Unit pantryUnit, AvailabilityState state) {
    }

    /**
     * Filters of {@code GET /recipes}. Null or empty means "any".
     *
     * @param availableOnly only recipes whose essential ingredients are all in the pantry (FR-COOK-10)
     * @param highProtein   only recipes with the {@code HIGH_PROTEIN} benefit (FR-COOK-14)
     */
    public record RecipeFilter(MealType mealType, Diet diet, Set<Cuisine> cuisines, Integer maxPrepMinutes,
            Set<Difficulty> difficulties, boolean favouritesOnly, UUID usesIngredientId, String q, boolean availableOnly,
            boolean highProtein) {

        public RecipeFilter {
            cuisines = cuisines == null ? Set.of() : Set.copyOf(cuisines);
            difficulties = difficulties == null ? Set.of() : Set.copyOf(difficulties);
        }

        public static RecipeFilter none() {
            return new RecipeFilter(null, null, null, null, null, false, null, null, false, false);
        }
    }

    /** The writable fields of a custom recipe. Units are codes such as {@code G} (DATABASE.md §2.5). */
    public record RecipeInput(String name, String description, Cuisine cuisine, Diet diet, List<MealType> mealTypes,
            int prepMinutes, Difficulty difficulty, int servings, List<String> steps,
            List<IngredientInput> ingredients) {
    }

    public record IngredientInput(UUID ingredientId, BigDecimal quantity, Unit unit, boolean isEssential) {
    }

    /** One confirmed deduction from the "Update pantry?" screen. */
    public record ConfirmedDeduction(UUID ingredientId, BigDecimal quantity, Unit unit) {
    }
}
