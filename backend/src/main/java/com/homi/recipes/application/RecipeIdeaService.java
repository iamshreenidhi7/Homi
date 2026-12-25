package com.homi.recipes.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.homi.common.error.ErrorCode;
import com.homi.common.error.HomiException;
import com.homi.household.application.HouseholdDirectory;
import com.homi.household.application.HouseholdDirectory.HouseholdInfo;
import com.homi.pantry.application.IngredientCategory;
import com.homi.pantry.application.PantryQueryService;
import com.homi.pantry.application.PantryQueryService.IngredientRef;
import com.homi.pantry.application.PantryQueryService.IngredientStock;
import com.homi.pantry.application.Unit;
import com.homi.recipes.application.RecipeIdeaGenerator.Draft;
import com.homi.recipes.application.RecipeIdeaGenerator.DraftLine;
import com.homi.recipes.application.RecipeIdeaGenerator.IdeasUnavailableException;
import com.homi.recipes.application.RecipeIdeaGenerator.Prompt;
import com.homi.recipes.application.RecipeViews.RecipeCard;
import com.homi.recipes.application.RecipeViews.RecipeFilter;
import com.homi.recipes.domain.AvailabilityState;
import com.homi.recipes.domain.Customisation;
import com.homi.recipes.domain.Diet;
import com.homi.recipes.domain.Recipe;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * {@code POST /recipes/ideas}: new recipes suggested by AI for this kitchen (ADR 0032). Only
 * suggests; the user saves an idea through the normal {@code POST /recipes}. Not transactional,
 * because the provider call is slow.
 */
@Service
public class RecipeIdeaService {

    private static final Logger log = LoggerFactory.getLogger(RecipeIdeaService.class);
    private static final int MAX_NAME = 100;
    private static final int MAX_DESCRIPTION = 500;
    private static final int MAX_STEP = 1000;
    private static final BigDecimal MAX_QUANTITY = BigDecimal.valueOf(100_000);

    private final RecipeIdeaGenerator generator;
    private final RecipeService recipes;
    private final RecipeMatching matching;
    private final PantryQueryService pantry;
    private final HouseholdDirectory directory;

    RecipeIdeaService(RecipeIdeaGenerator generator, RecipeService recipes, RecipeMatching matching,
            PantryQueryService pantry, HouseholdDirectory directory) {
        this.generator = generator;
        this.recipes = recipes;
        this.matching = matching;
        this.pantry = pantry;
        this.directory = directory;
    }

    /**
     * What the user asked for; every field but the last may be null. A null diet means the household's own.
     *
     * @param exclude ideas already shown, so asking for more gives different ones
     */
    public record IdeaRequest(String wish, MealType mealType, Diet diet, Integer maxPrepMinutes, List<String> exclude) {
    }

    public record Idea(Draft recipe, List<IdeaLine> lines) {
    }

    /** {@code ingredient} is null when the catalogue has no such ingredient yet. */
    public record IdeaLine(IngredientRef ingredient, DraftLine line, AvailabilityState state) {
    }

    public List<Idea> suggest(UUID householdId, IdeaRequest request, LocalDate today) {
        Optional<HouseholdInfo> household = directory.findHousehold(householdId);
        Diet diet = request.diet() != null ? request.diet()
                : household.map(HouseholdInfo::dietaryPreference).map(Diet::valueOf).orElse(null);
        List<IngredientRef> catalogue = pantry.catalogue(householdId);
        Map<UUID, IngredientStock> stock = pantry.stockFor(householdId, catalogue.stream()
                .collect(Collectors.toMap(IngredientRef::id, IngredientRef::canonicalUnit)), today);
        List<IngredientRef> inStock = catalogue.stream().filter(ref -> isInStock(stock.get(ref.id()))).toList();
        List<RecipeCard> known = recipes.list(householdId, null, RecipeFilter.none(), today);

        Prompt prompt = new Prompt(request.wish(), request.mealType(), diet, request.maxPrepMinutes(),
                household.map(HouseholdInfo::preferredCuisines).orElse(List.of()),
                catalogue.stream().map(ref -> ref.name() + " (" + ref.canonicalUnit() + ")").toList(),
                inStock.stream().map(IngredientRef::name).toList(),
                inStock.stream().filter(ref -> stock.get(ref.id()).isExpiringSoon()).map(IngredientRef::name).toList(),
                Stream.concat(known.stream().filter(card -> !card.isCustom()).map(RecipeCard::name),
                        request.exclude().stream()).toList());
        List<Draft> drafts;
        try {
            drafts = generator.suggest(prompt);
        } catch (IdeasUnavailableException e) {
            log.warn("Recipe ideas unavailable: {}", e.getMessage());
            throw new HomiException(ErrorCode.SERVICE_UNAVAILABLE, null);
        }

        Map<String, IngredientRef> byName = new HashMap<>();
        catalogue.forEach(ref -> byName.merge(key(ref.name()), ref, (a, b) -> a.isCustom() ? a : b));
        Set<String> seenNames = known.stream().map(card -> key(card.name())).collect(Collectors.toCollection(HashSet::new));
        request.exclude().forEach(name -> seenNames.add(key(name)));
        List<Idea> ideas = new ArrayList<>();
        for (Draft draft : drafts) {
            if (isUsable(draft, diet, byName) && seenNames.add(key(draft.name()))) {
                ideas.add(withAvailability(householdId, draft, byName, today));
            }
        }
        if (ideas.isEmpty()) {
            log.warn("Recipe ideas unavailable: none of {} suggestions were usable", drafts.size());
            throw new HomiException(ErrorCode.SERVICE_UNAVAILABLE, null);
        }
        return ideas;
    }

