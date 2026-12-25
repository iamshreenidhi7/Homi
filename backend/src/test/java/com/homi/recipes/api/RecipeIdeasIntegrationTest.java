package com.homi.recipes.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.homi.pantry.application.Unit;
import com.homi.recipes.application.MealType;
import com.homi.recipes.application.RecipeIdeaGenerator;
import com.homi.recipes.domain.Cuisine;
import com.homi.recipes.domain.Diet;
import com.homi.recipes.domain.Difficulty;
import com.homi.support.IntegrationTest;
import com.homi.support.TestApi.Household;
import com.homi.support.TestApi.Session;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.ResultActions;

/** {@code POST /recipes/ideas} (ADR 0032) with a stand-in for the AI provider. */
@Import(RecipeIdeasIntegrationTest.FakeProviderConfig.class)
class RecipeIdeasIntegrationTest extends IntegrationTest {

    @Autowired
    private FakeProvider provider;

    private Session owner;
    private Household household;
    private String grain;
    private String grainId;
    private String meat;

    @BeforeEach
    void stockThePantry() throws Exception {
        household = api.ownerWithHousehold("Asha", "Rao family");
        owner = household.owner();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        grain = "Zz grain " + suffix;
        meat = "Zz meat " + suffix;
        grainId = ingredient(grain, "GRAINS_PULSES");
        ingredient(meat, "MEAT_SEAFOOD");
        mvc.perform(api.asJson(post("/api/v1/pantry-items"), owner,
                        Map.of("ingredientId", grainId, "quantity", Map.of("amount", 300, "unit", "G"))))
                .andExpect(status().isCreated());
        provider.failure = null;
        provider.prompt = null;
    }

