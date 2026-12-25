package com.homi.recipes.application;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import com.homi.common.error.ErrorCode;
import com.homi.common.error.HomiException;
import com.homi.pantry.application.PantryQueryService;
import com.homi.pantry.application.PantryQueryService.IngredientRef;
import com.homi.pantry.application.PantryQueryService.IngredientStock;
import com.homi.pantry.application.Unit;
import com.homi.recipes.application.RecipeMatching.Evaluated;
import com.homi.recipes.application.RecipeViews.AvailabilityLine;
import com.homi.recipes.application.RecipeViews.ConfirmedDeduction;
import com.homi.recipes.application.RecipeViews.DeductionLine;
import com.homi.recipes.application.RecipeViews.DeductionPreview;
import com.homi.recipes.application.RecipeViews.MealPlanView;
import com.homi.recipes.application.RecipeViews.RecipeCard;
import com.homi.recipes.application.RecipeViews.RecipeDetail;
import com.homi.recipes.application.RecipeViews.RecipeFilter;
import com.homi.recipes.application.RecipeViews.RecipeInput;
import com.homi.recipes.domain.AvailabilityState;
import com.homi.recipes.domain.Customisation;
import com.homi.recipes.domain.MealPlan;
import com.homi.recipes.domain.MealPlanStatus;
import com.homi.recipes.domain.NutritionBenefit;
import com.homi.recipes.domain.NutritionFacts;
import com.homi.recipes.domain.Recipe;
import com.homi.recipes.domain.RecipeExtra;
import com.homi.recipes.domain.RecipeMatch;
import com.homi.recipes.domain.RecipeRanking;
import com.homi.recipes.domain.RecipeRanking.RankedRecipe;
import com.homi.recipes.domain.SpiceLevel;
import com.homi.recipes.persistence.FavouriteRecipeRepository;
import com.homi.recipes.persistence.MealPlanRepository;
import com.homi.recipes.persistence.RecipeRepository;
import com.homi.tasks.application.TaskCommandService;
import com.homi.wardrobe.application.ImageStorage.StoredImage;
import com.homi.wardrobe.application.PhotoStorage;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases behind the recipe and meal plan endpoints (API.md §8.7). Callers pass the household
 * and user from the authenticated request, {@code today} in the household's timezone, and the
 * action batch from {@code ActionBatchRecorder} (Person 4) where the endpoint returns an
 * {@code ActionResult}.
 */
@Service
@Transactional
public class RecipeService implements RecipeQueryService {

    /** API.md §8.7: Cook this accepts today to today + 13 days; meal plan ranges are at most 14 days. */
    public static final int MAX_DAYS_AHEAD = 13;
    public static final int MAX_RANGE_DAYS = 14;
    public static final int MAX_INGREDIENTS = 40;

    private final RecipeRepository recipes;
    private final MealPlanRepository mealPlans;
    private final FavouriteRecipeRepository favourites;
    private final RecipeMatching matching;
    private final PantryQueryService pantry;
    private final TaskCommandService tasks;
    private final PhotoStorage photos;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    RecipeService(RecipeRepository recipes, MealPlanRepository mealPlans, FavouriteRecipeRepository favourites,
            RecipeMatching matching, PantryQueryService pantry, TaskCommandService tasks,
            PhotoStorage photos, ApplicationEventPublisher events, Clock clock) {
        this.recipes = recipes;
        this.mealPlans = mealPlans;
        this.favourites = favourites;
        this.matching = matching;
        this.pantry = pantry;
        this.tasks = tasks;
        this.photos = photos;
        this.events = events;
        this.clock = clock;
    }

    // Recipe list and detail ------------------------------------------------------------------------

