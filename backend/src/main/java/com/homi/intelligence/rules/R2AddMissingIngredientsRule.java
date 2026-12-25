package com.homi.intelligence.rules;

import com.homi.common.web.ActionBatchRecorder.ChangeModule;
import com.homi.common.web.ActionBatchRecorder.ChangeType;
import com.homi.common.web.ActionBatchRecorder.RecordedChange;
import com.homi.household.application.HouseholdDirectory;
import com.homi.household.application.HouseholdTime;
import com.homi.intelligence.application.RuleRunner;
import com.homi.intelligence.application.RuleRunner.Outcome;
import com.homi.intelligence.domain.RuleId;
import com.homi.pantry.application.PantryQueryService;
import com.homi.pantry.application.PantryQueryService.IngredientStock;
import com.homi.pantry.application.PantryQueryService.StockState;
import com.homi.pantry.application.Unit;
import com.homi.recipes.application.RecipeScheduled;
import com.homi.recipes.application.RecipeService;
import com.homi.recipes.application.RecipeViews.AvailabilityLine;
import com.homi.recipes.application.RecipeViews.RecipeDetail;
import com.homi.shopping.application.ShoppingCommandService;
import com.homi.shopping.application.ShoppingCommandService.AddOutcome;
import com.homi.shopping.application.ShoppingCommandService.AddRequest;
import com.homi.shopping.application.ShoppingSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * R2 (PRD §9.8.2, J2): when a meal is planned, ingredients the pantry lacks, or has too little of,
 * go on the Shopping list (source Recipe) in the same transaction. Staples count as available
 * (FR-COOK-04); quantities in a unit that cannot be compared are left for the user to check.
 * Idempotent by {@code R2:meal_plan:{id}:ingredient:{id}}.
 *
 * <p>All lines of one meal plan are one linked change, reversed together through
 * {@link ShoppingCommandService#removeMealPlanContributions}.
 */
@Component
class R2AddMissingIngredientsRule {

    private final RuleRunner runner;
    private final RecipeService recipes;
    private final PantryQueryService pantry;
    private final ShoppingCommandService shopping;
    private final HouseholdDirectory directory;
    private final HouseholdTime householdTime;
    private final LinkedChangeWriter changes;

    R2AddMissingIngredientsRule(RuleRunner runner, RecipeService recipes, PantryQueryService pantry,
                                ShoppingCommandService shopping, HouseholdDirectory directory,
                                HouseholdTime householdTime, LinkedChangeWriter changes) {
        this.runner = runner;
        this.recipes = recipes;
        this.pantry = pantry;
        this.shopping = shopping;
        this.directory = directory;
        this.householdTime = householdTime;
        this.changes = changes;
    }

    @EventListener
    void on(RecipeScheduled event) {
        runner.runInTransaction(RuleId.R2, event, event.householdId(), event.actionBatchId(), () -> apply(event));
    }

    private Outcome apply(RecipeScheduled event) {
        UUID householdId = event.householdId();
        LocalDate today = householdTime.today(householdId);
        RecipeDetail recipe = recipes.detail(householdId, event.userId(), false, event.recipeId(), event.servings(),
                event.customisation(), today);
        Map<UUID, Needed> needed = neededIngredients(recipe, directory.stapleIngredientIds(householdId));
        Map<UUID, IngredientStock> stock = pantry.stockFor(householdId, needed.values().stream()
                .collect(Collectors.toMap(Needed::ingredientId, Needed::unit)), today);

        int added = 0;
        int alreadyAdded = 0;
        for (Needed line : needed.values()) {
            BigDecimal shortfall = shortfall(line, stock.get(line.ingredientId()));
            if (shortfall.signum() <= 0) {
                continue;
            }
            String sourceKey = "R2:meal_plan:" + event.mealPlanId() + ":ingredient:" + line.ingredientId();
            AddOutcome outcome = shopping.addOrMerge(householdId, event.userId(), AddRequest.ingredient(
                    line.ingredientId(), shortfall, line.unit(), ShoppingSource.RECIPE, event.mealPlanId(), sourceKey));
            if (outcome.result() == AddOutcome.Result.ALREADY_ADDED) {
                alreadyAdded++;
            } else {
                added++;
            }
        }
        if (added > 0) {
            changes.record(event.actionBatchId(), new RecordedChange(ChangeModule.SHOPPING, ChangeType.UPDATE,
                    "shopping_item_sources", event.mealPlanId(), Map.of("mealPlanId", event.mealPlanId().toString()),
                    "Added " + added + (added == 1 ? " item" : " items") + " to Shopping list",
                    LinkedChangeWriter.SHOPPING_PATH));
        }
        String details = "meal_plan " + event.mealPlanId() + ": " + added + " added, " + alreadyAdded + " already added";
        return added == 0 && alreadyAdded > 0 ? Outcome.duplicate(details) : Outcome.applied(details);
    }

    /**
     * What the planned servings need (FR-COOK-08), with the member's spice level and extras (FR-COOK-13), one line
     * per ingredient, staples left out.
     */
    private static Map<UUID, Needed> neededIngredients(RecipeDetail recipe, Set<UUID> staples) {
        Map<UUID, Needed> needed = new LinkedHashMap<>();
        for (AvailabilityLine line : recipe.availability()) {
            UUID ingredientId = line.ingredient().id();
            if (!staples.contains(ingredientId)) {
                needed.put(ingredientId, new Needed(ingredientId, line.needed(), line.unit()));
            }
        }
        return needed;
    }

    private static BigDecimal shortfall(Needed line, IngredientStock stock) {
        if (stock == null || stock.state() == StockState.NOT_IN_PANTRY) {
            return line.quantity();
        }
        if (stock.state() == StockState.AVAILABLE) {
            return line.quantity().subtract(stock.amount());
        }
        // UNIT_MISMATCH: the amounts cannot be compared, so nothing is added automatically
        return BigDecimal.ZERO;
    }

    private record Needed(UUID ingredientId, BigDecimal quantity, Unit unit) {
    }
}
