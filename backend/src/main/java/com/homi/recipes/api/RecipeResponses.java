package com.homi.recipes.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import com.homi.common.web.UserRef;
import com.homi.pantry.application.PantryQueryService.IngredientRef;
import com.homi.pantry.application.Unit;
import com.homi.recipes.application.RecipeIdeaGenerator.Draft;
import com.homi.recipes.application.RecipeIdeaService.Idea;
import com.homi.recipes.application.RecipeViews.AvailabilityLine;
import com.homi.recipes.application.RecipeViews.DeductionLine;
import com.homi.recipes.application.RecipeViews.DeductionPreview;
import com.homi.recipes.application.RecipeViews.MealPlanView;
import com.homi.recipes.application.RecipeViews.Nutrition;
import com.homi.recipes.application.RecipeViews.RecipeCard;
import com.homi.recipes.application.RecipeViews.RecipeDetail;
import com.homi.recipes.application.RecipeViews.RecipeLine;
import com.homi.recipes.application.RecipeViews.RecipeOptions;
import com.homi.recipes.domain.AvailabilityState;
import com.homi.recipes.domain.Cuisine;
import com.homi.recipes.domain.Diet;
import com.homi.recipes.domain.Difficulty;
import com.homi.recipes.domain.MealPlanStatus;
import com.homi.recipes.domain.RecipeExtra;
import com.homi.recipes.domain.SpiceLevel;
import com.homi.recipes.application.MealType;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.homi.common.web.ActionResult;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.function.Function;

/** Response bodies of API.md §7.6. */
final class RecipeResponses {

    private RecipeResponses() {
    }

    record Quantity(BigDecimal amount, Unit unit) {

        static Quantity of(BigDecimal amount, Unit unit) {
            return amount == null || unit == null ? null : new Quantity(amount, unit);
        }
    }

    @Schema(name = "RecipeIngredient")
    record RecipeIngredientResponse(IngredientRef ingredient, BigDecimal quantity, Unit unit, boolean isEssential) {

        static RecipeIngredientResponse from(RecipeLine line) {
            return new RecipeIngredientResponse(line.ingredient(), line.quantity(), line.unit(), line.isEssential());
        }
    }

    @Schema(name = "IngredientAvailability")
    record AvailabilityResponse(IngredientRef ingredient, Quantity needed, @Nullable Quantity have, AvailabilityState state,
            boolean isEssential) {

        static AvailabilityResponse from(AvailabilityLine line) {
            return new AvailabilityResponse(line.ingredient(), Quantity.of(line.needed(), line.unit()),
                    Quantity.of(line.have(), line.unit()), line.state(), line.isEssential());
        }
    }

    /** API.md §7.6 {@code Recipe}: every {@code RecipeCard} field plus the detail. */
    @Schema(name = "Recipe")
    record RecipeResponse(UUID id, String name, Cuisine cuisine, Diet diet, List<MealType> mealTypes,
            int prepMinutes, Difficulty difficulty, @Nullable String imageUrl, boolean isCustom, boolean isFavourite,
            int matchScore, List<String> missingEssential, boolean usesExpiringItems, int availableCount,
            int requiredCount, @Nullable String description, int servings, List<String> steps,
            List<RecipeIngredientResponse> ingredients, List<AvailabilityResponse> availability,
            @Nullable UserRef createdBy, boolean canEdit, int version, @Nullable Nutrition nutrition,
            SpiceLevel spiceLevel, List<RecipeExtra> extras, RecipeOptions options) {

        static RecipeResponse from(RecipeDetail detail, Function<UUID, UserRef> members) {
            RecipeCard card = detail.card();
            return new RecipeResponse(card.id(), card.name(), card.cuisine(), card.diet(), card.mealTypes(),
                    card.prepMinutes(), card.difficulty(), card.imageUrl(), card.isCustom(), card.isFavourite(),
                    card.matchScore(), card.missingEssential(), card.usesExpiringItems(), card.availableCount(),
                    card.requiredCount(), detail.description(), detail.baseServings(), detail.steps(),
                    detail.ingredients().stream().map(RecipeIngredientResponse::from).toList(),
                    detail.availability().stream().map(AvailabilityResponse::from).toList(),
                    card.isCustom() ? members.apply(detail.createdByUserId()) : null, detail.canEdit(),
                    detail.version(), card.nutrition(), detail.customisation().spiceLevel(),
                    detail.customisation().extras(), detail.options());
        }
    }

