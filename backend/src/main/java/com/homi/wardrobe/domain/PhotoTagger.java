package com.homi.wardrobe.domain;

import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Tags a garment from its pixels alone, when no vision model is available (ADR 0032). Colour and
 * plain-or-patterned are measured; occasions, warmth and seasons are inferred from the category,
 * type and colour, so the result is always marked for review.
 */
public final class PhotoTagger {

    /** Lab distance under which a pixel counts as background. */
    private static final double BACKGROUND_DISTANCE = 12;
    /** With less garment than this, the garment and background look alike (a white shirt on white). */
    private static final double MIN_GARMENT_SHARE = 0.08;
    /** A main colour below this share means the garment is patterned. */
    private static final double PLAIN_SHARE = 0.6;
    private static final Map<ClothingColour, double[]> PALETTE = new EnumMap<>(ClothingColour.class);

    static {
        colour(ClothingColour.BLACK, 0x1C1C1E);
        colour(ClothingColour.WHITE, 0xF5F5F3);
        colour(ClothingColour.GREY, 0x8E8E90);
        colour(ClothingColour.NAVY, 0x1F2A4D);
        colour(ClothingColour.BLUE, 0x2C5FB5);
        colour(ClothingColour.LIGHT_BLUE, 0x9CC3E6);
        colour(ClothingColour.GREEN, 0x2E7D4F);
        colour(ClothingColour.OLIVE, 0x6B6B2A);
        colour(ClothingColour.RED, 0xC62828);
        colour(ClothingColour.MAROON, 0x6E1F2A);
        colour(ClothingColour.PINK, 0xE8A0B8);
        colour(ClothingColour.YELLOW, 0xF0C93A);
        colour(ClothingColour.ORANGE, 0xE67A28);
        colour(ClothingColour.BROWN, 0x74492B);
        colour(ClothingColour.BEIGE, 0xDCCBA8);
    }

    private PhotoTagger() {
    }

    /** @param rgb row by row, {@code 0xRRGGBB}; a few thousand pixels are enough */
    public static GarmentTags tag(ClothingCategory category, Optional<ClothingType> type, int[] rgb, int width,
                                  int height) {
        Map<ClothingColour, Integer> counts = garmentColours(rgb, width, height);
        int total = counts.values().stream().mapToInt(Integer::intValue).sum();
        ClothingColour main = counts.entrySet().stream()
                .max(Comparator.comparingInt((Map.Entry<ClothingColour, Integer> entry) -> entry.getValue()))
                .map(Map.Entry::getKey).orElse(ClothingColour.GREY);
        // Folds and shadows turn one fabric into neighbouring palette colours, so those count as one.
        int alike = counts.entrySet().stream().filter(entry -> isShadeOf(entry.getKey(), main))
                .mapToInt(Map.Entry::getValue).sum();
        Pattern pattern = total > 0 && (double) alike / total < PLAIN_SHARE ? Pattern.PRINTED : Pattern.SOLID;
        return infer(category, type, main, pattern);
    }

    /** For a photo that can't be read at all: safe tags, marked for review. */
    public static GarmentTags unknown(ClothingCategory category, Optional<ClothingType> type) {
        return infer(category, type, ClothingColour.GREY, Pattern.SOLID);
    }

    private static GarmentTags infer(ClothingCategory category, Optional<ClothingType> type, ClothingColour colour,
                                     Pattern pattern) {
        Optional<Typical> typical = type.flatMap(PhotoTagger::typical);
        if (typical.isPresent()) {
            // A chain and its background look like a print, so jewellery counts as plain.
            Pattern seen = type.get().isJewellery() ? Pattern.SOLID : pattern;
            return new GarmentTags(Optional.empty(), colour, seen, typical.get().occasions(),
                    Set.of(typical.get().season()), typical.get().warmth(), false, TagSource.PHOTO, true);
        }
        if (category == ClothingCategory.KURTA_SET) {
            Set<Occasion> uses = pattern == Pattern.SOLID
                    ? EnumSet.of(Occasion.ETHNIC_FESTIVE, Occasion.PARTY, Occasion.COLLEGE_OFFICE)
                    : EnumSet.of(Occasion.ETHNIC_FESTIVE, Occasion.PARTY);
            return new GarmentTags(Optional.empty(), colour, pattern, uses, Set.of(Season.ALL), Warmth.MEDIUM, false,
                    TagSource.PHOTO, true);
        }
        return inferFromColour(category, colour, pattern);
    }

