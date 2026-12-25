package com.homi.recipes.api;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import com.homi.common.security.HouseholdContext;
import com.homi.common.web.ActionBatchRecorder;
import com.homi.common.web.ActionBatchRecorder.Trigger;
import com.homi.common.web.ActionResult;
import com.homi.common.web.IdempotentRequests;
import com.homi.common.web.PageResponse;
import com.homi.common.web.UserRef;
import com.homi.household.application.HouseholdDirectory;
import com.homi.household.application.HouseholdTime;
import com.homi.pantry.application.KitchenMembers;
import com.homi.pantry.application.Pages;
import com.homi.recipes.api.RecipeRequests.CookConfirmationRequest;
import com.homi.recipes.api.RecipeRequests.CookRequest;
import com.homi.recipes.api.RecipeRequests.CreateRecipeRequest;
import com.homi.recipes.api.RecipeRequests.DeductionDto;
import com.homi.recipes.api.RecipeRequests.RecipeIdeasRequest;
import com.homi.recipes.api.RecipeRequests.RecipeIngredientRequest;
import com.homi.recipes.api.RecipeRequests.UpdateRecipeRequest;
import com.homi.recipes.api.RecipeResponses.DeductionPreviewResponse;
import com.homi.recipes.api.RecipeResponses.MealPlanResponse;
import com.homi.recipes.api.RecipeResponses.RecipeIdeasResponse;
import com.homi.recipes.api.RecipeResponses.RecipePhotoResponse;
import com.homi.recipes.api.RecipeResponses.RecipeResponse;
import com.homi.recipes.application.RecipeIdeaService;
import com.homi.recipes.application.RecipePhotoService;
import com.homi.recipes.application.RecipeService;
import com.homi.recipes.application.RecipeViews.IngredientInput;
import com.homi.recipes.application.RecipeViews.MealPlanView;
import com.homi.recipes.application.RecipeViews.RecipeCard;
import com.homi.recipes.application.RecipeViews.RecipeDetail;
import com.homi.recipes.application.RecipeViews.RecipeFilter;
import com.homi.recipes.application.RecipeViews.RecipeInput;
import com.homi.recipes.domain.Cuisine;
import com.homi.recipes.domain.Customisation;
import com.homi.recipes.domain.Diet;
import com.homi.recipes.domain.Difficulty;
import com.homi.recipes.domain.MealPlanStatus;
import com.homi.recipes.domain.RecipeExtra;
import com.homi.recipes.domain.SpiceLevel;
import com.homi.recipes.application.MealType;
import com.homi.tasks.application.TaskQueryService;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * API.md §8.7 Recipes and meal plans. All endpoints are MEMBER-level; editing a custom recipe is
 * for its creator or the household Owner (checked by the service). Cook this, cancel and cooked
 * confirmation are idempotent (IK).
 */
@RestController
@RequestMapping("/api/v1")
class RecipeController {

    private static final int MAX_PAGE_SIZE = 100;

    private final RecipeService recipes;
    private final RecipePhotoService photos;
    private final RecipeIdeaService ideas;
    private final HouseholdDirectory directory;
    private final HouseholdTime time;
    private final IdempotentRequests idempotentRequests;
    private final ActionBatchRecorder recorder;
    private final TaskQueryService tasks;

    RecipeController(RecipeService recipes, RecipePhotoService photos, RecipeIdeaService ideas,
            HouseholdDirectory directory, HouseholdTime time, IdempotentRequests idempotentRequests,
            ActionBatchRecorder recorder, TaskQueryService tasks) {
        this.recipes = recipes;
        this.photos = photos;
        this.ideas = ideas;
        this.directory = directory;
        this.time = time;
        this.idempotentRequests = idempotentRequests;
        this.recorder = recorder;
        this.tasks = tasks;
    }

    @GetMapping("/recipes")
    PageResponse<RecipeCard> list(HouseholdContext context,
            @RequestParam(required = false) MealType mealType, @RequestParam(required = false) Diet diet,
            @RequestParam(required = false) Set<Cuisine> cuisine,
            @RequestParam(required = false) Integer maxPrepMinutes,
            @RequestParam(required = false) Set<Difficulty> difficulty,
            @RequestParam(defaultValue = "false") boolean favouritesOnly,
            @RequestParam(required = false) UUID usesIngredientId,
            @RequestParam(defaultValue = "false") boolean availableOnly,
            @RequestParam(defaultValue = "false") boolean highProtein, @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        UUID householdId = context.requireHouseholdId();
        RecipeFilter filter = new RecipeFilter(mealType, diet, cuisine, maxPrepMinutes, difficulty, favouritesOnly,
                usesIngredientId, q, availableOnly, highProtein);
        List<RecipeCard> cards = recipes.list(householdId, context.userId(), filter, time.today(householdId));
        return Pages.of(cards, page, size, MAX_PAGE_SIZE, Function.identity());
    }

