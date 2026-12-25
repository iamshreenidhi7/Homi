package com.homi.kitchen;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.homi.support.IntegrationTest;
import com.homi.support.TestApi;
import com.homi.support.TestApi.Household;
import com.homi.support.TestApi.Session;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * API.md §8.6–8.8 through HTTP: request validation, response shapes, status codes and the
 * Idempotency-Key endpoints. The service rules themselves are covered by the service tests.
 * Today is 10 December 2026 in the default Asia/Kolkata timezone.
 */
class KitchenApiIntegrationTest extends IntegrationTest {

    /** The PNG signature is all the type check reads. */
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0};

    private Household household;
    private Session owner;
    private Session ravi;
    private String grain;
    private String greens;

    @BeforeEach
    void createHousehold() throws Exception {
        household = api.ownerWithHousehold("Asha", "Rao family");
        owner = household.owner();
        ravi = api.memberOf(household, "Ravi");
        grain = createIngredient("Zz grain " + UUID.randomUUID().toString().substring(0, 8), "G");
        greens = createIngredient("Zz greens " + UUID.randomUUID().toString().substring(0, 8), "G");
    }

    @Test
    void customIngredientsAreSearchableAndDuplicatesNameTheExistingOne() throws Exception {
        mvc.perform(get("/api/v1/ingredients").param("q", "zz grain").param("limit", "10").with(ravi.auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(grain))
                .andExpect(jsonPath("$[0].isCustom").value(true))
                .andExpect(jsonPath("$[0].aliases", hasSize(0)));
        String existingName = read(mvc.perform(get("/api/v1/ingredients").param("q", "zz grain")
                .with(ravi.auth()))).get(0).get("name").asText();
        mvc.perform(api.asJson(post("/api/v1/ingredients"), ravi,
                        Map.of("name", existingName.toUpperCase(), "canonicalUnit", "G")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE"));
        mvc.perform(get("/api/v1/ingredients").param("q", "").with(ravi.auth()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void addingStockCreatesThenMergesAndAdjustingClampsWithAWarning() throws Exception {
        String itemId = read(addStock(Map.of("ingredientId", grain, "quantity", qty("1000", "G"),
                "expiryDate", "2026-12-20", "storageLocation", "SHELF"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.unit").value("G"))
                .andExpect(jsonPath("$.totalQuantity").value(1000))
                .andExpect(jsonPath("$.nearestExpiryDate").value("2026-12-20"))
                .andExpect(jsonPath("$.updatedBy.name").value("Asha"))).get("id").asText();

        addStock(Map.of("ingredientId", grain, "quantity", qty("0.5", "KG"), "expiryDate", "2026-12-20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(itemId))
                .andExpect(jsonPath("$.batches", hasSize(1)))
                .andExpect(jsonPath("$.totalQuantity").value(1500));
        addStock(Map.of("ingredientId", grain, "quantity", qty("2", "PCS")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNIT_INCOMPATIBLE"));
        addStock(Map.of("ingredientId", grain, "quantity", qty("0", "G")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mvc.perform(api.asJson(patch("/api/v1/pantry-items/" + itemId), ravi, Map.of("lowStockThreshold", 200)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lowStockThreshold").value(200))
                .andExpect(jsonPath("$.storageLocation").value("SHELF"))
                .andExpect(jsonPath("$.updatedBy.name").value("Ravi"));
        Map<String, Object> clearLocation = new HashMap<>();
        clearLocation.put("storageLocation", null);
        mvc.perform(api.asJson(patch("/api/v1/pantry-items/" + itemId), ravi, clearLocation))
                .andExpect(jsonPath("$.storageLocation").doesNotExist());

        mvc.perform(api.asJson(post("/api/v1/pantry-items/" + itemId + "/adjust"), ravi, Map.of("delta", -2000)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalQuantity").value(0))
                .andExpect(jsonPath("$.data.status", hasItem("OUT_OF_STOCK")))
                .andExpect(jsonPath("$.linkedChanges.changes[0].module").value("SHOPPING"))
                .andExpect(jsonPath("$.warnings[0].code").value("UNIT_NEEDS_CHECK"));
        mvc.perform(api.asJson(post("/api/v1/pantry-items/" + itemId + "/adjust"), ravi,
                        Map.of("delta", 5, "setToZero", true)))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/pantry-items/" + itemId + "/log").param("size", "2").with(owner.auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].changeAmount").value(-1500))
                .andExpect(jsonPath("$.items[0].user.name").value("Ravi"))
                .andExpect(jsonPath("$.totalItems").value(3));
        mvc.perform(get("/api/v1/pantry-items").param("status", "OUT_OF_STOCK").with(owner.auth()))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(itemId));
        mvc.perform(get("/api/v1/pantry-items").param("sort", "oldest").with(owner.auth()))
                .andExpect(status().isBadRequest());

        mvc.perform(delete("/api/v1/pantry-items/" + itemId).with(ravi.auth())).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/pantry-items/" + itemId).with(ravi.auth())).andExpect(status().isNotFound());
    }

    @Test
    void anotherHouseholdCannotSeeThePantry() throws Exception {
        String itemId = read(addStock(Map.of("ingredientId", grain, "quantity", qty("100", "G")))).get("id").asText();
        Session outsider = api.ownerWithHousehold("Omar", "Khan family").owner();

        mvc.perform(get("/api/v1/pantry-items/" + itemId).with(outsider.auth())).andExpect(status().isNotFound());
        mvc.perform(api.asJson(post("/api/v1/pantry-items/" + itemId + "/adjust"), outsider, Map.of("delta", -1)))
                .andExpect(status().isNotFound());
        Session homeless = api.signUp("Nina");
        mvc.perform(get("/api/v1/pantry-items").with(homeless.auth()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("HOUSEHOLD_REQUIRED"));
    }

    @Test
    void customRecipesCanBeReadEditedAndCooked() throws Exception {
        addStock(Map.of("ingredientId", grain, "quantity", qty("300", "G")));
        JsonNode recipe = read(mvc.perform(api.asJson(post("/api/v1/recipes"), ravi, recipe("Zz grain bowl")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isCustom").value(true))
                .andExpect(jsonPath("$.createdBy.name").value("Ravi"))
                .andExpect(jsonPath("$.canEdit").value(true))
                .andExpect(jsonPath("$.ingredients", hasSize(2))));
        String id = recipe.get("id").asText();

        mvc.perform(get("/api/v1/recipes/" + id).param("servings", "4").with(owner.auth()))
                .andExpect(jsonPath("$.servings").value(2))
                .andExpect(jsonPath("$.ingredients[?(@.ingredient.id == '" + grain + "')].quantity", hasItem(200.0)))
                .andExpect(jsonPath("$.availability[?(@.ingredient.id == '" + grain + "')].needed.amount", hasItem(400.0)))
                .andExpect(jsonPath("$.availability[?(@.ingredient.id == '" + grain + "')].have.amount", hasItem(300.0)))
                .andExpect(jsonPath("$.availability[?(@.ingredient.id == '" + grain + "')].state", hasItem("NOT_ENOUGH")))
                .andExpect(jsonPath("$.canEdit").value(true));
        mvc.perform(get("/api/v1/recipes").param("q", "zz grain bowl").with(owner.auth()))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].matchScore").value(50));

        mvc.perform(api.asJson(patch("/api/v1/recipes/" + id), owner,
                        Map.of("version", recipe.get("version").asInt(), "name", "Zz grain bowl, big")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Zz grain bowl, big"))
                .andExpect(jsonPath("$.ingredients", hasSize(2)));
        mvc.perform(api.asJson(patch("/api/v1/recipes/" + id), owner,
                        Map.of("version", recipe.get("version").asInt(), "name", "Stale")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
        mvc.perform(api.asJson(patch("/api/v1/recipes/" + id), owner, Map.of("name", "No version")))
                .andExpect(status().isBadRequest());

        Map<String, Object> cook = Map.of("plannedDate", "2026-12-11", "plannedTime", "20:00", "servings", 2);
        mvc.perform(api.asJson(post("/api/v1/recipes/" + id + "/cook"), ravi, cook))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REQUIRED"));
        String key = UUID.randomUUID().toString();
        String planId = read(mvc.perform(withKey(api.asJson(post("/api/v1/recipes/" + id + "/cook"), ravi, cook), key))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PLANNED"))
                .andExpect(jsonPath("$.data.recipeName").value("Zz grain bowl, big"))
                .andExpect(jsonPath("$.data.createdBy.name").value("Ravi"))).at("/data/id").asText();
        mvc.perform(withKey(api.asJson(post("/api/v1/recipes/" + id + "/cook"), ravi, cook), key))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(planId));
        mvc.perform(get("/api/v1/meal-plans").param("from", "2026-12-10").param("to", "2026-12-23")
                        .with(owner.auth()))
                .andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(get("/api/v1/meal-plans/" + planId + "/deduction-preview").with(owner.auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines", hasSize(2)))
                .andExpect(jsonPath("$.lines[?(@.ingredient.id == '" + grain + "')].deduct.amount", hasItem(200.0)))
                .andExpect(jsonPath("$.lines[?(@.ingredient.id == '" + grain + "')].currentlyHave.amount", hasItem(300.0)))
                .andExpect(jsonPath("$.lines[?(@.ingredient.id == '" + grain + "')].remainingAfter.amount", hasItem(100.0)))
                .andExpect(jsonPath("$.lines[?(@.ingredient.id == '" + greens + "')].currentlyHave", hasItem(nullValue())));
        Map<String, Object> confirm = Map.of("deductions",
                List.of(Map.of("ingredientId", grain, "quantity", qty("200", "G"))));
        mvc.perform(withKey(api.asJson(post("/api/v1/meal-plans/" + planId + "/cook-confirmation"), owner, confirm),
                        UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COOKED"));
        mvc.perform(withKey(api.asJson(post("/api/v1/meal-plans/" + planId + "/cancel"), owner, Map.of()),
                        UUID.randomUUID().toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE"));
    }

    @Test
    void aCustomisedMealIsRememberedAndShopped_FR_COOK_13() throws Exception {
        String id = createRecipe("Zz custom bowl");

        mvc.perform(get("/api/v1/recipes/" + id).param("servings", "2").param("spiceLevel", "HOT")
                        .param("extras", "PANEER", "SPINACH").with(ravi.auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.spiceLevel").value("HOT"))
                .andExpect(jsonPath("$.extras", hasItem("PANEER")))
                .andExpect(jsonPath("$.nutrition.proteinG").isNumber())
                .andExpect(jsonPath("$.nutrition.isComplete").value(false))
                .andExpect(jsonPath("$.options.extras[?(@.extra == 'PANEER')].kind", hasItem("PROTEIN")))
                .andExpect(jsonPath("$.ingredients", hasSize(2)))
                .andExpect(jsonPath("$.availability[?(@.ingredient.name == 'Paneer')].needed.amount", hasItem(100)));
        mvc.perform(get("/api/v1/recipes/" + id).param("spiceLevel", "VOLCANIC").with(ravi.auth()))
                .andExpect(status().isBadRequest());

        String planId = read(mvc.perform(withKey(api.asJson(post("/api/v1/recipes/" + id + "/cook"), ravi,
                        Map.of("plannedDate", "2026-12-11", "plannedTime", "20:00", "servings", 2,
                                "spiceLevel", "HOT", "extras", List.of("PANEER"))), UUID.randomUUID().toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.spiceLevel").value("HOT"))
                .andExpect(jsonPath("$.data.extras[0]").value("PANEER"))).at("/data/id").asText();

        mvc.perform(get("/api/v1/shopping-items").with(owner.auth()))
                .andExpect(jsonPath("$[?(@.ingredient.name == 'Paneer')]", hasSize(1)));
        mvc.perform(get("/api/v1/meal-plans/" + planId + "/deduction-preview").with(owner.auth()))
                .andExpect(jsonPath("$.lines[?(@.ingredient.name == 'Paneer')].deduct.amount", hasItem(100)));
    }

    @Test
    void theRecipeListShowsEverythingUntilItIsFiltered_FR_COOK_10() throws Exception {
        createRecipe("Zz filter bowl");

        mvc.perform(get("/api/v1/recipes").param("q", "zz filter").with(ravi.auth()))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].matchScore").value(0));
        mvc.perform(get("/api/v1/recipes").param("q", "zz filter").param("availableOnly", "true").with(ravi.auth()))
                .andExpect(jsonPath("$.totalItems").value(0));
        addStock(Map.of("ingredientId", grain, "quantity", qty("300", "G")));
        mvc.perform(get("/api/v1/recipes").param("q", "zz filter").param("availableOnly", "true").with(ravi.auth()))
                .andExpect(jsonPath("$.totalItems").value(1));
        mvc.perform(get("/api/v1/recipes").param("cuisine", "JAPANESE").param("highProtein", "true")
                        .with(ravi.auth()))
                .andExpect(jsonPath("$.items[*].cuisine", org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is("JAPANESE"))))
                .andExpect(jsonPath("$.items[0].nutrition.benefits", hasItem("HIGH_PROTEIN")));
    }

    @Test
    void deletingARecipeWithPlannedMealsAsksFirstAndFavouritesArePersonal() throws Exception {
        String id = read(mvc.perform(api.asJson(post("/api/v1/recipes"), ravi, recipe("Zz greens soup"))))
                .get("id").asText();
        mvc.perform(post("/api/v1/recipes/" + id + "/cook").with(ravi.auth())
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType("application/json")
                        .content(api.json(Map.of("plannedDate", "2026-12-10", "plannedTime", "13:00", "servings", 2))))
                .andExpect(status().isCreated());
        mvc.perform(put("/api/v1/recipes/" + id + "/favourite", ravi)).andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/recipes/" + id).with(ravi.auth())).andExpect(jsonPath("$.isFavourite").value(true));
        mvc.perform(get("/api/v1/recipes/" + id).with(owner.auth())).andExpect(jsonPath("$.isFavourite").value(false));
        mvc.perform(delete("/api/v1/recipes/" + id).with(owner.auth()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IN_USE"));
        mvc.perform(delete("/api/v1/recipes/" + id).param("cancelPlannedMeals", "true").with(owner.auth()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/meal-plans").param("from", "2026-12-10").param("to", "2026-12-10")
                        .param("status", "CANCELLED").with(owner.auth()))
                .andExpect(jsonPath("$[0].recipeName").value("Zz greens soup"))
                .andExpect(jsonPath("$[0].recipeId").doesNotExist());
    }

    @Test
    void shoppingListMergesTicksCompletesAndExports() throws Exception {
        mvc.perform(api.asJson(post("/api/v1/shopping-items"), ravi,
                        Map.of("ingredientId", greens, "quantity", qty("200", "G"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quantity.amount").value(200))
                .andExpect(jsonPath("$.sources[0].source").value("MANUAL"))
                .andExpect(jsonPath("$.addedBy.name").value("Ravi"))
                .andExpect(jsonPath("$.createdAt").exists());
        String greensLine = read(mvc.perform(api.asJson(post("/api/v1/shopping-items"), owner,
                        Map.of("ingredientId", greens, "quantity", qty("1", "KG"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity.amount").value(1200))).get("id").asText();
        String soapLine = read(mvc.perform(api.asJson(post("/api/v1/shopping-items"), owner,
                        Map.of("customName", "Dish soap")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("OTHER"))).get("id").asText();
        mvc.perform(api.asJson(post("/api/v1/shopping-items"), owner, Map.of()))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/shopping/export").with(owner.auth()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/plain"))
                .andExpect(content().string(containsString("- Dish soap")));

        mvc.perform(api.asJson(patch("/api/v1/shopping-items/" + greensLine), ravi, Map.of("bought", true)))
                .andExpect(jsonPath("$.bought").value(true));
        mvc.perform(api.asJson(patch("/api/v1/shopping-items/" + soapLine), ravi, Map.of("bought", true)));
        Map<String, Object> done = Map.of("items", List.of(
                Map.of("shoppingItemId", greensLine, "quantity", qty("1.2", "KG"), "expiryDate", "2026-12-14"),
                Map.of("shoppingItemId", soapLine)));
        mvc.perform(withKey(api.asJson(post("/api/v1/shopping/complete"), ravi, done), UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
        mvc.perform(get("/api/v1/shopping-items").with(owner.auth())).andExpect(jsonPath("$", hasSize(0)));
    }

    /** API.md §7.2, §9.3.1: the rules' changes come back with one batch that undoes them. */
    @Test
    void cookThisReturnsLinkedChangesAndTheOwnersCookingTaskAndCanBeUndone() throws Exception {
        JsonNode cooked = cook(createRecipe("Zz undo bowl"), ravi);
        String planId = cooked.at("/data/id").asText();
        String taskId = cooked.at("/data/cookingTaskId").asText();
        mvc.perform(get("/api/v1/tasks/" + taskId).with(ravi.auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mealPlanId").value(planId));
        // Personal tasks are private (ADR 0016), so other members get no task ID.
        mealPlans(ravi).andExpect(jsonPath("$[0].cookingTaskId").value(taskId));
        mealPlans(owner).andExpect(jsonPath("$[0].id").value(planId))
                .andExpect(jsonPath("$[0].cookingTaskId").value(nullValue()));
        shoppingList().andExpect(jsonPath("$", hasSize(2)));

        undo(cooked, ravi).andExpect(status().isOk());

        mvc.perform(get("/api/v1/tasks/" + taskId).with(ravi.auth())).andExpect(status().isNotFound());
        shoppingList().andExpect(jsonPath("$", hasSize(0)));
    }

    /** API.md §8.7: cancelling removes the cooking task and the unbought shopping contributions. */
    @Test
    void cancellingAMealRemovesItsCookingTaskAndShoppingItems() throws Exception {
        JsonNode cooked = cook(createRecipe("Zz cancelled bowl"), ravi);
        String taskId = cooked.at("/data/cookingTaskId").asText();

        mvc.perform(withKey(api.asJson(post("/api/v1/meal-plans/" + cooked.at("/data/id").asText() + "/cancel"),
                        owner, Map.of()), UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.cookingTaskId").value(nullValue()));

        mvc.perform(get("/api/v1/tasks/" + taskId).with(ravi.auth())).andExpect(status().isNotFound());
        shoppingList().andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void confirmingAMealDeductsThePantryAndCanBeUndone() throws Exception {
        String itemId = read(addStock(Map.of("ingredientId", grain, "quantity", qty("500", "G")))).get("id").asText();
        String planId = cook(createRecipe("Zz cooked bowl"), ravi).at("/data/id").asText();
        JsonNode confirmed = read(mvc.perform(withKey(
                        api.asJson(post("/api/v1/meal-plans/" + planId + "/cook-confirmation"), ravi,
                                Map.of("deductions", List.of(
                                        Map.of("ingredientId", grain, "quantity", qty("200", "G"))))),
                        UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkedChanges.changes", hasSize(1))));
        pantryItem(itemId).andExpect(jsonPath("$.totalQuantity").value(300));

        undo(confirmed, ravi).andExpect(status().isOk());

        pantryItem(itemId).andExpect(jsonPath("$.totalQuantity").value(500));
    }

    @Test
    void usingSomethingUpAddsItToShoppingAndCanBeUndone() throws Exception {
        String itemId = read(addStock(Map.of("ingredientId", grain, "quantity", qty("500", "G")))).get("id").asText();
        JsonNode adjusted = read(mvc.perform(api.asJson(post("/api/v1/pantry-items/" + itemId + "/adjust"), ravi,
                        Map.of("setToZero", true)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkedChanges.changes[0].module").value("SHOPPING")));
        shoppingList().andExpect(jsonPath("$", hasSize(1)));

        undo(adjusted, ravi).andExpect(status().isOk());

        shoppingList().andExpect(jsonPath("$", hasSize(0)));
    }

    /** API3 (ADR 0020): a hand-typed item goes into the pantry only when the user asks for it. */
    @Test
    void handTypedItemsGoToThePantryOnlyWhenChosen() throws Exception {
        String name = "Zz soap " + UUID.randomUUID().toString().substring(0, 8);
        String wanted = boughtCustomItem(name);
        String unwanted = boughtCustomItem("Zz gift wrap");

        complete(Map.of("shoppingItemId", wanted, "addToPantry", true)).andExpect(status().isBadRequest());
        shoppingList().andExpect(jsonPath("$", hasSize(2)));

        JsonNode done = read(complete(
                        Map.of("shoppingItemId", wanted, "quantity", qty("2", "PCS"), "addToPantry", true,
                                "category", "CONDIMENTS"),
                        Map.of("shoppingItemId", unwanted, "quantity", qty("1", "PCS")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].ingredient.name").value(name))
                .andExpect(jsonPath("$.data[0].ingredient.category").value("CONDIMENTS"))
                .andExpect(jsonPath("$.data[0].totalQuantity").value(2)));
        shoppingList().andExpect(jsonPath("$", hasSize(0)));

        // Typed again in another case: tops up the same pantry item instead of failing as a duplicate.
        String itemId = done.at("/data/0/id").asText();
        complete(Map.of("shoppingItemId", boughtCustomItem(name.toUpperCase()), "quantity", qty("3", "PCS"),
                "addToPantry", true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(itemId))
                .andExpect(jsonPath("$.data[0].totalQuantity").value(5));

        undo(done, ravi).andExpect(status().isOk());
        pantryItem(itemId).andExpect(jsonPath("$.totalQuantity").value(3));
    }

    /** US-44, API.md §8.7: checked by content, replaced and removed photos are deleted from the store. */
    @Test
    void customRecipePhotosCanBeAddedReplacedAndRemoved() throws Exception {
        String recipeId = createRecipe("Zz photo bowl");

        uploadPhoto(recipeId, ravi, "GIF89a....".getBytes()).andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE_TYPE"));

        String first = read(uploadPhoto(recipeId, ravi, PNG).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(recipeId))
                .andExpect(jsonPath("$.imageUrl").value(startsWith("/dev-images/")))
                .andExpect(jsonPath("$.warnings").value(hasSize(0)))).get("imageUrl").asText();
        mvc.perform(get(first)).andExpect(status().isOk());

        // The household owner may edit a member's recipe too.
        String second = read(uploadPhoto(recipeId, owner, PNG).andExpect(status().isOk())).get("imageUrl").asText();
        mvc.perform(get(first)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/recipes/" + recipeId).with(ravi.auth()))
                .andExpect(jsonPath("$.imageUrl").value(second));

        mvc.perform(delete("/api/v1/recipes/" + recipeId + "/photo").with(ravi.auth()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").value(nullValue()));
        mvc.perform(get(second)).andExpect(status().isNotFound());
    }

    @Test
    void onlyTheCreatorOrOwnerCanChangeAPhotoAndNeverOnASystemRecipe() throws Exception {
        String recipeId = createRecipe("Zz private photo bowl");
        Session kiran = api.memberOf(household, "Kiran");
        uploadPhoto(recipeId, kiran, PNG).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN_ACTION"));

        String systemId = null;
        for (JsonNode card : read(mvc.perform(get("/api/v1/recipes").param("size", "100").with(owner.auth())))
                .get("items")) {
            if (!card.get("isCustom").asBoolean()) {
                systemId = card.get("id").asText();
            }
        }
        uploadPhoto(systemId, owner, PNG).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("SYSTEM_RECIPE_READ_ONLY"));
    }

    /** DR-03, DR-04: custom ingredients in use in the pantry and recipes never block the delete. */
    @Test
    void aSoleOwnerCanDeleteTheAccountWithAStockedKitchen() throws Exception {
        Session solo = api.ownerWithHousehold("Mira", "Solo").owner();
        String own = read(mvc.perform(api.asJson(post("/api/v1/ingredients"), solo,
                Map.of("name", "Zz own spice", "canonicalUnit", "G"))).andExpect(status().isCreated())).get("id").asText();
        mvc.perform(api.asJson(post("/api/v1/pantry-items"), solo,
                Map.of("ingredientId", own, "quantity", qty("100", "G")))).andExpect(status().isCreated());
        mvc.perform(api.asJson(delete("/api/v1/me"), solo, Map.of("password", TestApi.PASSWORD)))
                .andExpect(status().isNoContent());
    }

    /** API.md §10.3, DR-04: no photo outlives its recipe or household. */
    @Test
    void deletingTheRecipeOrTheHouseholdDeletesThePhotos() throws Exception {
        addStock(Map.of("ingredientId", grain, "quantity", qty("500", "G"))).andExpect(status().isCreated());
        String deleted = createRecipe("Zz deleted bowl");
        String kept = createRecipe("Zz kept bowl");
        String deletedUrl = read(uploadPhoto(deleted, ravi, PNG)).get("imageUrl").asText();
        String keptUrl = read(uploadPhoto(kept, ravi, PNG)).get("imageUrl").asText();

        mvc.perform(delete("/api/v1/recipes/" + deleted).with(ravi.auth())).andExpect(status().isNoContent());
        mvc.perform(get(deletedUrl)).andExpect(status().isNotFound());

        // The recipe belongs to the household, so its photo stays when the creator is removed.
        mvc.perform(delete("/api/v1/household/members/" + ravi.userId()).with(owner.auth()))
                .andExpect(status().isNoContent());
        mvc.perform(get(keptUrl)).andExpect(status().isOk());

        mvc.perform(api.asJson(delete("/api/v1/household"), owner, Map.of("confirmName", "Rao family")))
                .andExpect(status().isNoContent());
        mvc.perform(get(keptUrl)).andExpect(status().isNotFound());
    }

    /** API.md §2.3: null clears the description, an absent field keeps it. */
    @Test
    void editingARecipeCanClearItsDescription() throws Exception {
        String recipeId = createRecipe("Zz described bowl");
        JsonNode described = read(mvc.perform(api.asJson(patch("/api/v1/recipes/" + recipeId), ravi,
                        Map.of("version", 0, "description", "Quick")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.description").value("Quick")));
        JsonNode renamed = read(mvc.perform(api.asJson(patch("/api/v1/recipes/" + recipeId), ravi,
                        Map.of("version", described.get("version").asInt(), "name", "Zz renamed bowl")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.description").value("Quick")));

        Map<String, Object> clear = new HashMap<>();
        clear.put("version", renamed.get("version").asInt());
        clear.put("description", null);
        mvc.perform(api.asJson(patch("/api/v1/recipes/" + recipeId), ravi, clear))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Zz renamed bowl"))
                .andExpect(jsonPath("$.description").value(nullValue()));
    }

    /** API.md §12.1: 30 photo uploads per hour and user. */
    @Test
    void photoUploadsAreLimitedPerUser() throws Exception {
        String recipeId = createRecipe("Zz busy bowl");
        for (int i = 0; i < 30; i++) {
            uploadPhoto(recipeId, ravi, new byte[] {1}).andExpect(status().isUnsupportedMediaType());
        }
        uploadPhoto(recipeId, ravi, PNG).andExpect(status().isTooManyRequests());
        uploadPhoto(recipeId, owner, PNG).andExpect(status().isOk());
    }

    private ResultActions uploadPhoto(String recipeId, Session session, byte[] bytes) throws Exception {
        return mvc.perform(multipart(HttpMethod.PUT, "/api/v1/recipes/" + recipeId + "/photo")
                .file(new MockMultipartFile("file", "photo.png", "image/png", bytes)).with(session.auth()));
    }

    private String createRecipe(String name) throws Exception {
        return read(mvc.perform(api.asJson(post("/api/v1/recipes"), ravi, recipe(name)))
                .andExpect(status().isCreated())).get("id").asText();
    }

    /** Plans the recipe for tomorrow; the response must carry the linked changes. */
    private JsonNode cook(String recipeId, Session session) throws Exception {
        return read(mvc.perform(withKey(api.asJson(post("/api/v1/recipes/" + recipeId + "/cook"), session,
                        Map.of("plannedDate", "2026-12-11", "plannedTime", "20:00", "servings", 2)),
                        UUID.randomUUID().toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.linkedChanges.actionBatchId").isNotEmpty())
                .andExpect(jsonPath("$.linkedChanges.changes[*].module", hasItem("TASKS"))));
    }

    private ResultActions mealPlans(Session session) throws Exception {
        return mvc.perform(get("/api/v1/meal-plans").param("from", "2026-12-10").param("to", "2026-12-12")
                .with(session.auth())).andExpect(status().isOk());
    }

    private ResultActions shoppingList() throws Exception {
        return mvc.perform(get("/api/v1/shopping-items").with(owner.auth())).andExpect(status().isOk());
    }

    private ResultActions pantryItem(String id) throws Exception {
        return mvc.perform(get("/api/v1/pantry-items/" + id).with(owner.auth())).andExpect(status().isOk());
    }

    private ResultActions undo(JsonNode actionResult, Session session) throws Exception {
        String batchId = actionResult.at("/linkedChanges/actionBatchId").asText();
        return mvc.perform(withKey(post("/api/v1/action-batches/" + batchId + "/undo").with(session.auth()),
                UUID.randomUUID().toString()));
    }

    private String boughtCustomItem(String name) throws Exception {
        String id = read(mvc.perform(api.asJson(post("/api/v1/shopping-items"), ravi, Map.of("customName", name)))
                .andExpect(status().isCreated())).get("id").asText();
        mvc.perform(api.asJson(patch("/api/v1/shopping-items/" + id), ravi, Map.of("bought", true)))
                .andExpect(status().isOk());
        return id;
    }

    @SafeVarargs
    private ResultActions complete(Map<String, Object>... items) throws Exception {
        return mvc.perform(withKey(api.asJson(post("/api/v1/shopping/complete"), ravi,
                Map.of("items", List.of(items))), UUID.randomUUID().toString()));
    }

    private String createIngredient(String name, String unit) throws Exception {
        return read(mvc.perform(api.asJson(post("/api/v1/ingredients"), owner,
                        Map.of("name", name, "category", "GRAINS_PULSES", "canonicalUnit", unit, "defaultThreshold", 100)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isCustom").value(true))).get("id").asText();
    }

    private Map<String, Object> recipe(String name) {
        return Map.of("name", name, "cuisine", "INDIAN", "diet", "VEGETARIAN", "mealTypes", List.of("DINNER"),
                "prepMinutes", 20, "difficulty", "EASY", "servings", 2, "steps", List.of("Cook it."),
                "ingredients", List.of(
                        Map.of("ingredientId", grain, "quantity", 200, "unit", "G", "isEssential", true),
                        Map.of("ingredientId", greens, "quantity", 100, "unit", "G", "isEssential", false)));
    }

    private ResultActions addStock(Map<String, Object> body) throws Exception {
        return mvc.perform(api.asJson(post("/api/v1/pantry-items"), owner, body));
    }

    private static Map<String, Object> qty(String amount, String unit) {
        return Map.of("amount", new java.math.BigDecimal(amount), "unit", unit);
    }

    private static MockHttpServletRequestBuilder withKey(MockHttpServletRequestBuilder builder, String key) {
        return builder.header("Idempotency-Key", key);
    }

    private static MockHttpServletRequestBuilder put(String path, Session session) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(path).with(session.auth());
    }

    private JsonNode read(ResultActions result) throws Exception {
        return api.read(result.andReturn().getResponse());
    }
}
