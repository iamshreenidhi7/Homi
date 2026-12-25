package com.homi.recipes.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.homi.pantry.application.PantryQueryService;
import com.homi.pantry.application.PantryQueryService.IngredientNutrition;
import com.homi.pantry.application.PantryQueryService.IngredientRef;
import com.homi.pantry.application.PantryQueryService.IngredientStock;
import com.homi.pantry.application.Unit;
import com.homi.recipes.domain.AvailabilityState;
import com.homi.recipes.domain.Customisation;
import com.homi.recipes.domain.IngredientLine;
import com.homi.recipes.domain.NutritionFacts;
import com.homi.recipes.domain.Recipe;
import com.homi.recipes.domain.RecipeExtra;
import com.homi.recipes.domain.RecipeMatch;
import com.homi.recipes.domain.RecipeMatcher;
import com.homi.recipes.domain.ServingsScaler;
import com.homi.recipes.domain.SpiceLevel;
import com.homi.recipes.domain.Stock;

import org.springframework.stereotype.Component;

/**
 * Feeds the pure {@link RecipeMatcher} with the household's real stock and staples
 * (FR-COOK-03/04). Pantry stock is read once per unit for all recipes together, so a ranked list
 * costs a handful of queries, not one per recipe. Also applies a member's customisation
 * (FR-COOK-13) and adds up the nutrition per serving (FR-COOK-12).
 */
@Component
class RecipeMatching {

    private final PantryQueryService pantry;
    private final HouseholdStaples staples;

    RecipeMatching(PantryQueryService pantry, HouseholdStaples staples) {
        this.pantry = pantry;
        this.staples = staples;
    }

    /** One recipe line prepared for display and deduction, in the recipe line's unit. */
    record Line(IngredientRef ingredient, BigDecimal needed, Unit unit, boolean isEssential, AvailabilityState state,
            IngredientStock stock) {

        /** What the household has, in the recipe line's unit, when it can be expressed in it. */
        BigDecimal have() {
            return stock != null && stock.state() == PantryQueryService.StockState.AVAILABLE ? stock.amount() : null;
        }
    }

    /** Nutrition of one serving. {@code isComplete} is false when an ingredient has no usable data. */
    record ServingNutrition(NutritionFacts facts, boolean isComplete) {
    }

    record Evaluated(Recipe recipe, int servings, RecipeMatch match, List<Line> lines, ServingNutrition nutrition) {
    }

    /** What to cook with: a recipe line for the servings asked for, after the customisation. */
    private record Needed(UUID ingredientId, BigDecimal quantity, Unit unit, boolean isEssential) {
    }

    private record Request(Recipe recipe, int servings, List<Needed> lines) {
    }

    Evaluated evaluate(UUID householdId, Recipe recipe, int servings, Customisation customisation, LocalDate today) {
        return evaluateRequests(householdId,
                List.of(new Request(recipe, servings, neededFor(householdId, recipe, servings, customisation))), today)
                .getFirst();
    }

    /** Every recipe as written, at its own servings. */
    List<Evaluated> evaluateAll(UUID householdId, Collection<Recipe> recipes, LocalDate today) {
        return evaluateRequests(householdId, recipes.stream()
                .map(recipe -> new Request(recipe, recipe.getServings(), scaled(recipe, recipe.getServings())))
                .toList(), today);
    }

    /** The recipe's own chilli ingredients, so "Mild" is only offered when there is something to leave out. */
    boolean hasChilli(Recipe recipe) {
        Collection<UUID> chilli = pantry.systemIngredientIds(SpiceLevel.CHILLI_KEYS).values();
        return recipe.getIngredients().stream().anyMatch(line -> chilli.contains(line.getIngredientId()));
    }

    private static List<Needed> scaled(Recipe recipe, int servings) {
        return recipe.getIngredients().stream()
                .map(line -> new Needed(line.getIngredientId(),
                        ServingsScaler.scale(line.getQuantity(), recipe.getServings(), servings),
                        Unit.valueOf(line.getUnit()), line.isEssential()))
                .toList();
    }

    private List<Needed> neededFor(UUID householdId, Recipe recipe, int servings, Customisation customisation) {
        List<Needed> lines = new ArrayList<>(scaled(recipe, servings));
        SpiceLevel spice = customisation.spiceLevel();
        if (spice != SpiceLevel.REGULAR) {
            Map<String, UUID> chilli = pantry.systemIngredientIds(SpiceLevel.CHILLI_KEYS);
            if (lines.stream().anyMatch(line -> chilli.containsValue(line.ingredientId()))) {
                lines.replaceAll(line -> chilli.containsValue(line.ingredientId())
                        ? new Needed(line.ingredientId(), atLeastSmallest(line.quantity().multiply(spice.chilliFactor())),
                                line.unit(), line.isEssential())
                        : line);
            } else if (spice.addedChilliGramsPerServing().signum() > 0) {
                addTo(lines, chilli.get(SpiceLevel.ADDED_CHILLI_KEY),
                        spice.addedChilliGramsPerServing().multiply(BigDecimal.valueOf(servings)), Unit.G);
            }
        }
        if (!customisation.extras().isEmpty()) {
            Map<String, UUID> ids = pantry.systemIngredientIds(
                    customisation.extras().stream().map(RecipeExtra::ingredientKey).toList());
            Map<UUID, IngredientRef> refs = pantry.ingredients(householdId, ids.values());
            for (RecipeExtra extra : customisation.extras()) {
                UUID id = ids.get(extra.ingredientKey());
                addTo(lines, id, extra.amountPerServing().multiply(BigDecimal.valueOf(servings)),
                        refs.get(id).canonicalUnit());
            }
        }
        return lines;
    }