    private static boolean isInStock(IngredientStock stock) {
        return stock != null && stock.itemTotal() != null && stock.itemTotal().signum() > 0;
    }

    /** The limits of {@code POST /recipes}, so every idea shown can be saved, and the diet must hold. */
    private static boolean isUsable(Draft draft, Diet wanted, Map<String, IngredientRef> byName) {
        if (draft == null || !isText(draft.name(), MAX_NAME) || !isText(draft.description(), MAX_DESCRIPTION)
                || draft.cuisine() == null || draft.diet() == null || draft.difficulty() == null
                || draft.mealTypes() == null || draft.mealTypes().isEmpty() || draft.mealTypes().stream().anyMatch(Objects::isNull)
                || draft.prepMinutes() < 1 || draft.prepMinutes() > 600
                || draft.servings() < 1 || draft.servings() > 20
                || draft.steps() == null || draft.steps().isEmpty() || draft.steps().size() > 30
                || !draft.steps().stream().allMatch(step -> isText(step, MAX_STEP))
                || draft.ingredients() == null || draft.ingredients().isEmpty()
                || draft.ingredients().size() > RecipeService.MAX_INGREDIENTS) {
            return false;
        }
        if (wanted != null && !draft.diet().suits(wanted)) {
            return false;
        }
        Set<String> names = new HashSet<>();
        for (DraftLine line : draft.ingredients()) {
            if (line == null || !isText(line.name(), MAX_NAME) || line.unit() == null || line.quantity() == null
                    || rounded(line).signum() <= 0 || line.quantity().compareTo(MAX_QUANTITY) > 0
                    || !names.add(key(line.name()))) {
                return false;
            }
            IngredientRef ref = byName.get(key(line.name()));
            // The label alone is not trusted: meat never belongs in a meat-free idea.
            if (ref != null && ref.category() == IngredientCategory.MEAT_SEAFOOD && draft.diet() != Diet.NON_VEGETARIAN) {
                return false;
            }
        }
        return true;
    }

    private Idea withAvailability(UUID householdId, Draft draft, Map<String, IngredientRef> byName, LocalDate today) {
        List<Recipe.Line> known = draft.ingredients().stream()
                .filter(line -> byName.containsKey(key(line.name())))
                .map(line -> new Recipe.Line(byName.get(key(line.name())).id(), rounded(line), line.unit().name(),
                        line.isEssential()))
                .toList();
        Map<UUID, AvailabilityState> states = new HashMap<>();
        if (!known.isEmpty()) {
            // Never saved: the same matching as for real recipes needs one to work on.
            Recipe unsaved = new Recipe(householdId, null, new Recipe.Details(draft.name(), draft.description(),
                    draft.cuisine(), draft.diet(), draft.mealTypes(), draft.prepMinutes(), draft.difficulty(),
                    draft.servings(), draft.steps()));
            unsaved.replaceIngredients(known);
            matching.evaluate(householdId, unsaved, draft.servings(), Customisation.NONE, today).lines()
                    .forEach(line -> states.put(line.ingredient().id(), line.state()));
        }
        List<IdeaLine> lines = draft.ingredients().stream()
                .map(line -> {
                    IngredientRef ref = byName.get(key(line.name()));
                    return new IdeaLine(ref,
                            new DraftLine(line.name().strip(), rounded(line), line.unit(), line.isEssential()),
                            ref == null ? AvailabilityState.MISSING : states.get(ref.id()));
                })
                .toList();
        return new Idea(draft, lines);
    }

    private static BigDecimal rounded(DraftLine line) {
        return line.quantity().setScale(Unit.QUANTITY_SCALE, RoundingMode.HALF_UP);
    }

    private static boolean isText(String value, int maxLength) {
        return value != null && !value.isBlank() && value.strip().length() <= maxLength;
    }

    private static String key(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }
}