    /** What the type says on its own; empty when it says too little and the colour is a better hint. */
    private static Optional<Typical> typical(ClothingType type) {
        return Optional.ofNullable(switch (type) {
            case CASUAL_TEE -> typical(Warmth.LIGHT, Occasion.CASUAL, Occasion.COLLEGE_OFFICE);
            case CROP_TOP -> typical(Warmth.LIGHT, Occasion.CASUAL, Occasion.PARTY);
            case FITTED_TOP -> typical(Warmth.LIGHT, Occasion.CASUAL, Occasion.COLLEGE_OFFICE, Occasion.PARTY);
            case SHORT_KURTI, LONG_KURTI -> typical(Warmth.LIGHT, Occasion.CASUAL, Occasion.COLLEGE_OFFICE,
                    Occasion.ETHNIC_FESTIVE);
            case KURTA -> typical(Warmth.LIGHT, Occasion.CASUAL, Occasion.ETHNIC_FESTIVE);
            case HOODIE -> typical(Warmth.WARM, Occasion.CASUAL, Occasion.COLLEGE_OFFICE);
            case JACKET -> typical(Warmth.MEDIUM, Occasion.CASUAL, Occasion.COLLEGE_OFFICE, Occasion.PARTY);
            case BLAZER -> typical(Warmth.MEDIUM, Occasion.COLLEGE_OFFICE, Occasion.FORMAL, Occasion.PARTY);
            case PULLOVER, SWEATER_HOODIE -> new Typical(Warmth.WARM, Season.WINTER,
                    EnumSet.of(Occasion.CASUAL, Occasion.COLLEGE_OFFICE));
            case COAT -> new Typical(Warmth.WARM, Season.WINTER, EnumSet.of(Occasion.CASUAL,
                    Occasion.COLLEGE_OFFICE, Occasion.FORMAL, Occasion.PARTY));
            case EARRINGS, BRACELET, RING, NECKLACE, OTHER_JEWELLERY, BAG -> typical(Warmth.LIGHT, Occasion.CASUAL,
                    Occasion.COLLEGE_OFFICE, Occasion.PARTY, Occasion.FORMAL, Occasion.ETHNIC_FESTIVE);
            case SCARF -> typical(Warmth.MEDIUM, Occasion.CASUAL, Occasion.COLLEGE_OFFICE, Occasion.PARTY);
            case CAP -> typical(Warmth.LIGHT, Occasion.CASUAL, Occasion.GYM);
            case GLOVES -> new Typical(Warmth.WARM, Season.WINTER, EnumSet.of(Occasion.CASUAL,
                    Occasion.COLLEGE_OFFICE, Occasion.FORMAL, Occasion.PARTY));
            case OTHER_TOP, OTHER_ACCESSORY -> null;
        });
    }

    private static Typical typical(Warmth warmth, Occasion first, Occasion... more) {
        return new Typical(warmth, Season.ALL, EnumSet.of(first, more));
    }

    private record Typical(Warmth warmth, Season season, Set<Occasion> occasions) {
    }

    private static GarmentTags inferFromColour(ClothingCategory category, ClothingColour colour, Pattern pattern) {
        boolean plain = pattern == Pattern.SOLID;
        boolean neutral = ColourCompatibility.isNeutral(colour);
        Set<Occasion> occasions = EnumSet.of(Occasion.CASUAL);
        if (category == ClothingCategory.OUTERWEAR || category == ClothingCategory.ACCESSORY || plain) {
            occasions.add(Occasion.COLLEGE_OFFICE);
        }
        boolean leatherLike = colour == ClothingColour.BLACK || colour == ClothingColour.BROWN;
        boolean dressy = category == ClothingCategory.FOOTWEAR ? leatherLike
                : plain && (neutral || colour == ClothingColour.LIGHT_BLUE);
        if (dressy) {
            occasions.add(Occasion.FORMAL);
        }
        if (!plain || !neutral || colour == ClothingColour.BLACK || category == ClothingCategory.DRESS) {
            occasions.add(Occasion.PARTY);
        }
        Warmth warmth = category == ClothingCategory.OUTERWEAR ? Warmth.WARM : Warmth.MEDIUM;
        return new GarmentTags(Optional.empty(), colour, pattern, occasions, Set.of(Season.ALL), warmth, false,
                TagSource.PHOTO, true);
    }