    /** Adds to the recipe's own line when it already uses the ingredient, so each ingredient stays on one line. */
    private static void addTo(List<Needed> lines, UUID ingredientId, BigDecimal amount, Unit unit) {
        for (int i = 0; i < lines.size(); i++) {
            Needed line = lines.get(i);
            if (line.ingredientId().equals(ingredientId)) {
                BigDecimal more = unit.convert(amount, line.unit()).orElse(BigDecimal.ZERO);
                lines.set(i, new Needed(ingredientId, line.quantity().add(more), line.unit(), line.isEssential()));
                return;
            }
        }
        lines.add(new Needed(ingredientId, amount, unit, false));
    }

    /** Quantities have 3 decimals and must stay positive. */
    private static BigDecimal atLeastSmallest(BigDecimal quantity) {
        return quantity.setScale(Unit.QUANTITY_SCALE, RoundingMode.HALF_UP)
                .max(BigDecimal.ONE.movePointLeft(Unit.QUANTITY_SCALE));
    }

    private List<Evaluated> evaluateRequests(UUID householdId, List<Request> requests, LocalDate today) {
        Set<UUID> stapleIds = staples.stapleIngredientIds(householdId);
        Map<Unit, Map<UUID, Unit>> unitsToRead = new EnumMap<>(Unit.class);
        Set<UUID> allIngredients = new HashSet<>();
        for (Request request : requests) {
            for (Needed line : request.lines()) {
                allIngredients.add(line.ingredientId());
                if (!stapleIds.contains(line.ingredientId())) {
                    unitsToRead.computeIfAbsent(line.unit(), ignored -> new HashMap<>())
                            .put(line.ingredientId(), line.unit());
                }
            }
        }
        Map<Unit, Map<UUID, IngredientStock>> stockByUnit = new EnumMap<>(Unit.class);
        unitsToRead.forEach((unit, ingredients) ->
                stockByUnit.put(unit, pantry.stockFor(householdId, ingredients, today)));
        Map<UUID, IngredientRef> refs = pantry.ingredients(householdId, allIngredients);
        Map<UUID, IngredientNutrition> nutrition = pantry.nutrition(allIngredients);

        List<Evaluated> evaluated = new ArrayList<>(requests.size());
        for (Request request : requests) {
            List<Needed> needed = request.lines();
            List<IngredientLine> matcherLines = new ArrayList<>();
            List<IngredientStock> stocks = new ArrayList<>();
            for (Needed line : needed) {
                UUID id = line.ingredientId();
                IngredientStock stock = stapleIds.contains(id) ? null : stockByUnit.get(line.unit()).get(id);
                matcherLines.add(new IngredientLine(id, nameOf(refs, id), line.quantity(), line.isEssential(),
                        toMatcherStock(stock), stock != null && stock.isExpiringSoon()));
                stocks.add(stock);
            }
            RecipeMatch match = RecipeMatcher.match(matcherLines);
            List<Line> lines = new ArrayList<>(matcherLines.size());
            for (int i = 0; i < matcherLines.size(); i++) {
                IngredientLine line = matcherLines.get(i);
                lines.add(new Line(refs.get(line.ingredientId()), line.needed(), needed.get(i).unit(),
                        line.isEssential(), match.availability().get(i).state(), stocks.get(i)));
            }
            evaluated.add(new Evaluated(request.recipe(), request.servings(), match, lines,
                    perServing(needed, request.servings(), nutrition)));
        }
        return evaluated;
    }

    private static ServingNutrition perServing(List<Needed> lines, int servings,
            Map<UUID, IngredientNutrition> nutrition) {
        NutritionFacts total = NutritionFacts.ZERO;
        boolean isComplete = true;
        for (Needed line : lines) {
            IngredientNutrition data = nutrition.get(line.ingredientId());
            Optional<BigDecimal> amount = data == null ? Optional.empty()
                    : line.unit().convert(line.quantity(), data.unit());
            if (amount.isEmpty()) {
                isComplete = false;
                continue;
            }
            total = total.plus(new NutritionFacts(data.calories(), data.proteinG(), data.carbsG(), data.fatG(),
                    data.fibreG(), data.ironMg(), data.calciumMg(), data.vitaminCMg())
                    .times(amount.get().doubleValue() / data.perAmount()));
        }
        return new ServingNutrition(total.times(1.0 / servings), isComplete);
    }

    private static Stock toMatcherStock(IngredientStock stock) {
        if (stock == null) {
            return Stock.staple();
        }
        return switch (stock.state()) {
            case AVAILABLE -> Stock.of(stock.amount());
            case UNIT_MISMATCH -> Stock.unitMismatch();
            case NOT_IN_PANTRY -> Stock.none();
        };
    }

    private static String nameOf(Map<UUID, IngredientRef> refs, UUID id) {
        IngredientRef ref = refs.get(id);
        return ref == null ? "Unknown ingredient" : ref.name();
    }
}
