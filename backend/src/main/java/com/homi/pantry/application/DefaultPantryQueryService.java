package com.homi.pantry.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.homi.pantry.domain.BatchStatus;
import com.homi.pantry.domain.Ingredient;
import com.homi.pantry.domain.PantryBatch;
import com.homi.pantry.domain.PantryItem;
import com.homi.pantry.domain.PantryStatusRules;
import com.homi.pantry.persistence.IngredientNutritionRepository;
import com.homi.pantry.persistence.IngredientRepository;
import com.homi.pantry.persistence.PantryBatchRepository;
import com.homi.pantry.persistence.PantryItemRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class DefaultPantryQueryService implements PantryQueryService {

    private final PantryItemRepository items;
    private final PantryBatchRepository batches;
    private final IngredientRepository ingredients;
    private final IngredientNutritionRepository nutrition;

    DefaultPantryQueryService(PantryItemRepository items, PantryBatchRepository batches,
            IngredientRepository ingredients, IngredientNutritionRepository nutrition) {
        this.items = items;
        this.batches = batches;
        this.ingredients = ingredients;
        this.nutrition = nutrition;
    }

    @Override
    public Map<UUID, IngredientStock> stockFor(UUID householdId, Map<UUID, Unit> requestedUnits, LocalDate today) {
        Map<UUID, IngredientStock> result = new HashMap<>();
        if (requestedUnits.isEmpty()) {
            return result;
        }
        List<PantryItem> found = items.findByHouseholdIdAndIngredientIdIn(householdId, requestedUnits.keySet());
        Map<UUID, List<PantryBatch>> batchesByItem = batchesByItem(householdId, found);

        for (PantryItem item : found) {
            List<PantryBatch> itemBatches = batchesByItem.getOrDefault(item.getId(), List.of());
            BigDecimal total = total(itemBatches);
            boolean expiringSoon = itemBatches.stream()
                    .filter(batch -> batch.getQuantity().signum() > 0)
                    .anyMatch(batch -> PantryStatusRules.batchStatus(batch.toSnapshot(), today) == BatchStatus.EXPIRING_SOON);
            Unit requested = requestedUnits.get(item.getIngredientId());
            IngredientStock stock = item.getUnit().convert(total, requested)
                    .map(amount -> new IngredientStock(item.getIngredientId(), StockState.AVAILABLE, amount,
                            expiringSoon, item.getId(), total, item.getUnit()))
                    .orElseGet(() -> new IngredientStock(item.getIngredientId(), StockState.UNIT_MISMATCH, null,
                            expiringSoon, item.getId(), total, item.getUnit()));
            result.put(item.getIngredientId(), stock);
        }
        for (UUID ingredientId : requestedUnits.keySet()) {
            result.putIfAbsent(ingredientId, IngredientStock.notInPantry(ingredientId));
        }
        return result;
    }

    @Override
    public List<ExpiringBatch> expiringWithin(UUID householdId, int days, LocalDate today) {
        if (days < 0) {
            throw new IllegalArgumentException("Days must not be negative");
        }
        List<PantryBatch> expiring = batches.findExpiring(householdId, today, today.plusDays(days));
        Map<UUID, PantryItem> itemsById = items.findAllById(
                        expiring.stream().map(PantryBatch::getPantryItemId).distinct().toList()).stream()
                .filter(item -> item.getHouseholdId().equals(householdId))
                .collect(Collectors.toMap(PantryItem::getId, Function.identity()));
        return expiring.stream()
                .filter(batch -> itemsById.containsKey(batch.getPantryItemId()))
                .map(batch -> {
                    PantryItem item = itemsById.get(batch.getPantryItemId());
                    return new ExpiringBatch(item.getId(), item.getIngredientId(), batch.getId(), batch.getQuantity(),
                            item.getUnit(), batch.getExpiryDate());
                })
                .toList();
    }

    @Override
    public List<LowStockItem> lowStockItems(UUID householdId) {
        List<PantryItem> all = items.findByHouseholdId(householdId);
        Map<UUID, List<PantryBatch>> batchesByItem = batchesByItem(householdId, all);
        return all.stream()
                .map(item -> new LowStockItem(item.getId(), item.getIngredientId(),
                        total(batchesByItem.getOrDefault(item.getId(), List.of())),
                        item.getLowStockThreshold(), item.getUnit()))
                .filter(low -> low.total().compareTo(low.threshold()) <= 0)
                .toList();
    }

    @Override
    public Map<UUID, IngredientRef> ingredients(UUID householdId, Collection<UUID> ingredientIds) {
        if (ingredientIds.isEmpty()) {
            return Map.of();
        }
        return ingredients.findAllVisible(ingredientIds, householdId).stream()
                .collect(Collectors.toMap(Ingredient::getId, DefaultPantryQueryService::toRef));
    }

    @Override
    public List<IngredientRef> catalogue(UUID householdId) {
        return ingredients.findCatalogue(householdId).stream().map(DefaultPantryQueryService::toRef).toList();
    }

    @Override
    public Map<UUID, IngredientNutrition> nutrition(Collection<UUID> ingredientIds) {
        return ingredientIds.isEmpty() ? Map.of() : nutrition.findByIngredientIds(ingredientIds);
    }

    @Override
    public Map<String, UUID> systemIngredientIds(Collection<String> seedKeys) {
        return seedKeys.isEmpty() ? Map.of() : ingredients.findSystemBySeedKeys(seedKeys).stream()
                .collect(Collectors.toMap(Ingredient::getSeedKey, Ingredient::getId));
    }

    static IngredientRef toRef(Ingredient ingredient) {
        return new IngredientRef(ingredient.getId(), ingredient.getName(), ingredient.getCategory(),
                ingredient.getCanonicalUnit(), !ingredient.isSystem());
    }

    private static BigDecimal total(List<PantryBatch> itemBatches) {
        return PantryStatusRules.totalQuantity(itemBatches.stream().map(PantryBatch::toSnapshot).toList());
    }

    private Map<UUID, List<PantryBatch>> batchesByItem(UUID householdId, List<PantryItem> forItems) {
        if (forItems.isEmpty()) {
            return Map.of();
        }
        return batches.findForItems(householdId, forItems.stream().map(PantryItem::getId).toList()).stream()
                .collect(Collectors.groupingBy(PantryBatch::getPantryItemId));
    }
}
