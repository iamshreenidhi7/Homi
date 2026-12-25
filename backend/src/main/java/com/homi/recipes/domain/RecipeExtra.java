package com.homi.recipes.domain;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * Protein, vegetables and toppings a member can add to a recipe (FR-COOK-13). Each is a system
 * ingredient with an amount per serving in that ingredient's canonical unit.
 */
public enum RecipeExtra {
    PANEER(Kind.PROTEIN, Diet.VEGETARIAN, 50),
    TOFU(Kind.PROTEIN, Diet.VEGAN, 75),
    CHICKPEAS(Kind.PROTEIN, Diet.VEGAN, 30),
    SOYA_CHUNKS(Kind.PROTEIN, Diet.VEGAN, 20),
    EGGS(Kind.PROTEIN, Diet.EGGETARIAN, 1),
    CHICKEN_BREAST(Kind.PROTEIN, Diet.NON_VEGETARIAN, 75),
    PRAWNS(Kind.PROTEIN, Diet.NON_VEGETARIAN, 75),

    SPINACH(Kind.VEGETABLE, Diet.VEGAN, 40),
    BROCCOLI(Kind.VEGETABLE, Diet.VEGAN, 50),
    MUSHROOM(Kind.VEGETABLE, Diet.VEGAN, 50),
    CAPSICUM(Kind.VEGETABLE, Diet.VEGAN, 40),
    CARROT(Kind.VEGETABLE, Diet.VEGAN, 40),
    GREEN_PEAS(Kind.VEGETABLE, Diet.VEGAN, 40),
    SWEET_CORN(Kind.VEGETABLE, Diet.VEGAN, 40),
    ZUCCHINI(Kind.VEGETABLE, Diet.VEGAN, 50),

    GREEK_YOGURT(Kind.TOPPING, Diet.VEGETARIAN, 60),
    ALMONDS(Kind.TOPPING, Diet.VEGAN, 15),
    WALNUTS(Kind.TOPPING, Diet.VEGAN, 15),
    PEANUT_BUTTER(Kind.TOPPING, Diet.VEGAN, 15),
    BANANA(Kind.TOPPING, Diet.VEGAN, 1),
    STRAWBERRY(Kind.TOPPING, Diet.VEGAN, 50),
    APPLE(Kind.TOPPING, Diet.VEGAN, 1);

    /** {@code TOPPING} is for sweet dishes, the other two for savoury ones. */
    public enum Kind {
        PROTEIN, VEGETABLE, TOPPING
    }

    private final Kind kind;
    private final Diet diet;
    private final BigDecimal amountPerServing;

    RecipeExtra(Kind kind, Diet diet, int amountPerServing) {
        this.kind = kind;
        this.diet = diet;
        this.amountPerServing = BigDecimal.valueOf(amountPerServing);
    }

    public Kind kind() {
        return kind;
    }

    public Diet diet() {
        return diet;
    }

    public BigDecimal amountPerServing() {
        return amountPerServing;
    }

    /** {@code ingredients.seed_key} of the ingredient. */
    public String ingredientKey() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean suits(boolean sweetRecipe) {
        return (kind == Kind.TOPPING) == sweetRecipe;
    }
}
