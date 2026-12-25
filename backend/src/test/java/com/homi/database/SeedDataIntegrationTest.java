package com.homi.database;

import static org.assertj.core.api.Assertions.assertThat;

import com.homi.pantry.application.Unit;
import com.homi.recipes.domain.Cuisine;
import com.homi.recipes.domain.RecipeExtra;
import com.homi.recipes.domain.SpiceLevel;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Checks the seeded catalogue and recipe library (DR-07, DATABASE.md §11.4). */
@Transactional
class SeedDataIntegrationTest extends PostgresIntegrationTest {

    private static final List<String> DEFAULT_STAPLES =
            List.of("salt", "water", "sugar", "cooking_oil", "turmeric", "red_chilli_powder");

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void seedsAtLeastTwoHundredIngredients_FR_PAN_02() {
        assertThat(count("SELECT count(*) FROM ingredients WHERE household_id IS NULL")).isGreaterThanOrEqualTo(200);
    }

    @Test
    void seedsTheDefaultPantryStaples_FR_COOK_04() {
        List<String> found = jdbc.queryForList(
                "SELECT seed_key FROM ingredients WHERE seed_key = ANY (?::text[])", String.class,
                (Object) DEFAULT_STAPLES.toArray(String[]::new));

        assertThat(found).containsExactlyInAnyOrderElementsOf(DEFAULT_STAPLES);
    }

    @Test
    void seedsRecipesFromAllOverTheWorld_FR_COOK_02() {
        assertThat(count("SELECT count(*) FROM recipes WHERE household_id IS NULL")).isBetween(150, 200);

        List<String> thinCuisines = Arrays.stream(Cuisine.values())
                .filter(cuisine -> cuisine != Cuisine.OTHER)
                .map(Enum::name)
                .filter(cuisine -> count("SELECT count(*) FROM recipes WHERE household_id IS NULL AND cuisine = '"
                        + cuisine + "'") < 3)
                .toList();
        assertThat(thinCuisines).isEmpty();
    }

    @Test
    void everySeededIngredientHasNutrition_FR_COOK_12() {
        assertThat(jdbc.queryForList(
                "SELECT seed_key FROM ingredients WHERE household_id IS NULL AND calories_kcal IS NULL", String.class))
                .isEmpty();
    }

    @Test
    void everyExtraIsASeededIngredient_FR_COOK_13() {
        List<String> keys = Arrays.stream(RecipeExtra.values()).map(RecipeExtra::ingredientKey).toList();

        assertThat(jdbc.queryForList("SELECT seed_key FROM ingredients WHERE seed_key = ANY (?::text[])", String.class,
                (Object) keys.toArray(String[]::new))).containsExactlyInAnyOrderElementsOf(keys);
    }

    @Test
    void everyChilliIsASeededIngredient_FR_COOK_13() {
        assertThat(jdbc.queryForList("SELECT seed_key FROM ingredients WHERE seed_key = ANY (?::text[])", String.class,
                (Object) SpiceLevel.CHILLI_KEYS.toArray(String[]::new)))
                .containsExactlyInAnyOrderElementsOf(SpiceLevel.CHILLI_KEYS);
    }

    @Test
    void everySeededRecipeHasIngredientsAndAnEssentialOne() {
        assertThat(count("""
                SELECT count(*) FROM recipes r
                WHERE r.household_id IS NULL
                  AND NOT EXISTS (SELECT 1 FROM recipe_ingredients ri WHERE ri.recipe_id = r.id AND ri.is_essential)""")).isZero();
    }

    @Test
    void seededRecipesUseOnlySystemIngredients() {
        assertThat(count("""
                SELECT count(*) FROM recipe_ingredients ri
                JOIN recipes r ON r.id = ri.recipe_id
                JOIN ingredients i ON i.id = ri.ingredient_id
                WHERE r.household_id IS NULL AND i.household_id IS NOT NULL""")).isZero();
    }

    @Test
    void everySeededRecipeUnitConvertsToTheIngredientsCanonicalUnit_FR_PAN_03() {
        List<String> incompatible = jdbc.query("""
                SELECT r.seed_key, i.seed_key, ri.unit, i.canonical_unit
                FROM recipe_ingredients ri
                JOIN recipes r ON r.id = ri.recipe_id
                JOIN ingredients i ON i.id = ri.ingredient_id
                WHERE r.household_id IS NULL""",
                (rs, row) -> Unit.valueOf(rs.getString(3)).isConvertibleTo(Unit.valueOf(rs.getString(4)))
                        ? null
                        : rs.getString(1) + "/" + rs.getString(2))
                .stream().filter(java.util.Objects::nonNull).toList();

        assertThat(incompatible).isEmpty();
    }

    @Test
    void reapplyingTheSeedsChangesNothing() throws IOException {
        List<String> before = snapshot();

        jdbc.execute(read("db/seed/R__seed_ingredients.sql"));
        jdbc.execute(read("db/seed/R__seed_recipes.sql"));

        assertThat(snapshot()).isEqualTo(before);
    }

    private List<String> snapshot() {
        return jdbc.queryForList("""
                SELECT r.id || ':' || count(ri.ingredient_id) FROM recipes r
                LEFT JOIN recipe_ingredients ri ON ri.recipe_id = r.id
                WHERE r.household_id IS NULL GROUP BY r.id
                UNION ALL SELECT 'ingredients:' || count(*) FROM ingredients WHERE household_id IS NULL
                ORDER BY 1""", String.class);
    }

    private int count(String sql) {
        Integer value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }

    private static String read(String path) throws IOException {
        return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    }
}