    /** {@code ingredient} is null when the household has to add it to the catalogue first. */
    @Schema(name = "RecipeIdeaIngredient")
    record RecipeIdeaIngredientResponse(String name, @Nullable IngredientRef ingredient, BigDecimal quantity, Unit unit,
            boolean isEssential, AvailabilityState state) {
    }

    @Schema(name = "RecipeIdea")
    record RecipeIdeaResponse(String name, String description, Cuisine cuisine, Diet diet, List<MealType> mealTypes,
            int prepMinutes, Difficulty difficulty, int servings, List<String> steps,
            List<RecipeIdeaIngredientResponse> ingredients) {
    }

    /** API.md §8.7 {@code POST /recipes/ideas}: AI suggestions, not saved (ADR 0032). */
    @Schema(name = "RecipeIdeas")
    record RecipeIdeasResponse(List<RecipeIdeaResponse> ideas) {

        static RecipeIdeasResponse from(List<Idea> ideas) {
            return new RecipeIdeasResponse(ideas.stream().map(idea -> {
                Draft recipe = idea.recipe();
                return new RecipeIdeaResponse(recipe.name().strip(), recipe.description().strip(), recipe.cuisine(),
                        recipe.diet(), recipe.mealTypes().stream().distinct().toList(), recipe.prepMinutes(),
                        recipe.difficulty(), recipe.servings(), recipe.steps(),
                        idea.lines().stream().map(line -> new RecipeIdeaIngredientResponse(
                                line.ingredient() == null ? line.line().name() : line.ingredient().name(),
                                line.ingredient(), line.line().quantity(), line.line().unit(),
                                line.line().isEssential(), line.state())).toList());
            }).toList());
        }
    }

    /** API.md §8.7: the {@code Recipe}, plus {@code warnings}: empty unless the photo store failed. */
    @Schema(name = "RecipePhotoResponse")
    record RecipePhotoResponse(@JsonUnwrapped RecipeResponse recipe, List<ActionResult.Warning> warnings) {
    }

    /**
     * API.md §7.6 {@code MealPlan}. {@code cookingTaskId} is the task rule R3 created, for the member
     * who owns it; null for everyone else, because personal tasks are private (ADR 0016).
     */
    @Schema(name = "MealPlan")
    record MealPlanResponse(UUID id, @Nullable UUID recipeId, String recipeName, LocalDate plannedDate,
            LocalTime plannedTime, int servings, SpiceLevel spiceLevel, List<RecipeExtra> extras,
            MealPlanStatus status, @Nullable UUID cookingTaskId,
            UserRef createdBy, @Nullable Instant cookedAt) {

        static MealPlanResponse from(MealPlanView view, UUID cookingTaskId, Function<UUID, UserRef> members) {
            return new MealPlanResponse(view.id(), view.recipeId(), view.recipeName(), view.plannedDate(),
                    view.plannedTime(), view.servings(), view.customisation().spiceLevel(),
                    view.customisation().extras(), view.status(), cookingTaskId,
                    members.apply(view.createdByUserId()), view.cookedAt());
        }
    }

    @Schema(name = "DeductionLine")
    record DeductionLineResponse(@Nullable UUID pantryItemId, IngredientRef ingredient, Quantity deduct,
            @Nullable Quantity currentlyHave, @Nullable Quantity remainingAfter, AvailabilityState state) {

        static DeductionLineResponse from(DeductionLine line) {
            return new DeductionLineResponse(line.pantryItemId(), line.ingredient(),
                    Quantity.of(line.deduct(), line.deductUnit()), Quantity.of(line.currentlyHave(), line.pantryUnit()),
                    Quantity.of(line.remainingAfter(), line.pantryUnit()), line.state());
        }
    }

    @Schema(name = "DeductionPreview")
    record DeductionPreviewResponse(UUID mealPlanId, List<DeductionLineResponse> lines) {

        static DeductionPreviewResponse from(DeductionPreview preview) {
            return new DeductionPreviewResponse(preview.mealPlanId(),
                    preview.lines().stream().map(DeductionLineResponse::from).toList());
        }
    }
}