    /** {@code GET /recipes}: every visible recipe that passes the filters, ranked by FR-COOK-05. */
    @Transactional(readOnly = true)
    public List<RecipeCard> list(UUID householdId, UUID userId, RecipeFilter filter, LocalDate today) {
        Set<UUID> favouriteIds = userId == null ? Set.of() : favourites.recipeIdsFor(userId);
        String q = filter.q() == null ? null : filter.q().strip().toLowerCase(Locale.ROOT);
        List<Recipe> candidates = recipes.findAllVisibleWithIngredients(householdId).stream()
                .filter(recipe -> filter.mealType() == null || recipe.getMealTypes().contains(filter.mealType()))
                .filter(recipe -> filter.diet() == null || recipe.getDiet().suits(filter.diet()))
                .filter(recipe -> filter.cuisines().isEmpty() || filter.cuisines().contains(recipe.getCuisine()))
                .filter(recipe -> filter.maxPrepMinutes() == null || recipe.getPrepMinutes() <= filter.maxPrepMinutes())
                .filter(recipe -> filter.difficulties().isEmpty() || filter.difficulties().contains(recipe.getDifficulty()))
                .filter(recipe -> !filter.favouritesOnly() || favouriteIds.contains(recipe.getId()))
                .filter(recipe -> filter.usesIngredientId() == null || recipe.getIngredients().stream()
                        .anyMatch(line -> line.getIngredientId().equals(filter.usesIngredientId())))
                .filter(recipe -> q == null || q.isEmpty() || recipe.getName().toLowerCase(Locale.ROOT).contains(q))
                .toList();
        return rankedCards(householdId, candidates, favouriteIds, evaluated ->
                (!filter.availableOnly() || evaluated.match().hasAllEssentials())
                        && (!filter.highProtein()
                                || NutritionBenefit.HIGH_PROTEIN.appliesTo(evaluated.nutrition().facts())), today);
    }

    /** The recipe as written, for the servings asked for. */
    @Transactional(readOnly = true)
    public RecipeDetail detail(UUID householdId, UUID userId, boolean callerIsOwner, UUID recipeId,
            Integer servings, LocalDate today) {
        return detail(householdId, userId, callerIsOwner, recipeId, servings, Customisation.NONE, today);
    }

    /**
     * {@code GET /recipes/{id}}: quantities scaled to {@code servings} (FR-COOK-08) and adjusted to the
     * customisation (FR-COOK-13), with availability and nutrition. {@code ingredients} stays as written.
     */
    @Transactional(readOnly = true)
    public RecipeDetail detail(UUID householdId, UUID userId, boolean callerIsOwner, UUID recipeId,
            Integer servings, Customisation customisation, LocalDate today) {
        Recipe recipe = visibleRecipe(householdId, recipeId);
        requireSuitable(customisation, recipe);
        int target = servings == null ? recipe.getServings() : requireServings(servings);
        Evaluated evaluated = matching.evaluate(householdId, recipe, target, customisation, today);
        boolean isFavourite = userId != null && favourites.recipeIdsFor(userId).contains(recipeId);
        List<AvailabilityLine> availability = evaluated.lines().stream()
                .map(line -> new AvailabilityLine(line.ingredient(), line.needed(), line.unit(), line.have(),
                        line.state(), line.isEssential()))
                .toList();
        Map<UUID, IngredientRef> refs = evaluated.lines().stream()
                .collect(Collectors.toMap(line -> line.ingredient().id(), RecipeMatching.Line::ingredient, (a, b) -> a));
        List<RecipeViews.RecipeLine> lines = recipe.getIngredients().stream()
                .map(line -> new RecipeViews.RecipeLine(refs.get(line.getIngredientId()), line.getQuantity(),
                        Unit.valueOf(line.getUnit()), line.isEssential()))
                .toList();
        return new RecipeDetail(card(evaluated, customisation, isFavourite), recipe.getDescription(),
                recipe.getSteps(), recipe.getServings(), lines, availability, recipe.getCreatedByUserId(),
                canEdit(recipe, userId, callerIsOwner), recipe.getVersion(), customisation,
                options(householdId, recipe));
    }

