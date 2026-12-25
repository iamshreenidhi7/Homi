package com.homi.recipes.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.homi.pantry.application.Unit;
import com.homi.recipes.application.RecipeIdeaService.IdeaRequest;
import com.homi.recipes.application.RecipeViews.ConfirmedDeduction;
import com.homi.recipes.application.RecipeViews.IngredientInput;
import com.homi.recipes.domain.Cuisine;
import com.homi.recipes.domain.Customisation;
import com.homi.recipes.domain.Diet;
import com.homi.recipes.domain.Difficulty;
import com.homi.recipes.domain.RecipeExtra;
import com.homi.recipes.domain.SpiceLevel;
import com.homi.recipes.application.MealType;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.annotation.Nullable;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Request bodies of API.md §8.7. Field limits follow API.md §7.6 and DATABASE.md §4.6. */
final class RecipeRequests {

    private RecipeRequests() {
    }

    record QuantityDto(@NotNull @Positive @Digits(integer = 9, fraction = 3) BigDecimal amount, @NotNull Unit unit) {
    }

    record RecipeIngredientRequest(@NotNull UUID ingredientId, @NotNull @Positive @Digits(integer = 9, fraction = 3)
            BigDecimal quantity, @NotNull Unit unit, boolean isEssential) {

        IngredientInput toInput() {
            return new IngredientInput(ingredientId, quantity, unit, isEssential);
        }
    }

    record CreateRecipeRequest(@NotBlank @Size(max = 100) String name,
            @Nullable @Size(max = 500) String description, @NotNull Cuisine cuisine, @NotNull Diet diet, @NotEmpty List<@NotNull MealType> mealTypes,
            @NotNull @Min(1) @Max(600) Integer prepMinutes, @NotNull Difficulty difficulty,
            @NotNull @Min(1) @Max(20) Integer servings,
            @NotEmpty @Size(max = 30) List<@NotBlank @Size(max = 1000) String> steps,
            @NotEmpty @Size(max = 40) List<@NotNull @Valid RecipeIngredientRequest> ingredients) {
    }

    /** All optional; without a diet the household's own is used. {@code exclude} names ideas already shown. */
    record RecipeIdeasRequest(@Nullable @Size(max = 200) String wish, @Nullable MealType mealType,
            @Nullable Diet diet, @Nullable @Min(1) @Max(600) Integer maxPrepMinutes,
            @Nullable @Size(max = 40) List<@NotNull @Size(max = 100) String> exclude) {

        IdeaRequest toRequest() {
            return new IdeaRequest(wish == null || wish.isBlank() ? null : wish.strip(), mealType, diet, maxPrepMinutes,
                    exclude == null ? List.of() : exclude);
        }
    }

    /**
     * Field-based so an absent field keeps its value while JSON {@code null} clears the description
     * ({@code Optional.empty()}, API.md §2.3). {@code version} is required (API.md §2.6).
     */
    static class UpdateRecipeRequest {

        @JsonProperty
        @NotNull
        Integer version;

        @JsonProperty
        @Size(min = 1, max = 100)
        String name;

        @JsonProperty
        Optional<@Size(max = 500) String> description;

        @JsonProperty
        Cuisine cuisine;

        @JsonProperty
        Diet diet;

        @JsonProperty
        @Size(min = 1)
        List<@NotNull MealType> mealTypes;

        @JsonProperty
        @Min(1)
        @Max(600)
        Integer prepMinutes;

        @JsonProperty
        Difficulty difficulty;

        @JsonProperty
        @Min(1)
        @Max(20)
        Integer servings;

        @JsonProperty
        @Size(min = 1, max = 30)
        List<@NotBlank @Size(max = 1000) String> steps;

        @JsonProperty
        @Size(min = 1, max = 40)
        List<@NotNull @Valid RecipeIngredientRequest> ingredients;
    }

    /** Without a spice level or extras the recipe is cooked as written (FR-COOK-13). */
    record CookRequest(@NotNull LocalDate plannedDate, @NotNull LocalTime plannedTime,
            @NotNull @Min(1) @Max(20) Integer servings, @Nullable SpiceLevel spiceLevel,
            @Nullable @Size(max = Customisation.MAX_EXTRAS) List<@NotNull RecipeExtra> extras) {

        Customisation customisation() {
            return Customisation.of(spiceLevel, extras);
        }
    }

    record DeductionDto(@NotNull UUID ingredientId, @NotNull @Valid QuantityDto quantity) {

        ConfirmedDeduction toDeduction() {
            return new ConfirmedDeduction(ingredientId, quantity.amount(), quantity.unit());
        }
    }

    /** An empty list is "Skip": the meal is marked cooked without changing the pantry. */
    record CookConfirmationRequest(@NotNull @Size(max = 40) List<@NotNull @Valid DeductionDto> deductions) {
    }
}