    @Test
    void suggestsRecipesMatchedWithThePantryAndSavesNothing() throws Exception {
        provider.drafts = List.of(draft("Grain bowl", Diet.VEGAN,
                line(grain.toUpperCase(), 200), line("Unheard of herb", 5)));

        suggest(Map.of("wish", "  something light ")).andExpect(status().isOk())
                .andExpect(jsonPath("$.ideas", hasSize(1)))
                .andExpect(jsonPath("$.ideas[0].name").value("Grain bowl"))
                .andExpect(jsonPath("$.ideas[0].ingredients[0].name").value(grain))
                .andExpect(jsonPath("$.ideas[0].ingredients[0].ingredient.id").value(grainId))
                .andExpect(jsonPath("$.ideas[0].ingredients[0].state").value("AVAILABLE"))
                .andExpect(jsonPath("$.ideas[0].ingredients[1].ingredient").isEmpty())
                .andExpect(jsonPath("$.ideas[0].ingredients[1].state").value("MISSING"));

        assertThat(provider.prompt.wish()).isEqualTo("something light");
        assertThat(provider.prompt.inPantry()).containsExactly(grain);
        assertThat(provider.prompt.catalogue()).contains(grain + " (G)");
        mvc.perform(get("/api/v1/recipes?q=Grain bowl").with(owner.auth()))
                .andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void neverSendsAnotherHouseholdsIngredientsToTheProvider() throws Exception {
        Session stranger = api.ownerWithHousehold("Vikram", "Shah family").owner();
        provider.drafts = List.of(draft("Grain bowl", Diet.VEGAN, line("Rice", 200)));

        mvc.perform(api.asJson(post("/api/v1/recipes/ideas"), stranger, Map.of())).andExpect(status().isOk());

        assertThat(provider.prompt.inPantry()).isEmpty();
        assertThat(provider.prompt.catalogue()).noneMatch(name -> name.startsWith(grain));
        assertThat(provider.prompt.toString()).doesNotContain("Vikram", "Shah", stranger.email());
    }

    @Test
    void leavesOutIdeasThatBreakTheDietOrCouldNotBeSaved() throws Exception {
        setDiet("VEGETARIAN");
        provider.drafts = List.of(
                draft("Labelled wrongly", Diet.VEGETARIAN, line(meat, 200)),
                draft("Meat stew", Diet.NON_VEGETARIAN, line(meat, 200)),
                draft("No quantity", Diet.VEGAN, line(grain, 0)),
                draft("Twice the same", Diet.VEGAN, line(grain, 10), line(grain, 20)),
                draft("Good bowl", Diet.VEGAN, line(grain, 10)),
                draft("good bowl ", Diet.VEGAN, line(grain, 10)));

        suggest(Map.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.ideas", hasSize(1)))
                .andExpect(jsonPath("$.ideas[0].name").value("Good bowl"));

        assertThat(provider.prompt.diet()).isEqualTo(Diet.VEGETARIAN);
    }

    @Test
    void askingForMoreNeverRepeatsAnIdeaAlreadyShown() throws Exception {
        provider.drafts = List.of(draft("Grain bowl", Diet.VEGAN, line(grain, 10)),
                draft("Grain soup", Diet.VEGAN, line(grain, 10)));

        suggest(Map.of("exclude", List.of("Grain Bowl"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.ideas", hasSize(1)))
                .andExpect(jsonPath("$.ideas[0].name").value("Grain soup"));

        assertThat(provider.prompt.existingTitles()).contains("Grain Bowl");
    }

    @Test
    void answers503WhenTheProviderFailsOrNothingIsUsable() throws Exception {
        provider.failure = new RecipeIdeaGenerator.IdeasUnavailableException("AI provider answered 500");
        suggest(Map.of()).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));

        provider.failure = null;
        provider.drafts = List.of(draft(" ", Diet.VEGAN, line(grain, 10)));
        suggest(Map.of()).andExpect(status().isServiceUnavailable());
    }

    @Test
    void validatesTheRequestAndNeedsASession() throws Exception {
        suggest(Map.of("wish", "x".repeat(201))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(post("/api/v1/recipes/ideas").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
        assertThat(provider.prompt).isNull();
    }

    @Test
    void allowsTwentyRequestsADay_API_12_1() throws Exception {
        provider.drafts = List.of(draft("Grain bowl", Diet.VEGAN, line(grain, 200)));
        for (int i = 0; i < 20; i++) {
            suggest(Map.of()).andExpect(status().isOk());
        }
        suggest(Map.of()).andExpect(status().isTooManyRequests());
    }

    private ResultActions suggest(Map<String, Object> request) throws Exception {
        return mvc.perform(api.asJson(post("/api/v1/recipes/ideas"), owner, request));
    }

    private String ingredient(String name, String category) throws Exception {
        return api.read(mvc.perform(api.asJson(post("/api/v1/ingredients"), owner,
                        Map.of("name", name, "category", category, "canonicalUnit", "G", "defaultThreshold", 100)))
                .andExpect(status().isCreated()).andReturn().getResponse()).get("id").asText();
    }

    private void setDiet(String diet) throws Exception {
        int version = api.read(mvc.perform(get("/api/v1/household").with(owner.auth()))
                .andExpect(status().isOk()).andReturn().getResponse()).get("version").asInt();
        mvc.perform(api.asJson(patch("/api/v1/household"), owner,
                Map.of("dietaryPreference", diet, "version", version))).andExpect(status().isOk());
    }

    private static RecipeIdeaGenerator.Draft draft(String name, Diet diet, RecipeIdeaGenerator.DraftLine... lines) {
        return new RecipeIdeaGenerator.Draft(name, "A test dish.", Cuisine.INDIAN, diet, List.of(MealType.DINNER), 20,
                Difficulty.EASY, 2, List.of("Cook."), List.of(lines));
    }

    private static RecipeIdeaGenerator.DraftLine line(String name, int grams) {
        return new RecipeIdeaGenerator.DraftLine(name, BigDecimal.valueOf(grams), Unit.G, true);
    }

    static class FakeProvider implements RecipeIdeaGenerator {

        private List<Draft> drafts = List.of();
        private IdeasUnavailableException failure;
        private Prompt prompt;

        @Override
        public List<Draft> suggest(Prompt prompt) throws IdeasUnavailableException {
            this.prompt = prompt;
            if (failure != null) {
                throw failure;
            }
            return drafts;
        }
    }

    @TestConfiguration
    static class FakeProviderConfig {

        @Bean
        @Primary
        FakeProvider fakeProvider() {
            return new FakeProvider();
        }
    }
}