    @GetMapping("/recipes/{id}")
    RecipeResponse get(HouseholdContext context, @PathVariable UUID id,
            @RequestParam(required = false) Integer servings, @RequestParam(required = false) SpiceLevel spiceLevel,
            @RequestParam(required = false) @Size(max = Customisation.MAX_EXTRAS) Set<RecipeExtra> extras) {
        UUID householdId = context.requireHouseholdId();
        return response(householdId, recipes.detail(householdId, context.userId(), context.isOwner(), id, servings,
                Customisation.of(spiceLevel, extras), time.today(householdId)));
    }

    @PostMapping("/recipes")
    @ResponseStatus(HttpStatus.CREATED)
    RecipeResponse create(HouseholdContext context, @Valid @RequestBody CreateRecipeRequest request) {
        UUID householdId = context.requireHouseholdId();
        RecipeInput input = new RecipeInput(request.name(), request.description(), request.cuisine(), request.diet(),
                request.mealTypes(), request.prepMinutes(), request.difficulty(), request.servings(), request.steps(),
                request.ingredients().stream().map(RecipeIngredientRequest::toInput).toList());
        return response(householdId, recipes.create(householdId, context.userId(), input, time.today(householdId)));
    }

    /** New recipes suggested by AI for this kitchen (ADR 0032). Nothing is saved. */
    @PostMapping("/recipes/ideas")
    RecipeIdeasResponse ideas(HouseholdContext context, @Valid @RequestBody RecipeIdeasRequest request) {
        UUID householdId = context.requireHouseholdId();
        return RecipeIdeasResponse.from(ideas.suggest(householdId, request.toRequest(), time.today(householdId)));
    }

    @PatchMapping("/recipes/{id}")
    RecipeResponse update(HouseholdContext context, @PathVariable UUID id,
            @Valid @RequestBody UpdateRecipeRequest request) {
        UUID householdId = context.requireHouseholdId();
        LocalDate today = time.today(householdId);
        RecipeDetail current = recipes.detail(householdId, context.userId(), context.isOwner(), id, null, today);
        RecipeCard card = current.card();
        List<IngredientInput> ingredients = request.ingredients != null
                ? request.ingredients.stream().map(RecipeIngredientRequest::toInput).toList()
                : current.ingredients().stream()
                        .map(line -> new IngredientInput(line.ingredient().id(), line.quantity(), line.unit(),
                                line.isEssential()))
                        .toList();
        RecipeInput input = new RecipeInput(
                request.name != null ? request.name : card.name(),
                request.description != null ? request.description.orElse(null) : current.description(),
                request.cuisine != null ? request.cuisine : card.cuisine(),
                request.diet != null ? request.diet : card.diet(),
                request.mealTypes != null ? request.mealTypes : card.mealTypes(),
                request.prepMinutes != null ? request.prepMinutes : card.prepMinutes(),
                request.difficulty != null ? request.difficulty : card.difficulty(),
                request.servings != null ? request.servings : current.baseServings(),
                request.steps != null ? request.steps : current.steps(),
                ingredients);
        return response(householdId, recipes.update(householdId, context.userId(), context.isOwner(), id,
                request.version, input, today));
    }

    @DeleteMapping("/recipes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(HouseholdContext context, @PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean cancelPlannedMeals) {
        recipes.delete(context.requireHouseholdId(), context.userId(), context.isOwner(), id, cancelPlannedMeals,
                null);
    }

    @PutMapping(value = "/recipes/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    RecipePhotoResponse uploadPhoto(HouseholdContext context, @PathVariable UUID id,
            @RequestPart("file") MultipartFile file) {
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        UUID householdId = context.requireHouseholdId();
        RecipePhotoService.PhotoResult result = photos.upload(householdId, context.userId(), context.isOwner(), id,
                bytes, time.today(householdId));
        List<ActionResult.Warning> warnings = result.uploadFailed()
                ? List.of(new ActionResult.Warning("IMAGE_UPLOAD_FAILED",
                        "We couldn't upload the photo. Your recipe is saved; try the photo again later."))
                : List.of();
        return new RecipePhotoResponse(response(householdId, result.recipe()), warnings);
    }

    @DeleteMapping("/recipes/{id}/photo")
    RecipeResponse removePhoto(HouseholdContext context, @PathVariable UUID id) {
        UUID householdId = context.requireHouseholdId();
        return response(householdId, recipes.removePhoto(householdId, context.userId(), context.isOwner(), id,
                time.today(householdId)));
    }