    private static Map<ClothingColour, Integer> garmentColours(int[] rgb, int width, int height) {
        double[][] lab = Arrays.stream(rgb).mapToObj(PhotoTagger::lab).toArray(double[][]::new);
        double[] background = background(lab, width, height);
        Map<ClothingColour, Integer> garment = new EnumMap<>(ClothingColour.class);
        Map<ClothingColour, Integer> centre = new EnumMap<>(ClothingColour.class);
        int found = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double[] pixel = lab[y * width + x];
                boolean central = x >= width / 4 && x < width - width / 4 && y >= height / 4 && y < height - height / 4;
                if (central) {
                    centre.merge(nearest(pixel), 1, Integer::sum);
                }
                if (distance(pixel, background) > BACKGROUND_DISTANCE) {
                    found++;
                    // The garment is in the middle; the edges hold hangers, hands and floor.
                    garment.merge(nearest(pixel), central ? 3 : 1, Integer::sum);
                }
            }
        }
        return found < MIN_GARMENT_SHARE * rgb.length ? centre : garment;
    }

    /** The median colour of the photo's edge. */
    private static double[] background(double[][] lab, int width, int height) {
        double[][] edge = java.util.stream.IntStream.range(0, lab.length)
                .filter(i -> i / width == 0 || i / width == height - 1 || i % width == 0 || i % width == width - 1)
                .mapToObj(i -> lab[i]).toArray(double[][]::new);
        double[] median = new double[3];
        for (int channel = 0; channel < 3; channel++) {
            int current = channel;
            double[] values = Arrays.stream(edge).mapToDouble(pixel -> pixel[current]).sorted().toArray();
            median[channel] = values.length == 0 ? 0 : values[values.length / 2];
        }
        return median;
    }

    private static boolean isShadeOf(ClothingColour other, ClothingColour main) {
        if (other == main) {
            return true;
        }
        double[] first = PALETTE.get(other);
        double[] second = PALETTE.get(main);
        // Same hue, different lightness. White on black stays two colours.
        return Math.hypot(first[1] - second[1], first[2] - second[2]) < 25 && Math.abs(first[0] - second[0]) < 48;
    }

    static ClothingColour nearest(double[] pixel) {
        return PALETTE.entrySet().stream()
                .min(Comparator.comparingDouble(entry -> distance(pixel, entry.getValue())))
                .orElseThrow().getKey();
    }

    private static double distance(double[] first, double[] second) {
        // Lightness counts less than hue: a shadow doesn't change what colour a garment is.
        return Math.sqrt(0.6 * Math.pow(first[0] - second[0], 2) + Math.pow(first[1] - second[1], 2)
                + Math.pow(first[2] - second[2], 2));
    }

    private static void colour(ClothingColour colour, int rgb) {
        PALETTE.put(colour, lab(rgb));
    }

    /** sRGB to CIE Lab (D65), where distances match how different colours look. */
    static double[] lab(int rgb) {
        double red = linear((rgb >> 16 & 0xFF) / 255.0);
        double green = linear((rgb >> 8 & 0xFF) / 255.0);
        double blue = linear((rgb & 0xFF) / 255.0);
        double x = curve((0.4124 * red + 0.3576 * green + 0.1805 * blue) / 0.95047);
        double y = curve(0.2126 * red + 0.7152 * green + 0.0722 * blue);
        double z = curve((0.0193 * red + 0.1192 * green + 0.9505 * blue) / 1.08883);
        return new double[] {116 * y - 16, 500 * (x - y), 200 * (y - z)};
    }

    private static double linear(double channel) {
        return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }

    private static double curve(double value) {
        return value > 0.008856 ? Math.cbrt(value) : 7.787 * value + 16.0 / 116;
    }
}
