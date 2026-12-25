package com.homi.wardrobe.domain;

import static com.homi.wardrobe.domain.ClothingColour.BEIGE;
import static com.homi.wardrobe.domain.ClothingColour.BLACK;
import static com.homi.wardrobe.domain.ClothingColour.BLUE;
import static com.homi.wardrobe.domain.ClothingColour.BROWN;
import static com.homi.wardrobe.domain.ClothingColour.GREEN;
import static com.homi.wardrobe.domain.ClothingColour.GREY;
import static com.homi.wardrobe.domain.ClothingColour.LIGHT_BLUE;
import static com.homi.wardrobe.domain.ClothingColour.MAROON;
import static com.homi.wardrobe.domain.ClothingColour.NAVY;
import static com.homi.wardrobe.domain.ClothingColour.OLIVE;
import static com.homi.wardrobe.domain.ClothingColour.ORANGE;
import static com.homi.wardrobe.domain.ClothingColour.PINK;
import static com.homi.wardrobe.domain.ClothingColour.RED;
import static com.homi.wardrobe.domain.ClothingColour.WHITE;
import static com.homi.wardrobe.domain.ClothingColour.YELLOW;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The fixed colour compatibility table of FR-WARD-04, kept in code (DB4, ADR 0009): neutrals go
 * with everything, some pairs are known to work well, and some pairs clash and are never combined.
 * Scores are 0–100; 0 means "never together".
 */
public final class ColourCompatibility {

    public static final int NEUTRAL = 100;
    public static final int GOOD = 90;
    public static final int OK = 70;
    public static final int SAME_COLOUR = 60;
    public static final int CLASH = 0;

    static final Set<ClothingColour> NEUTRALS = EnumSet.of(BLACK, WHITE, GREY, NAVY, BEIGE);

    private static final List<Set<ClothingColour>> GOOD_PAIRS = List.of(
            EnumSet.of(BLUE, BROWN), EnumSet.of(LIGHT_BLUE, BROWN), EnumSet.of(OLIVE, BROWN),
            EnumSet.of(GREEN, BROWN), EnumSet.of(LIGHT_BLUE, PINK), EnumSet.of(OLIVE, MAROON),
            EnumSet.of(BLUE, MAROON), EnumSet.of(LIGHT_BLUE, BLUE), EnumSet.of(BLUE, YELLOW));

    private static final List<Set<ClothingColour>> CLASHING_PAIRS = List.of(
            EnumSet.of(RED, PINK), EnumSet.of(RED, ORANGE), EnumSet.of(PINK, ORANGE),
            EnumSet.of(RED, GREEN), EnumSet.of(MAROON, ORANGE), EnumSet.of(MAROON, PINK));

    private ColourCompatibility() {
    }

    public static int score(ClothingColour first, ClothingColour second) {
        if (NEUTRALS.contains(first) || NEUTRALS.contains(second)) {
            return NEUTRAL;
        }
        if (first == second) {
            return SAME_COLOUR;
        }
        Set<ClothingColour> pair = EnumSet.of(first, second);
        if (CLASHING_PAIRS.contains(pair)) {
            return CLASH;
        }
        return GOOD_PAIRS.contains(pair) ? GOOD : OK;
    }

    /** The weakest pair decides: one clash makes the whole outfit a clash. */
    public static int score(List<ClothingColour> colours) {
        int lowest = NEUTRAL;
        for (int i = 0; i < colours.size(); i++) {
            for (int j = i + 1; j < colours.size(); j++) {
                lowest = Math.min(lowest, score(colours.get(i), colours.get(j)));
            }
        }
        return lowest;
    }

    /**
     * Whether a layer or accessory can be worn with a piece. An accessory may repeat its colour, such as a
     * brown bag with brown shoes.
     */
    static boolean goesWith(ClothingColour piece, ClothingColour extra, ClothingCategory extraCategory) {
        return score(piece, extra) >= (extraCategory == ClothingCategory.ACCESSORY ? SAME_COLOUR : OK);
    }

    public static boolean isNeutral(ClothingColour colour) {
        return NEUTRALS.contains(colour);
    }
}
