package com.homi.recipes.domain;

import java.math.BigDecimal;
import java.util.Set;

/** How hot a meal is cooked (FR-COOK-13): scales the chilli in the recipe. Pure. */
public enum SpiceLevel {
    MILD("0.5", "0"),
    REGULAR("1", "0"),
    HOT("1.5", "1"),
    EXTRA_HOT("2", "2");

    /** Seed keys of the ingredients that make a dish hot. Curry pastes are left out: they carry the whole flavour. */
    public static final Set<String> CHILLI_KEYS = Set.of("green_chilli", "red_chilli_powder", "kashmiri_chilli_powder",
            "dry_red_chilli", "chilli_flakes", "jalapeno", "green_chilli_sauce", "red_chilli_sauce", "schezwan_sauce",
            "gochujang", "berbere");

    /** Added to a savoury dish without any chilli when it is cooked hot. A default pantry staple (FR-COOK-04). */
    public static final String ADDED_CHILLI_KEY = "red_chilli_powder";

    private final BigDecimal chilliFactor;
    private final BigDecimal addedChilliGramsPerServing;

    SpiceLevel(String chilliFactor, String addedChilliGramsPerServing) {
        this.chilliFactor = new BigDecimal(chilliFactor);
        this.addedChilliGramsPerServing = new BigDecimal(addedChilliGramsPerServing);
    }

    public BigDecimal chilliFactor() {
        return chilliFactor;
    }

    public BigDecimal addedChilliGramsPerServing() {
        return addedChilliGramsPerServing;
    }
}