    private RecipeViews.RecipeOptions options(UUID householdId, Recipe recipe) {
        List<RecipeExtra> suitable = Arrays.stream(RecipeExtra.values())
                .filter(extra -> extra.suits(recipe.isSweet()))
                .toList();
        Map<String, UUID> ids = pantry.systemIngredientIds(suitable.stream().map(RecipeExtra::ingredientKey).toList());
        Map<UUID, IngredientRef> refs = pantry.ingredients(householdId, ids.values());
        List<RecipeViews.ExtraOption> extras = suitable.stream().map(extra -> {
            IngredientRef ingredient = refs.get(ids.get(extra.ingredientKey()));
            return new RecipeViews.ExtraOption(extra, extra.kind(), extra.diet(), ingredient, extra.amountPerServing(),
                    ingredient.canonicalUnit());
        }).toList();
        List<SpiceLevel> spiceLevels = recipe.isSweet() ? List.of()
                : Arrays.stream(SpiceLevel.values())
                        .filter(level -> level != SpiceLevel.MILD || matching.hasChilli(recipe))
                        .toList();
        return new RecipeViews.RecipeOptions(spiceLevels, extras);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RecipeCard> topRecipeFor(UUID householdId, MealType mealType, LocalDate today) {
        List<Recipe> forMeal = recipes.findAllVisibleWithIngredients(householdId).stream()
                .filter(recipe -> recipe.getMealTypes().contains(mealType))
                .toList();
        return rankedCards(householdId, forMeal, Set.of(), evaluated -> evaluated.match().isGoodSuggestion(), today)
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> mealPlanNames(UUID householdId, java.util.Collection<UUID> mealPlanIds) {
        if (mealPlanIds.isEmpty()) {
            return Map.of();
        }
        return mealPlans.findByHouseholdIdAndIdIn(householdId, mealPlanIds).stream()
                .collect(Collectors.toMap(MealPlan::getId, MealPlan::getRecipeName));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecipeCard> recipesUsing(UUID householdId, UUID ingredientId, LocalDate today) {
        List<Recipe> using = recipes.findAllVisibleWithIngredients(householdId).stream()
                .filter(recipe -> recipe.getIngredients().stream()
                        .anyMatch(line -> line.getIngredientId().equals(ingredientId)))
                .toList();
        return rankedCards(householdId, using, Set.of(), evaluated -> true, today);
    }

    // Custom recipes --------------------------------------------------------------------------------

    /** {@code POST /recipes} (US-44). Ingredients must be system or the household's own. */
    public RecipeDetail create(UUID householdId, UUID userId, RecipeInput input, LocalDate today) {
        Recipe recipe = new Recipe(householdId, userId, details(input));
        recipe.replaceIngredients(lines(householdId, input));
        recipes.save(recipe);
        return detail(householdId, userId, false, recipe.getId(), null, today);
    }

    /** {@code PATCH /recipes/{id}}: owner or creator only; {@code version} must match. */
    public RecipeDetail update(UUID householdId, UUID userId, boolean callerIsOwner, UUID recipeId, int version,
            RecipeInput input, LocalDate today) {
        Recipe recipe = editableRecipe(householdId, userId, callerIsOwner, recipeId);
        if (recipe.getVersion() != version) {
            throw new HomiException(ErrorCode.STALE_VERSION, "The recipe was changed by someone else");
        }
        recipe.update(details(input));
        recipe.replaceIngredients(lines(householdId, input));
        recipes.flush();
        return detail(householdId, userId, callerIsOwner, recipeId, null, today);
    }

    /**
     * {@code DELETE /recipes/{id}}. Planned meals using it block the delete with {@code IN_USE}
     * unless {@code cancelPlannedMeals}; then they are cancelled first (PRD §13.3).
     */
    public void delete(UUID householdId, UUID userId, boolean callerIsOwner, UUID recipeId,
            boolean cancelPlannedMeals, UUID actionBatchId) {
        Recipe recipe = editableRecipe(householdId, userId, callerIsOwner, recipeId);
        List<MealPlan> planned = mealPlans.findByHouseholdIdAndRecipeIdAndStatus(householdId, recipeId,
                MealPlanStatus.PLANNED);
        if (!planned.isEmpty() && !cancelPlannedMeals) {
            throw new HomiException(ErrorCode.IN_USE, planned.size() + " planned meals use this recipe", planned.size());
        }
        planned.forEach(plan -> {
            cancelPlan(plan, actionBatchId);
            plan.detachFromDeletedRecipe();
        });
        deleteStoredPhoto(recipe);
        recipes.delete(recipe);
    }

    /** Fails unless the caller may edit the recipe; checked before a photo is uploaded. */
    @Transactional(readOnly = true)
    public void requireEditable(UUID householdId, UUID userId, boolean callerIsOwner, UUID recipeId) {
        editableRecipe(householdId, userId, callerIsOwner, recipeId);
    }

    /** Saves an uploaded photo on the recipe; the one it replaces is deleted after commit. */
    public RecipeDetail attachPhoto(UUID householdId, UUID userId, boolean callerIsOwner, UUID recipeId,
            StoredImage image, LocalDate today) {
        Recipe recipe = editableRecipe(householdId, userId, callerIsOwner, recipeId);
        deleteStoredPhoto(recipe);
        recipe.attachImage(image.publicId(), image.url());
        recipes.flush();
        return detail(householdId, userId, callerIsOwner, recipeId, null, today);
    }

    public RecipeDetail removePhoto(UUID householdId, UUID userId, boolean callerIsOwner, UUID recipeId,
            LocalDate today) {
        Recipe recipe = editableRecipe(householdId, userId, callerIsOwner, recipeId);
        deleteStoredPhoto(recipe);
        recipe.removeImage();
        recipes.flush();
        return detail(householdId, userId, callerIsOwner, recipeId, null, today);
    }

    private void deleteStoredPhoto(Recipe recipe) {
        if (recipe.getImagePublicId() != null) {
            photos.deleteAfterCommit(recipe.getImagePublicId());
        }
    }

    public void addFavourite(UUID householdId, UUID userId, UUID recipeId) {
        visibleRecipe(householdId, recipeId);
        favourites.add(userId, recipeId);
    }

    public void removeFavourite(UUID userId, UUID recipeId) {
        favourites.remove(userId, recipeId);
    }

    // Meal plans ------------------------------------------------------------------------------------

    /**
     * {@code POST /recipes/{id}/cook} — Cook this (US-43, J2). Saves the plan and publishes
     * {@link RecipeScheduled}; rules R2 and R3 add the shopping items and the cooking task in the
     * same transaction.
     */
    public MealPlanView cookThis(UUID householdId, UUID userId, UUID recipeId, LocalDate plannedDate,
            LocalTime plannedTime, int servings, Customisation customisation, UUID actionBatchId, LocalDate today) {
        if (plannedDate == null || plannedTime == null || plannedDate.isBefore(today)
                || plannedDate.isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            throw new HomiException(ErrorCode.VALIDATION_FAILED, "Plan a date from today up to 13 days ahead");
        }
        Recipe recipe = visibleRecipe(householdId, recipeId);
        requireSuitable(customisation, recipe);
        MealPlan plan = mealPlans.save(new MealPlan(householdId, recipe, plannedDate, plannedTime,
                requireServings(servings), customisation, userId));
        events.publishEvent(new RecipeScheduled(householdId, userId, plan.getId(), recipe.getId(), plannedDate,
                plannedTime, plan.getServings(), customisation, actionBatchId));
        return view(plan);
    }

    /** {@code GET /meal-plans} (FR-COOK-09), sorted by date and time. */
    @Transactional(readOnly = true)
    public List<MealPlanView> mealPlans(UUID householdId, LocalDate from, LocalDate to, Set<MealPlanStatus> statuses) {
        if (from == null || to == null || to.isBefore(from) || ChronoUnit.DAYS.between(from, to) >= MAX_RANGE_DAYS) {
            throw new HomiException(ErrorCode.VALIDATION_FAILED, "The range must be at most 14 days");
        }
        return mealPlans.findByHouseholdIdAndPlannedDateBetweenOrderByPlannedDateAscPlannedTimeAsc(householdId, from, to)
                .stream()
                .filter(plan -> statuses == null || statuses.isEmpty() || statuses.contains(plan.getStatus()))
                .map(RecipeService::view)
                .toList();
    }

    /** {@code POST /meal-plans/{id}/cancel}. Shopping removes its unbought items on {@link MealPlanCancelled}. */
    public MealPlanView cancel(UUID householdId, UUID mealPlanId, UUID actionBatchId) {
        MealPlan plan = findPlan(householdId, mealPlanId);
        cancelPlan(plan, actionBatchId);
        return view(plan);
    }

    /**
     * {@code GET /meal-plans/{id}/deduction-preview} ("Update pantry?", S19, R4). Staples are left
     * out because they are never tracked as stock (FR-COOK-04).
     */
    @Transactional(readOnly = true)
    public DeductionPreview deductionPreview(UUID householdId, UUID mealPlanId, LocalDate today) {
        MealPlan plan = findPlan(householdId, mealPlanId);
        requirePlanned(plan);
        if (plan.getRecipeId() == null) {
            return new DeductionPreview(plan.getId(), List.of());
        }
        Optional<Recipe> recipe = recipes.findVisible(plan.getRecipeId(), householdId);
        if (recipe.isEmpty()) {
            return new DeductionPreview(plan.getId(), List.of());
        }
        Evaluated evaluated = matching.evaluate(householdId, recipe.get(), plan.getServings(),
                plan.getCustomisation(), today);
        List<DeductionLine> lines = evaluated.lines().stream()
                .filter(line -> line.state() != AvailabilityState.STAPLE)
                .map(RecipeService::deductionLine)
                .toList();
        return new DeductionPreview(plan.getId(), lines);
    }

    /**
     * {@code POST /meal-plans/{id}/cook-confirmation}. Marks the plan cooked and publishes
     * {@link MealCookedConfirmed}; rule R5 deducts the confirmed amounts (earliest expiry first).
     * An empty list is "Skip".
     */
    public MealPlanView confirmCooked(UUID householdId, UUID userId, UUID mealPlanId,
            List<ConfirmedDeduction> deductions, UUID actionBatchId) {
        MealPlan plan = findPlan(householdId, mealPlanId);
        requirePlanned(plan);
        if (deductions.stream().anyMatch(d -> d.ingredientId() == null || d.unit() == null
                || d.quantity() == null || d.quantity().signum() <= 0)
                || deductions.stream().map(ConfirmedDeduction::ingredientId).distinct().count() != deductions.size()) {
            throw new HomiException(ErrorCode.VALIDATION_FAILED, "Each deduction needs a positive quantity, once per ingredient");
        }
        plan.markCooked(clock.instant());
        events.publishEvent(new MealCookedConfirmed(householdId, userId, plan.getId(), deductions.stream()
                .map(d -> new MealCookedConfirmed.Deduction(d.ingredientId(), d.quantity(), d.unit()))
                .toList(), actionBatchId));
        return view(plan);
    }

    // Helpers -----------------------------------------------------------------------------------------

    private List<RecipeCard> rankedCards(UUID householdId, List<Recipe> candidates, Set<UUID> favouriteIds,
            Predicate<Evaluated> shown, LocalDate today) {
        List<Evaluated> evaluated = matching.evaluateAll(householdId, candidates, today).stream().filter(shown).toList();
        Map<UUID, Evaluated> byId = evaluated.stream()
                .collect(Collectors.toMap(e -> e.recipe().getId(), Function.identity()));
        List<RankedRecipe> ranked = RecipeRanking.rank(evaluated.stream()
                .map(e -> new RankedRecipe(e.recipe().getId(), e.recipe().getName(), e.recipe().getPrepMinutes(),
                        e.match()))
                .toList());
        return ranked.stream()
                .map(r -> card(byId.get(r.recipeId()), Customisation.NONE, favouriteIds.contains(r.recipeId())))
                .toList();
    }

    private static RecipeCard card(Evaluated evaluated, Customisation customisation, boolean isFavourite) {
        Recipe recipe = evaluated.recipe();
        RecipeMatch match = evaluated.match();
        return new RecipeCard(recipe.getId(), recipe.getName(), recipe.getCuisine(),
                customisation.dietWith(recipe.getDiet()),
                recipe.getMealTypes(), recipe.getPrepMinutes(), recipe.getDifficulty(), recipe.getServings(),
                recipe.getImageUrl(), !recipe.isSystem(), isFavourite, match.matchScore(), match.missingEssential(),
                match.usesExpiringItems(), match.availableCount(), match.requiredCount(),
                nutrition(evaluated.nutrition()));
    }

    /** Null when nothing is known about any ingredient. */
    private static RecipeViews.Nutrition nutrition(RecipeMatching.ServingNutrition serving) {
        NutritionFacts facts = serving.facts();
        if (!serving.isComplete() && facts.equals(NutritionFacts.ZERO)) {
            return null;
        }
        List<NutritionBenefit> benefits = NutritionBenefit.of(facts).stream()
                .filter(benefit -> serving.isComplete() || !benefit.isUpperLimit())
                .toList();
        return new RecipeViews.Nutrition((int) Math.round(facts.calories()), oneDecimal(facts.proteinG()),
                oneDecimal(facts.carbsG()), oneDecimal(facts.fatG()), oneDecimal(facts.fibreG()),
                oneDecimal(facts.ironMg()), (int) Math.round(facts.calciumMg()), (int) Math.round(facts.vitaminCMg()),
                benefits, serving.isComplete());
    }

    private static double oneDecimal(double value) {
        return Math.round(value * 10) / 10.0;
    }

    private static DeductionLine deductionLine(RecipeMatching.Line line) {
        IngredientStock stock = line.stock();
        if (stock == null || stock.pantryItemId() == null) {
            return new DeductionLine(null, line.ingredient(), line.needed(), line.unit(), null, null, null, line.state());
        }
        BigDecimal remaining = line.unit().convert(line.needed(), stock.itemUnit())
                .map(deduct -> stock.itemTotal().subtract(deduct).max(BigDecimal.ZERO))
                .orElse(null);
        return new DeductionLine(stock.pantryItemId(), line.ingredient(), line.needed(), line.unit(),
                remaining == null ? null : stock.itemTotal(), remaining, stock.itemUnit(), line.state());
    }

    private static void requireSuitable(Customisation customisation, Recipe recipe) {
        if (!customisation.suits(recipe.isSweet())) {
            throw new HomiException(ErrorCode.VALIDATION_FAILED, "Those options are not available for this recipe");
        }
    }

    private void cancelPlan(MealPlan plan, UUID actionBatchId) {
        requirePlanned(plan);
        plan.cancel();
        tasks.deleteByMealPlan(plan.getHouseholdId(), plan.getId());
        events.publishEvent(new MealPlanCancelled(plan.getHouseholdId(), plan.getId(), actionBatchId));
    }

    private Recipe.Details details(RecipeInput input) {
        try {
            return new Recipe.Details(input.name(), input.description(), input.cuisine(), input.diet(),
                    input.mealTypes(), input.prepMinutes(), input.difficulty(), input.servings(), input.steps());
        } catch (IllegalArgumentException | NullPointerException invalid) {
            throw new HomiException(ErrorCode.VALIDATION_FAILED, String.valueOf(invalid.getMessage()));
        }
    }

    private List<Recipe.Line> lines(UUID householdId, RecipeInput input) {
        if (input.ingredients() == null || input.ingredients().isEmpty() || input.ingredients().size() > MAX_INGREDIENTS) {
            throw new HomiException(ErrorCode.VALIDATION_FAILED, "A recipe needs 1–40 ingredients");
        }
        Set<UUID> ids = input.ingredients().stream().map(RecipeViews.IngredientInput::ingredientId)
                .collect(Collectors.toSet());
        if (ids.size() != input.ingredients().size() || ids.contains(null)) {
            throw new HomiException(ErrorCode.VALIDATION_FAILED, "Each ingredient may appear only once");
        }
        if (!pantry.ingredients(householdId, ids).keySet().containsAll(ids)) {
            throw new HomiException(ErrorCode.VALIDATION_FAILED, "Ingredients must be system or your own");
        }
        try {
            return input.ingredients().stream()
                    .map(line -> new Recipe.Line(line.ingredientId(), line.quantity(), line.unit().name(),
                            line.isEssential()))
                    .toList();
        } catch (IllegalArgumentException | NullPointerException invalid) {
            throw new HomiException(ErrorCode.VALIDATION_FAILED, "Each ingredient needs a positive quantity and a unit");
        }
    }

    private Recipe visibleRecipe(UUID householdId, UUID recipeId) {
        return recipes.findVisible(recipeId, householdId).orElseThrow(() -> HomiException.notFound("Recipe"));
    }

    private Recipe editableRecipe(UUID householdId, UUID userId, boolean callerIsOwner, UUID recipeId) {
        Recipe recipe = visibleRecipe(householdId, recipeId);
        if (recipe.isSystem()) {
            throw new HomiException(ErrorCode.SYSTEM_RECIPE_READ_ONLY, "System recipes cannot be changed");
        }
        if (!canEdit(recipe, userId, callerIsOwner)) {
            throw new HomiException(ErrorCode.FORBIDDEN_ACTION, "Only the owner or the creator can change this recipe");
        }
        return recipe;
    }

    private static boolean canEdit(Recipe recipe, UUID userId, boolean callerIsOwner) {
        return !recipe.isSystem() && (callerIsOwner || (userId != null && userId.equals(recipe.getCreatedByUserId())));
    }

    private MealPlan findPlan(UUID householdId, UUID mealPlanId) {
        return mealPlans.findByIdAndHouseholdId(mealPlanId, householdId)
                .orElseThrow(() -> HomiException.notFound("Meal plan"));
    }

    private static void requirePlanned(MealPlan plan) {
        if (plan.getStatus() != MealPlanStatus.PLANNED) {
            throw new HomiException(ErrorCode.INVALID_STATE, "This meal is already " + plan.getStatus().name().toLowerCase(Locale.ROOT));
        }
    }

    private static int requireServings(int servings) {
        if (servings < 1 || servings > 20) {
            throw new HomiException(ErrorCode.VALIDATION_FAILED, "Servings must be 1–20");
        }
        return servings;
    }

    private static MealPlanView view(MealPlan plan) {
        return new MealPlanView(plan.getId(), plan.getRecipeId(), plan.getRecipeName(), plan.getPlannedDate(),
                plan.getPlannedTime(), plan.getServings(), plan.getCustomisation(), plan.getStatus(), plan.getCreatedByUserId(),
                plan.getCookedAt());
    }
}
