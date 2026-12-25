package com.homi.recipes.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.homi.common.persistence.AssignedIdEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

/**
 * A recipe planned for a date and time (FR-COOK-08). The recipe name is copied so the plan
 * still reads well if the recipe is later deleted.
 */
@Entity
@Table(name = "meal_plans")
public class MealPlan extends AssignedIdEntity {

    @Column(name = "household_id", nullable = false, updatable = false)
    private UUID householdId;

    @Column(name = "recipe_id")
    private UUID recipeId;

    @Column(name = "recipe_name", nullable = false)
    private String recipeName;

    @Column(name = "planned_date", nullable = false)
    private LocalDate plannedDate;

    @Column(name = "planned_time", nullable = false)
    private LocalTime plannedTime;

    @Column(name = "servings", nullable = false)
    private short servings;

    @Enumerated(EnumType.STRING)
    @Column(name = "spice_level", nullable = false, updatable = false)
    private SpiceLevel spiceLevel;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "extras", nullable = false, updatable = false)
    private List<String> extras = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private MealPlanStatus status;

    @Column(name = "cooked_at")
    private Instant cookedAt;

    @Column(name = "created_by_user_id", updatable = false)
    private UUID createdByUserId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MealPlan() {
    }

    public MealPlan(UUID householdId, Recipe recipe, LocalDate plannedDate, LocalTime plannedTime, int servings,
            Customisation customisation, UUID createdByUserId) {
        super(UUID.randomUUID());
        this.householdId = Objects.requireNonNull(householdId);
        this.recipeId = recipe.getId();
        this.recipeName = recipe.getName();
        this.plannedDate = Objects.requireNonNull(plannedDate);
        this.plannedTime = Objects.requireNonNull(plannedTime);
        this.servings = (short) ServingsScaler.requireValidServings(servings);
        this.spiceLevel = customisation.spiceLevel();
        this.extras = new ArrayList<>(customisation.extras().stream().map(Enum::name).toList());
        this.status = MealPlanStatus.PLANNED;
        this.createdByUserId = createdByUserId;
    }

    /** Cooked confirmation (J2 step 7). Only a planned meal can be cooked. */
    public void markCooked(Instant now) {
        requirePlanned();
        this.status = MealPlanStatus.COOKED;
        this.cookedAt = Objects.requireNonNull(now);
    }

    public void cancel() {
        requirePlanned();
        this.status = MealPlanStatus.CANCELLED;
    }

    /** The recipe was deleted; the plan keeps its copied name (mirrors {@code ON DELETE SET NULL}). */
    public void detachFromDeletedRecipe() {
        this.recipeId = null;
    }

    private void requirePlanned() {
        if (status != MealPlanStatus.PLANNED) {
            throw new IllegalStateException("Meal plan is already " + status);
        }
    }

    public UUID getHouseholdId() {
        return householdId;
    }

    public UUID getRecipeId() {
        return recipeId;
    }

    public String getRecipeName() {
        return recipeName;
    }

    public LocalDate getPlannedDate() {
        return plannedDate;
    }

    public LocalTime getPlannedTime() {
        return plannedTime;
    }

    public int getServings() {
        return servings;
    }

    public Customisation getCustomisation() {
        return new Customisation(spiceLevel, extras.stream().map(RecipeExtra::valueOf).toList());
    }

    public MealPlanStatus getStatus() {
        return status;
    }

    public Instant getCookedAt() {
        return cookedAt;
    }

    public UUID getCreatedByUserId() {
        return createdByUserId;
    }
}
