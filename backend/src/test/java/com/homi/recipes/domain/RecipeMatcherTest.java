package com.homi.recipes.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecipeMatcherTest {

    private static IngredientLine line(String name, String needed, boolean essential, Stock stock) {
        return new IngredientLine(UUID.randomUUID(), name, new BigDecimal(needed), essential, stock, false);
    }

    private static IngredientLine expiringLine(String name, Stock stock) {
        return new IngredientLine(UUID.randomUUID(), name, BigDecimal.ONE, false, stock, true);
    }

    @Test
    void scoresAvailableIngredientsOverRequired_FR_COOK_03() {
        RecipeMatch match = RecipeMatcher.match(List.of(
                line("Paneer", "200", true, Stock.of(new BigDecimal("250"))),
                line("Tomato", "300", true, Stock.of(new BigDecimal("300"))),
                line("Cream", "100", false, Stock.none()),
                line("Butter", "40", false, Stock.of(new BigDecimal("10")))));

        assertThat(match.matchScore()).isEqualTo(50);
        assertThat(match.availableCount()).isEqualTo(2);
        assertThat(match.requiredCount()).isEqualTo(4);
        assertThat(match.hasAllEssentials()).isTrue();
    }

    @Test
    void countsPantryStaplesAsAvailable_FR_COOK_04() {
        RecipeMatch match = RecipeMatcher.match(List.of(
                line("Salt", "5", false, Stock.staple()),
                line("Rice", "250", true, Stock.of(new BigDecimal("1000")))));

        assertThat(match.matchScore()).isEqualTo(100);
        assertThat(match.availability()).extracting(IngredientAvailability::state)
                .containsExactly(AvailabilityState.STAPLE, AvailabilityState.AVAILABLE);
    }

    @Test
    void roundsScoreDownSoOnlyCompleteRecipesShowHundred() {
        RecipeMatch match = RecipeMatcher.match(List.of(
                line("A", "1", false, Stock.of(BigDecimal.ONE)),
                line("B", "1", false, Stock.of(BigDecimal.ONE)),
                line("C", "1", false, Stock.none())));

        assertThat(match.matchScore()).isEqualTo(66);
    }

    @Test
    void listsEssentialIngredientsThatAreMissingOrNotEnough_FR_COOK_05() {
        RecipeMatch match = RecipeMatcher.match(List.of(
                line("Chicken", "750", true, Stock.of(new BigDecimal("500"))),
                line("Rice", "500", true, Stock.none()),
                line("Mint", "20", false, Stock.none())));

        assertThat(match.missingEssential()).containsExactly("Chicken", "Rice");
        assertThat(match.hasAllEssentials()).isFalse();
    }

    @Test
    void classifiesEachIngredient_FR_COOK_07() {
        RecipeMatch match = RecipeMatcher.match(List.of(
                line("Enough", "2", false, Stock.of(new BigDecimal("2"))),
                line("Short", "2", false, Stock.of(BigDecimal.ONE)),
                line("Zero", "2", false, Stock.of(BigDecimal.ZERO)),
                line("Absent", "2", false, Stock.none()),
                line("Odd unit", "2", false, Stock.unitMismatch())));

        assertThat(match.availability()).extracting(IngredientAvailability::state).containsExactly(
                AvailabilityState.AVAILABLE,
                AvailabilityState.NOT_ENOUGH,
                AvailabilityState.MISSING,
                AvailabilityState.MISSING,
                AvailabilityState.CHECK_QUANTITY);
    }

    @Test
    void unitMismatchCountsAsAvailableAndIsNotAMissingEssential() {
        RecipeMatch match = RecipeMatcher.match(List.of(line("Ghee", "1", true, Stock.unitMismatch())));

        assertThat(match.matchScore()).isEqualTo(100);
        assertThat(match.missingEssential()).isEmpty();
    }

    @Test
    void flagsRecipesUsingExpiringItems_FR_COOK_05() {
        RecipeMatch match = RecipeMatcher.match(List.of(
                line("Rice", "1", false, Stock.of(BigDecimal.ONE)),
                expiringLine("Spinach", Stock.of(BigDecimal.ONE))));

        assertThat(match.usesExpiringItems()).isTrue();
    }

    @Test
    void suggestsOnlyRecipesFromFortyPercentUp_FR_COOK_10() {
        RecipeMatch forty = RecipeMatcher.match(List.of(
                line("A", "1", false, Stock.staple()),
                line("B", "1", false, Stock.staple()),
                line("C", "1", false, Stock.none()),
                line("D", "1", false, Stock.none()),
                line("E", "1", false, Stock.none())));
        RecipeMatch belowForty = RecipeMatcher.match(List.of(
                line("A", "1", false, Stock.staple()),
                line("B", "1", false, Stock.none()),
                line("C", "1", false, Stock.none())));

        assertThat(forty.matchScore()).isEqualTo(40);
        assertThat(forty.isGoodSuggestion()).isTrue();
        assertThat(belowForty.isGoodSuggestion()).isFalse();
    }

    @Test
    void recipeWithoutIngredientsScoresZero() {
        assertThat(RecipeMatcher.match(List.of()).matchScore()).isZero();
    }
}