    @PutMapping("/recipes/{id}/favourite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void favourite(HouseholdContext context, @PathVariable UUID id) {
        recipes.addFavourite(context.requireHouseholdId(), context.userId(), id);
    }

    @DeleteMapping("/recipes/{id}/favourite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unfavourite(HouseholdContext context, @PathVariable UUID id) {
        context.requireHouseholdId();
        recipes.removeFavourite(context.userId(), id);
    }

    @PostMapping("/recipes/{id}/cook")
    @ApiResponse(responseCode = "201", description = "Planned", useReturnTypeSchema = true)
    ResponseEntity<ActionResult<MealPlanResponse>> cook(HouseholdContext context, HttpServletRequest http, @PathVariable UUID id,
            @Valid @RequestBody CookRequest request) {
        UUID householdId = context.requireHouseholdId();
        return typed(idempotentRequests.execute(context, http, () -> {
            UUID batchId = recorder.start(householdId, context.userId(), Trigger.COOK_THIS);
            MealPlanView plan = recipes.cookThis(householdId, context.userId(), id, request.plannedDate(),
                    request.plannedTime(), request.servings(), request.customisation(), batchId,
                    time.today(householdId));
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(recorder.attach(ActionResult.of(response(context, plan))));
        }));
    }

    @GetMapping("/meal-plans")
    List<MealPlanResponse> mealPlans(HouseholdContext context, @RequestParam LocalDate from,
            @RequestParam LocalDate to, @RequestParam(required = false) Set<MealPlanStatus> status) {
        UUID householdId = context.requireHouseholdId();
        Function<UUID, UserRef> members = members(householdId);
        List<MealPlanView> plans = recipes.mealPlans(householdId, from, to, status);
        Map<UUID, UUID> taskIds = tasks.findCookingTaskIds(householdId, context.userId(),
                plans.stream().map(MealPlanView::id).toList());
        return plans.stream()
                .map(plan -> MealPlanResponse.from(plan, taskIds.get(plan.id()), members))
                .toList();
    }

    @PostMapping("/meal-plans/{id}/cancel")
    ResponseEntity<ActionResult<MealPlanResponse>> cancel(HouseholdContext context, HttpServletRequest http, @PathVariable UUID id) {
        UUID householdId = context.requireHouseholdId();
        return typed(idempotentRequests.execute(context, http, () -> ResponseEntity.ok(
                ActionResult.of(response(context, recipes.cancel(householdId, id, null))))));
    }

    @GetMapping("/meal-plans/{id}/deduction-preview")
    DeductionPreviewResponse deductionPreview(HouseholdContext context, @PathVariable UUID id) {
        UUID householdId = context.requireHouseholdId();
        return DeductionPreviewResponse.from(recipes.deductionPreview(householdId, id, time.today(householdId)));
    }

    @PostMapping("/meal-plans/{id}/cook-confirmation")
    ResponseEntity<ActionResult<MealPlanResponse>> confirmCooked(HouseholdContext context, HttpServletRequest http,
            @PathVariable UUID id, @Valid @RequestBody CookConfirmationRequest request) {
        UUID householdId = context.requireHouseholdId();
        return typed(idempotentRequests.execute(context, http, () -> {
            UUID batchId = recorder.start(householdId, context.userId(), Trigger.COOK_CONFIRMED);
            MealPlanView plan = recipes.confirmCooked(householdId, context.userId(), id,
                    request.deductions().stream().map(DeductionDto::toDeduction).toList(), batchId);
            return ResponseEntity.ok(recorder.attach(ActionResult.of(response(context, plan))));
        }));
    }

    /** A replayed response is the same JSON, read back as a tree, so only the declared type differs. */
    @SuppressWarnings("unchecked")
    private static <T> ResponseEntity<ActionResult<T>> typed(ResponseEntity<?> response) {
        return (ResponseEntity<ActionResult<T>>) response;
    }

    private RecipeResponse response(UUID householdId, RecipeDetail detail) {
        return RecipeResponse.from(detail, members(householdId));
    }

    private MealPlanResponse response(HouseholdContext context, MealPlanView plan) {
        UUID householdId = context.requireHouseholdId();
        UUID taskId = tasks.findCookingTaskIds(householdId, context.userId(), List.of(plan.id())).get(plan.id());
        return MealPlanResponse.from(plan, taskId, members(householdId));
    }

    private Function<UUID, UserRef> members(UUID householdId) {
        KitchenMembers members = KitchenMembers.of(directory, householdId);
        return userId -> userId == null ? UserRef.former() : members.ref(userId);
    }
}
