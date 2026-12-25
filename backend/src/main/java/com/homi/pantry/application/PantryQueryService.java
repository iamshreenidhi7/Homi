package com.homi.pantry.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;


/**
 * The pantry module's public read interface (API.md §9.1), used by {@code recipes},
 * {@code shopping} and {@code intelligence}. Every operation takes the household ID explicitly
 * and returns read models, never entities.
 */
public interface PantryQueryService {

    /**
     * Stock of each requested ingredient, converted to the requested unit (FR-PAN-03). Ingredients
     * not in the pantry are returned as {@link StockState#NOT_IN_PANTRY}.
     */
    Map<UUID, IngredientStock> stockFor(UUID householdId, Map<UUID, Unit> requestedUnits, LocalDate today);

    /** Batches with stock that expire from {@code today} to {@code today + days}, soonest first. */
    List<ExpiringBatch> expiringWithin(UUID householdId, int days, LocalDate today);

    /** Items whose total is at or below their low-stock threshold, out-of-stock items included (FR-PAN-05). */
    List<LowStockItem> lowStockItems(UUID householdId);

    /** Catalogue entries the household can see (system or its own); unknown or foreign IDs are left out. */
    Map<UUID, IngredientRef> ingredients(UUID householdId, Collection<UUID> ingredientIds);

    /** Every catalogue entry the household can see (system and its own), by name. */
    List<IngredientRef> catalogue(UUID householdId);

    /** Nutrition of the given ingredients. Ingredients without data, such as a household's own, are left out. */
    Map<UUID, IngredientNutrition> nutrition(Collection<UUID> ingredientIds);

    /** IDs of system ingredients by their seed key; unknown keys are left out. */
    Map<String, UUID> systemIngredientIds(Collection<String> seedKeys);

    default Optional<IngredientRef> ingredient(UUID householdId, UUID ingredientId) {
        return Optional.ofNullable(ingredients(householdId, List.of(ingredientId)).get(ingredientId));
    }

    enum StockState {
        /** In the pantry; {@code amount} is in the requested unit. */
        AVAILABLE,
        /** In the pantry in a unit that cannot be converted to the requested one. */
        UNIT_MISMATCH,
        NOT_IN_PANTRY
    }

    /**
     * @param amount         total in the requested unit when {@code AVAILABLE} (may be zero), otherwise null
     * @param isExpiringSoon a batch with stock expires within 2 days (FR-PAN-05)
     * @param pantryItemId   the pantry item, or null when not in the pantry
     * @param itemTotal      the item's total in its own unit, or null when not in the pantry
     * @param itemUnit       the item's own unit, or null when not in the pantry
     */
    record IngredientStock(UUID ingredientId, StockState state, BigDecimal amount, boolean isExpiringSoon,
            UUID pantryItemId, BigDecimal itemTotal, Unit itemUnit) {

        public IngredientStock {
            Objects.requireNonNull(ingredientId);
            Objects.requireNonNull(state);
            if ((state == StockState.AVAILABLE) != (amount != null)) {
                throw new IllegalArgumentException("Amount is set exactly when the stock is available");
            }
            if ((state == StockState.NOT_IN_PANTRY) != (pantryItemId == null)) {
                throw new IllegalArgumentException("A pantry item is given exactly when the ingredient is stocked");
            }
        }

        static IngredientStock notInPantry(UUID ingredientId) {
            return new IngredientStock(ingredientId, StockState.NOT_IN_PANTRY, null, false, null, null, null);
        }
    }

    record ExpiringBatch(UUID pantryItemId, UUID ingredientId, UUID batchId, BigDecimal quantity, Unit unit,
            LocalDate expiryDate) {
    }

    record LowStockItem(UUID pantryItemId, UUID ingredientId, BigDecimal total, BigDecimal threshold, Unit unit) {
    }

    /** Nutrients in {@code perAmount} of {@code unit}, the ingredient's canonical unit: 100 g, 100 ml or one piece. */
    record IngredientNutrition(UUID ingredientId, Unit unit, int perAmount, double calories, double proteinG,
            double carbsG, double fatG, double fibreG, double ironMg, double calciumMg, double vitaminCMg) {
    }

    /** {@code IngredientRef} (API.md §7). */
    record IngredientRef(UUID id, String name, IngredientCategory category, Unit canonicalUnit, boolean isCustom) {
    }
}
