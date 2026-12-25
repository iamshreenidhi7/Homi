package com.homi.wardrobe.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The outfit engine of FR-WARD-04/05/07. Pure: it only sees the user's clothing as
 * {@link Piece}s.
 *
 * <ul>
 *   <li>A valid outfit is Top + Bottom + Footwear, or a one-piece (Dress, Kurta set) + Footwear, plus
 *       at most one Outerwear and {@link #MAX_ACCESSORIES} different kinds of Accessory.</li>
 *   <li>Every piece suits the occasion and, when given, the season ({@code ALL} suits every season).</li>
 *   <li>Pieces worn in the last 3 days are left out (US-62).</li>
 *   <li>Clashing colours are never combined; outfits are ranked by colour score, then by how long
 *       ago their pieces were last worn (longest first).</li>
 * </ul>
 */
public final class OutfitEngine {

    /** US-62 [ASSUMPTION]: worn today or on the 2 days before counts as "the last 3 days". */
    public static final int RECENTLY_WORN_DAYS = 3;
    /** FR-WARD-05: up to 3 suggestions per page, Shuffle for the next ones. */
    public static final int SUGGESTIONS_PER_PAGE = 3;
    /** API.md §8.9 {@code POST /outfits/wear}: 2–7 pieces. */
    public static final int MIN_PIECES = 2;
    public static final int MAX_PIECES = 7;
    /** Earrings, a necklace and a bag go together; two bags do not. */
    public static final int MAX_ACCESSORIES = 3;

    private static final Comparator<Piece> LEAST_RECENTLY_WORN = Comparator
            .comparing((Piece piece) -> piece.lastWornOn().orElse(LocalDate.MIN))
            .thenComparing(piece -> piece.id().toString());

    private OutfitEngine() {
    }

    /**
     * @param season  null for any season
     * @param shuffle 0 for the first page; each step returns the next page, wrapping around
     */
    public static Suggestions suggest(Collection<Piece> wardrobe, Occasion occasion, Season season, LocalDate today,
                                      int shuffle) {
        Map<ClothingCategory, List<Piece>> eligible = wardrobe.stream()
                .filter(piece -> piece.occasions().contains(occasion))
                .filter(piece -> suitsSeason(piece, season))
                .filter(piece -> !isRecentlyWorn(piece, today))
                .sorted(LEAST_RECENTLY_WORN)
                .collect(Collectors.groupingBy(Piece::category, () -> new EnumMap<>(ClothingCategory.class),
                        Collectors.toList()));
        List<Combination> ranked = baseOutfits(eligible).stream()
                .filter(base -> ColourCompatibility.score(colours(base)) > ColourCompatibility.CLASH)
                .map(base -> complete(base, eligible, today))
                .sorted(Comparator.comparingInt(Combination::score).reversed()
                        .thenComparing(combination -> mostRecentWear(combination.pieces()))
                        .thenComparing(combination -> key(combination.pieces())))
                .toList();
        if (ranked.isEmpty()) {
            return new Suggestions(List.of(), missingCategories(eligible));
        }
        int pages = (ranked.size() + SUGGESTIONS_PER_PAGE - 1) / SUGGESTIONS_PER_PAGE;
        int from = Math.floorMod(shuffle, pages) * SUGGESTIONS_PER_PAGE;
        return new Suggestions(ranked.subList(from, Math.min(from + SUGGESTIONS_PER_PAGE, ranked.size())), List.of());
    }

    /**
     * Whether the user may wear or save these pieces together for the occasion: the structure of
     * FR-WARD-04 and the occasion. Colours, season and recent wear are advice, not rules.
     */
    public static boolean isValidOutfit(Collection<Piece> pieces, Occasion occasion) {
        if (pieces.size() < MIN_PIECES || !suitsOccasion(pieces, occasion) || !goTogether(pieces)) {
            return false;
        }
        Set<ClothingCategory> present = pieces.stream().map(Piece::category).collect(Collectors.toSet());
        return present.contains(ClothingCategory.FOOTWEAR) && (present.stream().anyMatch(ClothingCategory::isOnePiece)
                || present.contains(ClothingCategory.TOP) && present.contains(ClothingCategory.BOTTOM));
    }

    /** Whether one person can wear these at once. The outfit may be incomplete, as on a trip (ADR 0032). */
    public static boolean goTogether(Collection<Piece> pieces) {
        if (pieces.isEmpty() || pieces.size() > MAX_PIECES || !accessoriesGoTogether(pieces)) {
            return false;
        }
        Map<ClothingCategory, Long> counts = pieces.stream()
                .filter(piece -> piece.category() != ClothingCategory.ACCESSORY)
                .collect(Collectors.groupingBy(Piece::category, () -> new EnumMap<>(ClothingCategory.class),
                        Collectors.counting()));
        long onePieces = counts.keySet().stream().filter(ClothingCategory::isOnePiece).count();
        boolean separates = counts.containsKey(ClothingCategory.TOP) || counts.containsKey(ClothingCategory.BOTTOM);
        return counts.values().stream().allMatch(count -> count == 1)
                && (onePieces == 0 || onePieces == 1 && !separates);
    }

    /** One main piece may come from a related occasion, as in the stylist's last-resort outfits. */
    private static boolean suitsOccasion(Collection<Piece> pieces, Occasion occasion) {
        List<Piece> others = pieces.stream().filter(piece -> !piece.occasions().contains(occasion)).toList();
        return others.isEmpty() || others.size() == 1 && others.stream().allMatch(piece ->
                piece.category() != ClothingCategory.OUTERWEAR && piece.category() != ClothingCategory.ACCESSORY
                        && piece.occasions().stream().anyMatch(occasion.related()::contains));
    }

    private static boolean accessoriesGoTogether(Collection<Piece> pieces) {
        List<Piece> accessories = pieces.stream()
                .filter(piece -> piece.category() == ClothingCategory.ACCESSORY).toList();
        return accessories.size() <= MAX_ACCESSORIES
                && accessories.stream().map(Piece::accessoryKind).distinct().count() == accessories.size();
    }

    static boolean isRecentlyWorn(Piece piece, LocalDate today) {
        return piece.lastWornOn().map(date -> date.isAfter(today.minusDays(RECENTLY_WORN_DAYS))).orElse(false);
    }

    private static boolean suitsSeason(Piece piece, Season season) {
        return season == null || season == Season.ALL || piece.seasons().contains(season)
                || piece.seasons().contains(Season.ALL);
    }

    private static List<List<Piece>> baseOutfits(Map<ClothingCategory, List<Piece>> eligible) {
        List<Piece> footwear = eligible.getOrDefault(ClothingCategory.FOOTWEAR, List.of());
        List<List<Piece>> bases = new ArrayList<>();
        for (Piece shoes : footwear) {
            for (Piece top : eligible.getOrDefault(ClothingCategory.TOP, List.of())) {
                for (Piece bottom : eligible.getOrDefault(ClothingCategory.BOTTOM, List.of())) {
                    bases.add(List.of(top, bottom, shoes));
                }
            }
            eligible.forEach((category, pieces) -> {
                if (category.isOnePiece()) {
                    pieces.forEach(onePiece -> bases.add(List.of(onePiece, shoes)));
                }
            });
        }
        return bases;
    }

    /** Adds the least recently worn Outerwear and Accessory that go with every base colour. */
    private static Combination complete(List<Piece> base, Map<ClothingCategory, List<Piece>> eligible,
                                        LocalDate today) {
        List<Piece> pieces = new ArrayList<>(base);
        addFirstMatching(pieces, base, eligible.getOrDefault(ClothingCategory.OUTERWEAR, List.of()));
        addFirstMatching(pieces, base, eligible.getOrDefault(ClothingCategory.ACCESSORY, List.of()));
        int score = ColourCompatibility.score(colours(base));
        return new Combination(List.copyOf(pieces), score, reason(base, score, pieces, today));
    }

    private static void addFirstMatching(List<Piece> pieces, List<Piece> base, List<Piece> extras) {
        extras.stream()
                .filter(extra -> base.stream().allMatch(piece ->
                        ColourCompatibility.goesWith(piece.colour(), extra.colour(), extra.category())))
                .findFirst()
                .ifPresent(pieces::add);
    }

    private static List<ClothingCategory> missingCategories(Map<ClothingCategory, List<Piece>> eligible) {
        List<ClothingCategory> missing = new ArrayList<>();
        boolean hasOnePiece = eligible.keySet().stream().anyMatch(ClothingCategory::isOnePiece);
        if (!hasOnePiece && !eligible.containsKey(ClothingCategory.TOP)) {
            missing.add(ClothingCategory.TOP);
        }
        if (!hasOnePiece && !eligible.containsKey(ClothingCategory.BOTTOM)) {
            missing.add(ClothingCategory.BOTTOM);
        }
        if (!eligible.containsKey(ClothingCategory.FOOTWEAR)) {
            missing.add(ClothingCategory.FOOTWEAR);
        }
        return List.copyOf(missing);
    }

    static String reason(List<Piece> base, int score, List<Piece> pieces, LocalDate today) {
        String colours;
        if (base.stream().allMatch(piece -> ColourCompatibility.isNeutral(piece.colour()))) {
            colours = "Neutral colours";
        } else if (score >= ColourCompatibility.GOOD) {
            colours = "Colours that go well together";
        } else if (score == ColourCompatibility.SAME_COLOUR) {
            colours = "One colour, head to toe";
        } else {
            colours = "Easy colour match";
        }
        LocalDate lastWorn = mostRecentWear(pieces);
        if (lastWorn.equals(LocalDate.MIN)) {
            return colours + ", not worn yet";
        }
        if (lastWorn.isBefore(today.minusDays(6))) {
            return colours + ", not worn this week";
        }
        return colours + ", last worn " + (today.toEpochDay() - lastWorn.toEpochDay()) + " days ago";
    }

    private static LocalDate mostRecentWear(List<Piece> pieces) {
        return pieces.stream()
                .map(piece -> piece.lastWornOn().orElse(LocalDate.MIN))
                .max(Comparator.naturalOrder())
                .orElse(LocalDate.MIN);
    }

    private static String key(List<Piece> pieces) {
        return pieces.stream().map(piece -> piece.id().toString()).sorted().collect(Collectors.joining(","));
    }

    private static List<ClothingColour> colours(List<Piece> pieces) {
        return pieces.stream().map(Piece::colour).toList();
    }

    /** What the engine needs to know about a clothing item. */
    public record Piece(UUID id, ClothingCategory category, Optional<ClothingType> type, ClothingColour colour,
                        Set<Occasion> occasions, Set<Season> seasons, Optional<LocalDate> lastWornOn) {

        public Piece {
            Objects.requireNonNull(id);
            Objects.requireNonNull(category);
            Objects.requireNonNull(type);
            Objects.requireNonNull(colour);
            occasions = Set.copyOf(occasions);
            seasons = Set.copyOf(seasons);
            Objects.requireNonNull(lastWornOn);
        }

        /** Two accessories of the same kind are not worn together. */
        ClothingType accessoryKind() {
            return type.orElse(ClothingType.OTHER_ACCESSORY);
        }
    }

    /** One suggested outfit; {@code score} is its colour score (0–100). */
    public record Combination(List<Piece> pieces, int score, String reason) {
    }

    /** FR-WARD-05/07: up to 3 combinations, or the categories needed before any is possible. */
    public record Suggestions(List<Combination> combinations, List<ClothingCategory> missingCategories) {
    }
}
