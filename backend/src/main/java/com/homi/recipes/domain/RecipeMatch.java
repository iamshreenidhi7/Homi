package com.homi.recipes.domain;

import java.util.List;

/**
 * Result of matching one recipe against the pantry (FR-COOK-03 to FR-COOK-07).
 *
 * @param matchScore       0–100, rounded down so 100 always means "everything available"
 * @param missingEssential names of essential ingredients that are missing or not enough
 */
public record RecipeMatch(
        int matchScore,
        List<String> missingEssential,
        boolean usesExpiringItems,
        int availableCount,
        int requiredCount,
        List<IngredientAvailability> availability) {

    /** HOMI itself only suggests recipes with at least this match score (morning briefing). */
    public static final int MIN_SUGGESTED_MATCH_SCORE = 40;

    public RecipeMatch {
        missingEssential = List.copyOf(missingEssential);
        availability = List.copyOf(availability);
    }

    public boolean hasAllEssentials() {
        return missingEssential.isEmpty();
    }

    public boolean isGoodSuggestion() {
        return matchScore >= MIN_SUGGESTED_MATCH_SCORE;
    }
}
