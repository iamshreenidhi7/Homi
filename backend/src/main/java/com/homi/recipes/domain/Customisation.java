package com.homi.recipes.domain;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/** How a member wants a recipe cooked (FR-COOK-13): the spice level and the extras to add. */
public record Customisation(SpiceLevel spiceLevel, List<RecipeExtra> extras) {

    public static final int MAX_EXTRAS = 6;
    public static final Customisation NONE = new Customisation(SpiceLevel.REGULAR, List.of());

    public Customisation {
        Objects.requireNonNull(spiceLevel);
        extras = extras.stream().distinct().sorted().toList();
        if (extras.size() > MAX_EXTRAS) {
            throw new IllegalArgumentException("Pick at most " + MAX_EXTRAS + " extras");
        }
    }

    public static Customisation of(SpiceLevel spiceLevel, Collection<RecipeExtra> extras) {
        return new Customisation(spiceLevel == null ? SpiceLevel.REGULAR : spiceLevel,
                extras == null ? List.of() : List.copyOf(extras));
    }

    /** Sweet dishes take toppings and no chilli; savoury dishes take protein and vegetables. */
    public boolean suits(boolean sweetRecipe) {
        return extras.stream().allMatch(extra -> extra.suits(sweetRecipe))
                && (!sweetRecipe || spiceLevel == SpiceLevel.REGULAR);
    }

    /** The recipe's diet once the extras are in it: chicken makes a vegan dish non-vegetarian. */
    public Diet dietWith(Diet recipeDiet) {
        return extras.stream().map(RecipeExtra::diet).reduce(recipeDiet, Diet::leastStrict);
    }
}
