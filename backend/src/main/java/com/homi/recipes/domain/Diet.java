package com.homi.recipes.domain;

/** Recipe diet ({@code recipes.diet}). */
public enum Diet {
    VEGETARIAN(1), VEGAN(0), EGGETARIAN(2), NON_VEGETARIAN(3);

    /** Lower is stricter: every diet includes the dishes of the stricter ones. */
    private final int rank;

    Diet(int rank) {
        this.rank = rank;
    }

    /** Vegan dishes suit vegetarians, vegetarian ones suit eggetarians, and everything suits non-vegetarians. */
    public boolean suits(Diet wanted) {
        return rank <= wanted.rank;
    }

    public static Diet leastStrict(Diet a, Diet b) {
        return a.rank >= b.rank ? a : b;
    }
}
