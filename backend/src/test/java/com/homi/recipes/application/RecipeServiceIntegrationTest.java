package com.homi.recipes.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.homi.common.error.ErrorCode;
import com.homi.common.error.HomiException;
import com.homi.database.PostgresIntegrationTest;
import com.homi.database.TestHouseholds;
import com.homi.pantry.application.PantryCommandService;
import com.homi.pantry.application.PantryChangeReason;
import com.homi.pantry.application.Unit;
import com.homi.recipes.application.RecipeViews.ConfirmedDeduction;
import com.homi.recipes.application.RecipeViews.DeductionLine;
import com.homi.recipes.application.RecipeViews.IngredientInput;
import com.homi.recipes.application.RecipeViews.MealPlanView;
import com.homi.recipes.application.RecipeViews.RecipeCard;
import com.homi.recipes.application.RecipeViews.RecipeDetail;
import com.homi.recipes.application.RecipeViews.RecipeFilter;
import com.homi.recipes.application.RecipeViews.RecipeInput;
import com.homi.recipes.domain.AvailabilityState;
import com.homi.recipes.domain.Cuisine;
import com.homi.recipes.domain.Customisation;
import com.homi.recipes.domain.Diet;
import com.homi.recipes.domain.Difficulty;
import com.homi.recipes.domain.MealPlanStatus;
import com.homi.recipes.domain.NutritionBenefit;
import com.homi.recipes.domain.RecipeExtra;
import com.homi.recipes.domain.SpiceLevel;
import com.homi.shopping.application.ShoppingCommandService;
import com.homi.shopping.application.ShoppingSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.annotation.Transactional;

