package com.homi.pantry.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.homi.pantry.domain.Ingredient;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** System ingredients plus each household's own (FR-PAN-02). A household never sees another's. */
public interface IngredientRepository extends JpaRepository<Ingredient, UUID> {

    @Query("""
            select i from Ingredient i
            where i.id = :id and (i.householdId is null or i.householdId = :householdId)""")
    Optional<Ingredient> findVisible(@Param("id") UUID id, @Param("householdId") UUID householdId);

    @Query("""
            select i from Ingredient i
            where i.id in :ids and (i.householdId is null or i.householdId = :householdId)""")
    List<Ingredient> findAllVisible(@Param("ids") Iterable<UUID> ids, @Param("householdId") UUID householdId);

    @Query("""
            select i from Ingredient i
            where i.householdId is null or i.householdId = :householdId
            order by i.name""")
    List<Ingredient> findCatalogue(@Param("householdId") UUID householdId);

    /** System ingredients by seed key, for the default pantry staples (FR-COOK-04). */
    @Query("select i.id from Ingredient i where i.householdId is null and i.seedKey in :seedKeys")
    List<UUID> findSystemIds(@Param("seedKeys") Iterable<String> seedKeys);

    @Query("select i from Ingredient i where i.householdId is null and i.seedKey in :seedKeys")
    List<Ingredient> findSystemBySeedKeys(@Param("seedKeys") Iterable<String> seedKeys);

    /**
     * Autocomplete: names or aliases starting with {@code prefix} (case-insensitive), names first.
     * {@code prefix} must already have {@code %}, {@code _} and {@code \} escaped by the caller.
     */
    @Query(nativeQuery = true, value = """
            SELECT i.* FROM ingredients AS i
            WHERE (i.household_id IS NULL OR i.household_id = :householdId)
              AND (lower(i.name) LIKE lower(:prefix) || '%'
                   OR EXISTS (SELECT 1 FROM unnest(i.aliases) AS alias WHERE lower(alias) LIKE lower(:prefix) || '%'))
            ORDER BY (lower(i.name) LIKE lower(:prefix) || '%') DESC, lower(i.name)
            LIMIT :limit""")
    List<Ingredient> searchVisible(@Param("householdId") UUID householdId, @Param("prefix") String prefix,
            @Param("limit") int limit);

    /** Exact name match among the ingredients a household can see (case-insensitive). */
    @Query("""
            select i from Ingredient i
            where lower(i.name) = lower(:name) and (i.householdId is null or i.householdId = :householdId)
            order by case when i.householdId is null then 1 else 0 end""")
    List<Ingredient> findVisibleByName(@Param("householdId") UUID householdId, @Param("name") String name);
}
