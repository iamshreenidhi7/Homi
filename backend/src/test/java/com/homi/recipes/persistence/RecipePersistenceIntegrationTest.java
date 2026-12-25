package com.homi.recipes.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.homi.database.PostgresIntegrationTest;
import com.homi.database.TestHouseholds;
import com.homi.recipes.domain.Cuisine;
import com.homi.recipes.domain.Customisation;
import com.homi.recipes.domain.Diet;
import com.homi.recipes.domain.Difficulty;
import com.homi.recipes.domain.MealPlan;
import com.homi.recipes.domain.MealPlanStatus;
import com.homi.recipes.application.MealType;
import com.homi.recipes.domain.Recipe;
import com.homi.recipes.domain.RecipeExtra;
import com.homi.recipes.domain.RecipeIngredient;
import com.homi.recipes.domain.SpiceLevel;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class RecipePersistenceIntegrationTest extends PostgresIntegrationTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 15);

    @Autowired private JdbcClient jdbc;
    @Autowired private EntityManager entityManager;
    @Autowired private RecipeRepository recipes;
    @Autowired private MealPlanRepository mealPlans;

    private TestHouseholds.Created home;
    private TestHouseholds.Created otherHome;

    @BeforeEach
    void createHouseholds() {
        home = TestHouseholds.create(jdbc);
        otherHome = TestHouseholds.create(jdbc);
    }

    @Test
    void savesACustomRecipeWithItsIngredients() {
        Recipe recipe = customRecipe(home);
        flushAndClear();

        Recipe loaded = recipes.findByIdAndHouseholdId(recipe.getId(), home.householdId()).orElseThrow();
        assertThat(loaded.getMealTypes()).containsExactly(MealType.BREAKFAST, MealType.SNACK);
        assertThat(loaded.getSteps()).hasSize(2);
        assertThat(loaded.getIngredients()).extracting(RecipeIngredient::getUnit).containsExactlyInAnyOrder("G", "PCS");
        assertThat(loaded.getIngredients()).filteredOn(RecipeIngredient::isEssential).hasSize(1);
    }

    @Test
    void customRecipesAreVisibleOnlyToTheirHousehold() {
        Recipe recipe = customRecipe(home);
        flushAndClear();

        assertThat(recipes.findVisible(recipe.getId(), otherHome.householdId())).isEmpty();
        assertThat(recipes.findByIdAndHouseholdId(recipe.getId(), otherHome.householdId())).isEmpty();
        assertThat(recipes.findAllVisibleWithIngredients(otherHome.householdId()))
                .noneMatch(visible -> visible.getId().equals(recipe.getId()));
    }

    @Test
    void everyHouseholdSeesTheSystemRecipesWithIngredients() {
        customRecipe(home);
        flushAndClear();

        List<Recipe> visible = recipes.findAllVisibleWithIngredients(home.householdId());

        assertThat(visible).filteredOn(Recipe::isSystem).hasSizeBetween(150, 200)
                .allSatisfy(recipe -> assertThat(recipe.getIngredients()).isNotEmpty());
        assertThat(visible).filteredOn(recipe -> !recipe.isSystem()).hasSize(1);
    }

    @Test
    void systemRecipesAreReadOnly() {
        Recipe system = recipes.findAllVisibleWithIngredients(home.householdId()).stream()
                .filter(Recipe::isSystem).findFirst().orElseThrow();

        assertThatThrownBy(() -> system.replaceIngredients(List.of())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void replacingIngredientsRemovesTheOldLines() {
        Recipe recipe = customRecipe(home);
        flushAndClear();

        Recipe loaded = recipes.findByIdAndHouseholdId(recipe.getId(), home.householdId()).orElseThrow();
        loaded.replaceIngredients(List.of(line("tomato", "100", "G", true)));
        flushAndClear();

        assertThat(recipes.findByIdAndHouseholdId(recipe.getId(), home.householdId()).orElseThrow().getIngredients())
                .hasSize(1);
    }

    @Test
    void mealPlanIsPlannedThenCookedAndFoundByDate() {
        Recipe recipe = customRecipe(home);
        MealPlan plan = mealPlans.save(new MealPlan(home.householdId(), recipe, TODAY, MealType.DINNER.defaultTime(), 3,
                new Customisation(SpiceLevel.HOT, List.of(RecipeExtra.PANEER, RecipeExtra.SPINACH)), home.userId()));
        flushAndClear();

        MealPlan loaded = mealPlans.findByIdAndHouseholdId(plan.getId(), home.householdId()).orElseThrow();
        loaded.markCooked(Instant.parse("2027-01-15T15:00:00Z"));
        flushAndClear();

        assertThat(mealPlans.findByHouseholdIdAndPlannedDateBetweenOrderByPlannedDateAscPlannedTimeAsc(
                home.householdId(), TODAY, TODAY))
                .singleElement()
                .satisfies(found -> {
                    assertThat(found.getStatus()).isEqualTo(MealPlanStatus.COOKED);
                    assertThat(found.getRecipeName()).isEqualTo("Test omelette");
                    assertThat(found.getPlannedTime()).isEqualTo(LocalTime.of(20, 0));
                    assertThat(found.getCustomisation()).isEqualTo(
                            new Customisation(SpiceLevel.HOT, List.of(RecipeExtra.PANEER, RecipeExtra.SPINACH)));
                });
        assertThat(mealPlans.findByIdAndHouseholdId(plan.getId(), otherHome.householdId())).isEmpty();
    }

    @Test
    void aCookedMealCannotBeCancelled() {
        MealPlan plan = new MealPlan(home.householdId(), customRecipe(home), TODAY, LocalTime.NOON, 2,
                Customisation.NONE, home.userId());
        plan.markCooked(Instant.now());

        assertThatThrownBy(plan::cancel).isInstanceOf(IllegalStateException.class);
    }

    private Recipe customRecipe(TestHouseholds.Created household) {
        Recipe recipe = new Recipe(household.householdId(), household.userId(), new Recipe.Details(
                "Test omelette", null, Cuisine.CONTINENTAL, Diet.EGGETARIAN, List.of(MealType.BREAKFAST, MealType.SNACK),
                15, Difficulty.EASY, 2, List.of("Beat the eggs.", "Cook in a hot pan.")));
        recipe.replaceIngredients(List.of(line("eggs", "3", "PCS", true), line("onion", "50", "G", false)));
        return recipes.save(recipe);
    }

    private Recipe.Line line(String seedKey, String quantity, String unit, boolean essential) {
        return new Recipe.Line(TestHouseholds.systemIngredient(jdbc, seedKey), new BigDecimal(quantity), unit, essential);
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