@Transactional
@RecordApplicationEvents
class RecipeServiceIntegrationTest extends PostgresIntegrationTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 15);

    @Autowired private JdbcClient jdbc;
    @Autowired private RecipeService recipes;
    @Autowired private PantryCommandService pantry;
    @Autowired private ShoppingCommandService shopping;
    @Autowired private ApplicationEvents events;

    private TestHouseholds.Created home;
    private UUID rice;
    private UUID onion;
    private UUID paneer;
    private UUID tomato;
    private UUID salt;

    @BeforeEach
    void createHousehold() {
        home = TestHouseholds.create(jdbc);
        rice = TestHouseholds.systemIngredient(jdbc, "rice");
        onion = TestHouseholds.systemIngredient(jdbc, "onion");
        paneer = TestHouseholds.systemIngredient(jdbc, "paneer");
        tomato = TestHouseholds.systemIngredient(jdbc, "tomato");
        salt = TestHouseholds.systemIngredient(jdbc, "salt");
        jdbc.sql("INSERT INTO household_pantry_staples (household_id, ingredient_id) VALUES (?, ?)")
                .params(home.householdId(), salt).update();
    }

    @Test
    void listsEveryRecipeAndNarrowsToThePantryOnRequest_FR_COOK_10() {
        UUID riceDish = create("Zz test rice", List.of(line(rice, "200", Unit.G, true), line(onion, "100", Unit.G, false)));
        UUID paneerDish = create("Zz test paneer", List.of(line(paneer, "200", Unit.G, true), line(tomato, "100", Unit.G, false)));
        stock(rice, "1", Unit.KG);
        stock(onion, "500", Unit.G);

        List<RecipeCard> all = recipes.list(home.householdId(), home.userId(), filter("zz test"), TODAY);
        List<RecipeCard> fromPantry = recipes.list(home.householdId(), home.userId(), new RecipeFilter(null, null, null, null, null,
                false, null, "zz test", true, false), TODAY);

        assertThat(all).extracting(RecipeCard::id).containsExactly(riceDish, paneerDish);
        assertThat(all.get(0).matchScore()).isEqualTo(100);
        assertThat(all.get(1).missingEssential()).containsExactly("Paneer");
        assertThat(fromPantry).extracting(RecipeCard::id).containsExactly(riceDish);
    }

    @Test
    void staplesCountAsAvailable() {
        create("Zz test salted rice", List.of(line(rice, "200", Unit.G, true), line(salt, "5", Unit.G, false)));

        assertThat(recipes.list(home.householdId(), home.userId(), filter("zz test"), TODAY))
                .singleElement().satisfies(card -> assertThat(card.matchScore()).isEqualTo(50));
    }

    @Test
    void detailScalesToTheRequestedServingsAndShowsWhatTheHouseholdHas() {
        UUID dish = create("Zz test rice", List.of(line(rice, "200", Unit.G, true)));
        stock(rice, "300", Unit.G);

        RecipeDetail detail = recipes.detail(home.householdId(), home.userId(), false, dish, 4, TODAY);

        assertThat(detail.availability()).singleElement().satisfies(line -> {
            assertThat(line.needed()).isEqualByComparingTo("400");
            assertThat(line.have()).isEqualByComparingTo("300");
            assertThat(line.state()).isEqualTo(AvailabilityState.NOT_ENOUGH);
        });
        assertThat(detail.canEdit()).isTrue();
    }

    @Test
    void cookThisSavesThePlanAndPublishesRecipeScheduled() {
        UUID dish = create("Zz test rice", List.of(line(rice, "200", Unit.G, true)));

        MealPlanView plan = recipes.cookThis(home.householdId(), home.userId(), dish, TODAY.plusDays(1),
                MealType.DINNER.defaultTime(), 3, Customisation.NONE, null, TODAY);

        assertThat(plan.status()).isEqualTo(MealPlanStatus.PLANNED);
        assertThat(events.stream(RecipeScheduled.class)).singleElement()
                .satisfies(event -> assertThat(event.mealPlanId()).isEqualTo(plan.id()));
        assertErrorCode(() -> recipes.cookThis(home.householdId(), home.userId(), dish, TODAY.plusDays(14),
                LocalTime.NOON, 2, Customisation.NONE, null, TODAY), ErrorCode.VALIDATION_FAILED);
        assertErrorCode(() -> recipes.mealPlans(home.householdId(), TODAY, TODAY.plusDays(14), null),
                ErrorCode.VALIDATION_FAILED);
        assertThat(recipes.mealPlans(home.householdId(), TODAY, TODAY.plusDays(13), null)).hasSize(1);
    }

    @Test
    void cancellingRemovesTheMealsShoppingContributionsOnce() {
        UUID dish = create("Zz test paneer", List.of(line(paneer, "200", Unit.G, true)));
        MealPlanView plan = recipes.cookThis(home.householdId(), home.userId(), dish, TODAY, LocalTime.of(20, 0), 2,
                Customisation.NONE, null, TODAY);
        shopping.addOrMerge(home.householdId(), null, ShoppingCommandService.AddRequest.ingredient(paneer,
                new BigDecimal("200"), Unit.G, ShoppingSource.RECIPE, plan.id(), "R2:test:" + plan.id()));

        recipes.cancel(home.householdId(), plan.id(), null);

        assertThat(shopping.countOpen(home.householdId())).isZero();
        assertThat(events.stream(MealPlanCancelled.class)).hasSize(1);
        assertErrorCode(() -> recipes.cancel(home.householdId(), plan.id(), null), ErrorCode.INVALID_STATE);
    }

    @Test
    void deductionPreviewLeavesOutStaplesAndShowsWhatRemains() {
        UUID dish = create("Zz test rice", List.of(line(rice, "200", Unit.G, true), line(salt, "5", Unit.G, false),
                line(onion, "100", Unit.G, false)));
        stock(rice, "1", Unit.KG);
        MealPlanView plan = recipes.cookThis(home.householdId(), home.userId(), dish, TODAY, LocalTime.NOON, 2, Customisation.NONE, null, TODAY);

        List<DeductionLine> lines = recipes.deductionPreview(home.householdId(), plan.id(), TODAY).lines();

        assertThat(lines).extracting(line -> line.ingredient().name()).containsExactly("Rice", "Onion");
        assertThat(lines.get(0).currentlyHave()).isEqualByComparingTo("1");
        assertThat(lines.get(0).remainingAfter()).isEqualByComparingTo("0.8");
        assertThat(lines.get(0).pantryUnit()).isEqualTo(Unit.KG);
        assertThat(lines.get(1).pantryItemId()).isNull();
        assertThat(lines.get(1).state()).isEqualTo(AvailabilityState.MISSING);
    }

    @Test
    void confirmingCookedMarksThePlanAndPublishesTheDeductionsOnce() {
        UUID dish = create("Zz test rice", List.of(line(rice, "200", Unit.G, true)));
        MealPlanView plan = recipes.cookThis(home.householdId(), home.userId(), dish, TODAY, LocalTime.NOON, 2, Customisation.NONE, null, TODAY);

        MealPlanView cooked = recipes.confirmCooked(home.householdId(), home.userId(), plan.id(),
                List.of(new ConfirmedDeduction(rice, new BigDecimal("200"), Unit.G)), null);

        assertThat(cooked.status()).isEqualTo(MealPlanStatus.COOKED);
        assertThat(cooked.cookedAt()).isNotNull();
        assertThat(events.stream(MealCookedConfirmed.class)).singleElement()
                .satisfies(event -> assertThat(event.deductions()).hasSize(1));
        assertErrorCode(() -> recipes.confirmCooked(home.householdId(), home.userId(), plan.id(), List.of(), null),
                ErrorCode.INVALID_STATE);
    }

    @Test
    void editingChecksVersionRightsAndSystemRecipes() {
        UUID dish = create("Zz test rice", List.of(line(rice, "200", Unit.G, true)));
        RecipeDetail before = recipes.detail(home.householdId(), home.userId(), false, dish, null, TODAY);
        UUID systemRecipe = jdbc.sql("SELECT id FROM recipes WHERE seed_key = 'dal_tadka'").query(UUID.class).single();
        UUID someoneElse = UUID.randomUUID();

        RecipeDetail after = recipes.update(home.householdId(), home.userId(), false, dish, before.version(),
                input("Zz test rice, more", List.of(line(rice, "300", Unit.G, true))), TODAY);

        assertThat(after.availability()).singleElement()
                .satisfies(line -> assertThat(line.needed()).isEqualByComparingTo("300"));
        assertErrorCode(() -> recipes.update(home.householdId(), home.userId(), false, dish, before.version(),
                input("Stale", List.of(line(rice, "1", Unit.G, true))), TODAY), ErrorCode.STALE_VERSION);
        assertErrorCode(() -> recipes.update(home.householdId(), someoneElse, false, dish, after.version(),
                input("Not mine", List.of(line(rice, "1", Unit.G, true))), TODAY), ErrorCode.FORBIDDEN_ACTION);
        assertErrorCode(() -> recipes.update(home.householdId(), home.userId(), true, systemRecipe, 0,
                input("Mine now", List.of(line(rice, "1", Unit.G, true))), TODAY), ErrorCode.SYSTEM_RECIPE_READ_ONLY);
    }

    @Test
    void deletingARecipeWithPlannedMealsNeedsConfirmation() {
        UUID dish = create("Zz test rice", List.of(line(rice, "200", Unit.G, true)));
        MealPlanView plan = recipes.cookThis(home.householdId(), home.userId(), dish, TODAY, LocalTime.NOON, 2, Customisation.NONE, null, TODAY);

        assertErrorCode(() -> recipes.delete(home.householdId(), home.userId(), false, dish, false, null), ErrorCode.IN_USE);
        recipes.delete(home.householdId(), home.userId(), false, dish, true, null);

        assertThat(recipes.mealPlans(home.householdId(), TODAY, TODAY, Set.of(MealPlanStatus.CANCELLED)))
                .singleElement().satisfies(cancelled -> {
                    assertThat(cancelled.id()).isEqualTo(plan.id());
                    assertThat(cancelled.recipeId()).isNull();
                });
    }

    @Test
    void dietFilterIncludesStricterDiets() {
        assertThat(Diet.VEGAN.suits(Diet.VEGETARIAN)).isTrue();
        assertThat(Diet.EGGETARIAN.suits(Diet.VEGETARIAN)).isFalse();
        assertThat(Diet.VEGETARIAN.suits(Diet.NON_VEGETARIAN)).isTrue();
    }

    @Test
    void customisationChangesTheIngredientsDietAndNutrition_FR_COOK_13() {
        UUID chilli = TestHouseholds.systemIngredient(jdbc, "green_chilli");
        UUID dish = create("Zz test rice", List.of(line(rice, "200", Unit.G, true), line(chilli, "10", Unit.G, false)));
        RecipeDetail plain = recipes.detail(home.householdId(), home.userId(), false, dish, 4, TODAY);

        RecipeDetail custom = recipes.detail(home.householdId(), home.userId(), false, dish, 4,
                new Customisation(SpiceLevel.EXTRA_HOT, List.of(RecipeExtra.CHICKEN_BREAST)), TODAY);

        assertThat(needed(plain)).containsExactly("Rice 400", "Green chilli 20");
        assertThat(needed(custom)).containsExactly("Rice 400", "Green chilli 40", "Chicken breast 300");
        assertThat(custom.card().diet()).isEqualTo(Diet.NON_VEGETARIAN);
        assertThat(custom.card().nutrition().proteinG()).isGreaterThan(plain.card().nutrition().proteinG() + 15);
        assertThat(custom.ingredients()).hasSize(2);
        assertThat(plain.options().spiceLevels()).containsExactly(SpiceLevel.values());
        assertThat(plain.options().extras()).extracting(option -> option.extra().kind())
                .containsOnly(RecipeExtra.Kind.PROTEIN, RecipeExtra.Kind.VEGETABLE);
    }

    @Test
    void anExtraTheRecipeAlreadyUsesIsAddedToItsLine_FR_COOK_13() {
        UUID dish = create("Zz test paneer", List.of(line(paneer, "200", Unit.G, true)));

        RecipeDetail custom = recipes.detail(home.householdId(), home.userId(), false, dish, 2,
                new Customisation(SpiceLevel.HOT, List.of(RecipeExtra.PANEER)), TODAY);

        assertThat(needed(custom)).containsExactly("Paneer 300", "Red chilli powder 2");
        assertThat(custom.options().spiceLevels()).doesNotContain(SpiceLevel.MILD);
    }

    @Test
    void sweetDishesTakeToppingsAndNoChilli_FR_COOK_13() {
        UUID kheer = jdbc.sql("SELECT id FROM recipes WHERE seed_key = 'rice_kheer'").query(UUID.class).single();

        RecipeDetail detail = recipes.detail(home.householdId(), home.userId(), false, kheer, null, TODAY);

        assertThat(detail.options().spiceLevels()).isEmpty();
        assertThat(detail.options().extras()).isNotEmpty()
                .allSatisfy(option -> assertThat(option.extra().kind()).isEqualTo(RecipeExtra.Kind.TOPPING));
        assertErrorCode(() -> recipes.cookThis(home.householdId(), home.userId(), kheer, TODAY, LocalTime.NOON, 2,
                new Customisation(SpiceLevel.HOT, List.of()), null, TODAY), ErrorCode.VALIDATION_FAILED);
        assertErrorCode(() -> recipes.detail(home.householdId(), home.userId(), false, kheer, 2,
                new Customisation(SpiceLevel.REGULAR, List.of(RecipeExtra.PRAWNS)), TODAY), ErrorCode.VALIDATION_FAILED);
    }

    @Test
    void theDeductionPreviewFollowsTheCustomisation_FR_COOK_13() {
        UUID dish = create("Zz test rice", List.of(line(rice, "200", Unit.G, true)));
        MealPlanView plan = recipes.cookThis(home.householdId(), home.userId(), dish, TODAY, LocalTime.NOON, 2,
                new Customisation(SpiceLevel.REGULAR, List.of(RecipeExtra.PANEER)), null, TODAY);

        assertThat(recipes.deductionPreview(home.householdId(), plan.id(), TODAY).lines())
                .extracting(line -> line.ingredient().name() + " " + line.deduct().stripTrailingZeros().toPlainString())
                .containsExactly("Rice 200", "Paneer 100");
        assertThat(events.stream(RecipeScheduled.class)).singleElement()
                .satisfies(event -> assertThat(event.customisation().extras()).containsExactly(RecipeExtra.PANEER));
    }

    @Test
    void highProteinFilterKeepsOnlyHighProteinRecipes_FR_COOK_14() {
        List<RecipeCard> all = recipes.list(home.householdId(), home.userId(), RecipeFilter.none(), TODAY);
        List<RecipeCard> highProtein = recipes.list(home.householdId(), home.userId(),
                new RecipeFilter(null, null, null, null, null, false, null, null, false, true), TODAY);

        assertThat(highProtein).hasSizeBetween(20, all.size() - 20).allSatisfy(card -> {
            assertThat(card.nutrition().proteinG()).isGreaterThanOrEqualTo(20);
            assertThat(card.nutrition().benefits()).contains(NutritionBenefit.HIGH_PROTEIN);
        });
    }

    @Test
    void unknownIngredientsMakeTheNutritionAnEstimateFromTheRest_FR_COOK_12() {
        UUID unknown = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO ingredients (id, household_id, name, category, canonical_unit)
                VALUES (?, ?, 'Zz home spice', 'SPICES', 'G')""").params(unknown, home.householdId()).update();
        UUID partly = create("Zz test partly", List.of(line(tomato, "100", Unit.G, true), line(unknown, "5", Unit.G, false)));
        UUID nothing = create("Zz test nothing", List.of(line(unknown, "5", Unit.G, true)));

        var nutrition = recipes.detail(home.householdId(), home.userId(), false, partly, null, TODAY).card().nutrition();

        assertThat(nutrition.isComplete()).isFalse();
        assertThat(nutrition.calories()).isPositive();
        assertThat(nutrition.benefits()).noneMatch(NutritionBenefit::isUpperLimit);
        assertThat(recipes.detail(home.householdId(), home.userId(), false, nothing, null, TODAY).card().nutrition())
                .isNull();
    }

    private static List<String> needed(RecipeDetail detail) {
        return detail.availability().stream()
                .map(line -> line.ingredient().name() + " " + line.needed().stripTrailingZeros().toPlainString())
                .toList();
    }

    private UUID create(String name, List<IngredientInput> lines) {
        return recipes.create(home.householdId(), home.userId(), input(name, lines), TODAY).card().id();
    }

    private static RecipeInput input(String name, List<IngredientInput> lines) {
        return new RecipeInput(name, null, Cuisine.INDIAN, Diet.VEGETARIAN, List.of(MealType.DINNER), 20,
                Difficulty.EASY, 2, List.of("Cook it."), lines);
    }

    private static IngredientInput line(UUID ingredientId, String quantity, Unit unit, boolean essential) {
        return new IngredientInput(ingredientId, new BigDecimal(quantity), unit, essential);
    }

    private static RecipeFilter filter(String q) {
        return new RecipeFilter(null, null, null, null, null, false, null, q, false, false);
    }

    private void stock(UUID ingredientId, String quantity, Unit unit) {
        pantry.addStock(home.householdId(), home.userId(), new PantryCommandService.AddStock(ingredientId,
                new BigDecimal(quantity), unit, null, PantryChangeReason.MANUAL, null, null, null), TODAY);
    }

    private static void assertErrorCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOf(HomiException.class)
                .satisfies(thrown -> assertThat(((HomiException) thrown).code()).isEqualTo(code));
    }
}
