package com.homi.recipes.application;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import com.homi.recipes.domain.Customisation;

/** Published in the transaction by Cook this (API.md §9.2). Rules R2 (shopping) and R3 (cooking task) react. */
public record RecipeScheduled(UUID householdId, UUID userId, UUID mealPlanId, UUID recipeId, LocalDate plannedDate, LocalTime plannedTime, int servings, Customisation customisation, UUID actionBatchId) {
}
