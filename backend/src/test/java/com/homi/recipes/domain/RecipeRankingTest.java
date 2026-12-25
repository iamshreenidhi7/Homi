package com.homi.recipes.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.homi.recipes.domain.RecipeRanking.RankedRecipe;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecipeRankingTest {

    private static RankedRecipe recipe(String name, int prepMinutes, int score, boolean missingEssential, boolean expiring) {
        RecipeMatch match = new RecipeMatch(
                score, missingEssential ? List.of("Rice") : List.of(), expiring, 0, 0, List.of());
        return new RankedRecipe(UUID.randomUUID(), name, prepMinutes, match);
    }

    private static List<String> namesOf(List<RankedRecipe> ranked) {
        return ranked.stream().map(RankedRecipe::name).toList();
    }

    @Test
    void recipesMissingAnEssentialRankBelowAllOthers_FR_COOK_05() {
        RankedRecipe highButMissing = recipe("High but missing", 10, 90, true, true);
        RankedRecipe lowComplete = recipe("Low complete", 60, 45, false, false);

        assertThat(namesOf(RecipeRanking.rank(List.of(highButMissing, lowComplete))))
                .containsExactly("Low complete", "High but missing");
    }

    @Test
    void higherMatchScoreRanksHigher_FR_COOK_05() {
        assertThat(namesOf(RecipeRanking.rank(List.of(
                recipe("Seventy", 10, 70, false, true),
                recipe("Ninety", 60, 90, false, false)))))
                .containsExactly("Ninety", "Seventy");
    }

    @Test
    void expiringItemsBreakScoreTies_FR_COOK_05() {
        assertThat(namesOf(RecipeRanking.rank(List.of(
                recipe("Plain", 10, 80, false, false),
                recipe("Uses expiring", 60, 80, false, true)))))
                .containsExactly("Uses expiring", "Plain");
    }

    @Test
    void shorterPrepTimeBreaksRemainingTies_FR_COOK_05() {
        assertThat(namesOf(RecipeRanking.rank(List.of(
                recipe("Slow", 45, 80, false, false),
                recipe("Quick", 15, 80, false, false)))))
                .containsExactly("Quick", "Slow");
    }

    @Test
    void keepsRecipesThatHardlyMatchThePantry_FR_COOK_10() {
        List<RankedRecipe> recipes = List.of(recipe("Nothing at home", 10, 0, true, false),
                recipe("Some", 10, 39, false, false));

        assertThat(namesOf(RecipeRanking.rank(recipes))).containsExactly("Some", "Nothing at home");
    }
}
