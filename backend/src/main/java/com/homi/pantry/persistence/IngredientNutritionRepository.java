package com.homi.pantry.persistence;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.homi.pantry.application.PantryQueryService.IngredientNutrition;
import com.homi.pantry.application.Unit;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Nutrition columns of the system ingredients (DATABASE.md §4.5). Read-only reference data, so plain SQL. */
@Repository
public class IngredientNutritionRepository {

    /** Nutrition is per 100 g or ml, or per single piece or packet. */
    private static final int WEIGHED_AMOUNT = 100;

    private final JdbcClient jdbc;

    IngredientNutritionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Map<UUID, IngredientNutrition> findByIngredientIds(Collection<UUID> ids) {
        return jdbc.sql("""
                        SELECT id, canonical_unit, calories_kcal, protein_g, carbs_g, fat_g, fibre_g,
                               iron_mg, calcium_mg, vitamin_c_mg
                        FROM ingredients
                        WHERE household_id IS NULL AND calories_kcal IS NOT NULL AND id IN (:ids)""")
                .param("ids", ids)
                .query((rs, row) -> {
                    Unit unit = Unit.valueOf(rs.getString("canonical_unit"));
                    int perAmount = unit == Unit.G || unit == Unit.ML ? WEIGHED_AMOUNT : 1;
                    return new IngredientNutrition(rs.getObject("id", UUID.class), unit, perAmount,
                            rs.getDouble("calories_kcal"), rs.getDouble("protein_g"), rs.getDouble("carbs_g"),
                            rs.getDouble("fat_g"), rs.getDouble("fibre_g"), rs.getDouble("iron_mg"),
                            rs.getDouble("calcium_mg"), rs.getDouble("vitamin_c_mg"));
                })
                .list().stream()
                .collect(Collectors.toMap(IngredientNutrition::ingredientId, Function.identity()));
    }
}
