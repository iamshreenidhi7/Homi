package com.homi.recipes.domain;

import com.homi.recipes.application.MealType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.homi.common.persistence.AssignedIdEntity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

/**
 * A recipe (FR-COOK-01/02). System recipes are seeded ({@code seedKey} set, {@code householdId}
 * null) and read-only; custom recipes belong to one household.
 */
@Entity
@Table(name = "recipes")
public class Recipe extends AssignedIdEntity {

    @Column(name = "household_id", updatable = false)
    private UUID householdId;

    @Column(name = "seed_key", updatable = false)
    private String seedKey;

    @Column(name = "created_by_user_id", updatable = false)
    private UUID createdByUserId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "cuisine", nullable = false)
    private Cuisine cuisine;

    @Enumerated(EnumType.STRING)
    @Column(name = "diet", nullable = false)
    private Diet diet;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "meal_types", nullable = false)
    private List<String> mealTypes = new ArrayList<>();

    @Column(name = "prep_minutes", nullable = false)
    private short prepMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty", nullable = false)
    private Difficulty difficulty;

    @Column(name = "servings", nullable = false)
    private short servings;

    /** Desserts and sweet drinks: toppings instead of protein and vegetables, and no chilli (FR-COOK-13). */
    @Column(name = "is_sweet", nullable = false, updatable = false)
    private boolean isSweet;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "steps", nullable = false)
    private List<String> steps = new ArrayList<>();

    @Column(name = "image_public_id")
    private String imagePublicId;

    @Column(name = "image_url")
    private String imageUrl;

    @Version
    @Column(name = "version", nullable = false)
    private int version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "recipe", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RecipeIngredient> ingredients = new ArrayList<>();

    protected Recipe() {
    }

    /** A household's own recipe (FR-COOK-01). */
    public Recipe(UUID householdId, UUID createdByUserId, Details details) {
        super(UUID.randomUUID());
        this.householdId = Objects.requireNonNull(householdId);
        this.createdByUserId = createdByUserId;
        apply(details);
    }

    public void update(Details details) {
        requireEditable();
        apply(details);
    }

    /** Replaces the ingredient list as a whole. Each ingredient may appear once. */
    public void replaceIngredients(List<Line> lines) {
        requireEditable();
        if (lines.stream().map(Line::ingredientId).distinct().count() != lines.size()) {
            throw new IllegalArgumentException("An ingredient may appear only once in a recipe");
        }
        // Update kept lines in place: Hibernate inserts before it deletes, so removing and re-adding
        // the same ingredient would violate the primary key.
        Map<UUID, Line> wanted = new LinkedHashMap<>();
        lines.forEach(line -> wanted.put(line.ingredientId(), line));
        ingredients.removeIf(existing -> !wanted.containsKey(existing.getIngredientId()));
        for (RecipeIngredient existing : ingredients) {
            existing.update(wanted.remove(existing.getIngredientId()));
        }
        wanted.values().forEach(line -> ingredients.add(new RecipeIngredient(this, line)));
    }

    /** Sets the photo; both values always change together (DATABASE.md §4.6). */
    public void attachImage(String publicId, String url) {
        requireEditable();
        this.imagePublicId = Objects.requireNonNull(publicId);
        this.imageUrl = Objects.requireNonNull(url);
    }

    public void removeImage() {
        requireEditable();
        this.imagePublicId = null;
        this.imageUrl = null;
    }

    public boolean isSystem() {
        return householdId == null;
    }

    private void requireEditable() {
        if (isSystem()) {
            throw new IllegalStateException("System recipes are read-only");
        }
    }

    private void apply(Details details) {
        this.name = details.name().strip();
        this.description = details.description();
        this.cuisine = details.cuisine();
        this.diet = details.diet();
        this.mealTypes = new ArrayList<>(details.mealTypes().stream().map(Enum::name).toList());
        this.prepMinutes = (short) details.prepMinutes();
        this.difficulty = details.difficulty();
        this.servings = (short) details.servings();
        this.steps = new ArrayList<>(details.steps());
    }

    /** The editable fields of a recipe. Limits match the database checks (DATABASE.md §4). */
    public record Details(String name, String description, Cuisine cuisine, Diet diet, List<MealType> mealTypes,
            int prepMinutes, Difficulty difficulty, int servings, List<String> steps) {

        public Details {
            Objects.requireNonNull(name);
            Objects.requireNonNull(cuisine);
            Objects.requireNonNull(diet);
            Objects.requireNonNull(difficulty);
            mealTypes = List.copyOf(mealTypes);
            steps = List.copyOf(steps);
            if (mealTypes.isEmpty()) {
                throw new IllegalArgumentException("A recipe needs at least one meal type");
            }
            if (prepMinutes < 1 || prepMinutes > 600) {
                throw new IllegalArgumentException("Prep time must be 1–600 minutes");
            }
            if (servings < 1 || servings > 20) {
                throw new IllegalArgumentException("Servings must be 1–20");
            }
            if (steps.isEmpty() || steps.size() > 30) {
                throw new IllegalArgumentException("A recipe needs 1–30 steps");
            }
        }
    }

    /** One ingredient line; {@code unit} is a unit code such as {@code G} (DATABASE.md §2.5). */
    public record Line(UUID ingredientId, BigDecimal quantity, String unit, boolean isEssential) {

        public Line {
            Objects.requireNonNull(ingredientId);
            Objects.requireNonNull(unit);
            if (Objects.requireNonNull(quantity).signum() <= 0) {
                throw new IllegalArgumentException("Ingredient quantity must be positive");
            }
        }
    }

    public UUID getHouseholdId() {
        return householdId;
    }

    public String getSeedKey() {
        return seedKey;
    }

    public UUID getCreatedByUserId() {
        return createdByUserId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public Cuisine getCuisine() {
        return cuisine;
    }

    public Diet getDiet() {
        return diet;
    }

    public List<MealType> getMealTypes() {
        return mealTypes.stream().map(MealType::valueOf).toList();
    }

    public int getPrepMinutes() {
        return prepMinutes;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public int getServings() {
        return servings;
    }

    public List<String> getSteps() {
        return List.copyOf(steps);
    }

    public boolean isSweet() {
        return isSweet;
    }

    public String getImagePublicId() {
        return imagePublicId;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public int getVersion() {
        return version;
    }

    public List<RecipeIngredient> getIngredients() {
        return List.copyOf(ingredients);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
