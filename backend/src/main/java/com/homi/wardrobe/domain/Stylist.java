package com.homi.wardrobe.domain;

import com.homi.wardrobe.domain.DayWeather.Band;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Scores outfits on several attributes at once and explains each one (ADR 0032). Pure. The rules
 * of FR-WARD-04 still hold: a valid structure, every piece suits the occasion, no clashing colours.
 * Only when those give fewer than {@link #OPTIONS_PER_PAGE} outfits may one piece come from a related
 * occasion, and the cons say so.
 * The occasion comes first: an outfit made for it always ranks above one that only suits it
 * ({@link Look#occasionTier}). Within the same tier, weather and freshness decide, then the user's wishes and the
 * colours. Each becomes the outfit's pros and cons.
 */
public final class Stylist {

    public static final int OPTIONS_PER_PAGE = 3;
    /** Only the best candidates are compared for variety; the rest could never be picked. */
    private static final int MAX_RANKED = 300;
    private static final int MAX_LAYERS = 3;
    private static final int MAX_REASONS = 5;
    private static final int SHARED_PIECE_PENALTY = 12;
    private static final int SHARED_EXTRA_PENALTY = 3;
    private static final int GOOD_SCORE = 75;
    private static final double WARMTH_TOLERANCE = 0.8;
    private static final Set<ClothingColour> PALE = Set.of(ClothingColour.WHITE, ClothingColour.BEIGE,
            ClothingColour.LIGHT_BLUE, ClothingColour.PINK, ClothingColour.YELLOW);

    private Stylist() {
    }

    /** What an outfit is judged on, most important first. */
    public enum Aspect {
        OCCASION("Most fitting for the occasion"), WEATHER("Best for the weather"), FRESHNESS("Freshest pick"),
        REQUEST("Closest to your request"), COLOUR("Best colour match");

        private final String title;

        Aspect(String title) {
            this.title = title;
        }
    }

    /** One outfit with its scores (0–100 per aspect and overall) and the reasons for and against it. */
    public record Look(List<Garment> pieces, int score, Map<Aspect, Integer> aspects, List<String> pros,
                       List<String> cons) {

        /** 2 when it is made for the occasion, 1 when it suits it, 0 when a piece is borrowed from another. */
        int occasionTier(Occasion occasion) {
            if (pieces.stream().anyMatch(garment -> !isMeantFor(garment, occasion))) {
                return 0;
            }
            return aspects.get(Aspect.OCCASION) >= GOOD_SCORE ? 2 : 1;
        }

        Set<UUID> ids() {
            return pieces.stream().map(garment -> garment.piece().id()).collect(Collectors.toSet());
        }
    }

    public record Option(String title, Look look) {
    }

    public record Options(List<Option> options, List<ClothingCategory> missingCategories) {
    }

    /**
     * Up to {@link #OPTIONS_PER_PAGE} different outfits. Pieces worn in the last 3 days (US-62) are
     * used only when there is nothing else, and then the cons say so.
     */
    public static Options options(Collection<Garment> wardrobe, StyleRequest request, Optional<DayWeather> weather,
                                  LocalDate day, int page) {
        List<Garment> rested = wardrobe.stream()
                .filter(garment -> !OutfitEngine.isRecentlyWorn(garment.piece(), day)).toList();
        List<Look> ranked = looks(rested, request, weather, day);
        if (ranked.size() < OPTIONS_PER_PAGE && rested.size() < wardrobe.size()) {
            Set<Set<UUID>> known = ranked.stream().map(Look::ids).collect(Collectors.toSet());
            List<Look> more = new ArrayList<>(ranked);
            looks(wardrobe, request, weather, day).stream().filter(look -> !known.contains(look.ids()))
                    .forEach(more::add);
            ranked = more;
        }
        if (!ranked.isEmpty() && ranked.size() < OPTIONS_PER_PAGE) {
            List<Look> more = new ArrayList<>(ranked);
            more.addAll(nearLooks(rested, request, weather, day));
            ranked = more;
        }
        if (ranked.isEmpty()) {
            return new Options(List.of(), missing(wardrobe, request.occasion()));
        }
        int pages = (ranked.size() + OPTIONS_PER_PAGE - 1) / OPTIONS_PER_PAGE;
        int skip = Math.floorMod(page, pages) * OPTIONS_PER_PAGE;
        List<Look> varied = pickVaried(ranked, request.occasion(), skip + OPTIONS_PER_PAGE);
        return new Options(titled(varied.subList(skip, varied.size()), skip == 0), List.of());
    }

    /** Every outfit for the occasion, best first. */
    static List<Look> looks(Collection<Garment> wardrobe, StyleRequest request, Optional<DayWeather> weather,
                            LocalDate day) {
        Map<ClothingCategory, List<Garment>> suitable = byCategory(wardrobe, Set.of(request.occasion()));
        return ranked(bases(suitable), suitable, request, weather, day);
    }

    /** Outfits with exactly one piece from a related occasion, best first. */
    private static List<Look> nearLooks(Collection<Garment> wardrobe, StyleRequest request,
                                        Optional<DayWeather> weather, LocalDate day) {
        Set<Occasion> near = EnumSet.copyOf(request.occasion().related());
        near.add(request.occasion());
        List<List<Garment>> bases = bases(byCategory(wardrobe, near)).stream()
                .filter(base -> base.stream().filter(garment -> !isMeantFor(garment, request.occasion())).count() == 1)
                .toList();
        return ranked(bases, byCategory(wardrobe, Set.of(request.occasion())), request, weather, day);
    }

    private static boolean isMeantFor(Garment garment, Occasion occasion) {
        return garment.piece().occasions().contains(occasion);
    }

    private static Map<ClothingCategory, List<Garment>> byCategory(Collection<Garment> wardrobe,
                                                                   Set<Occasion> occasions) {
        return wardrobe.stream()
                .filter(garment -> occasions.stream().anyMatch(occasion -> isMeantFor(garment, occasion)))
                .sorted(Comparator.comparing(garment -> garment.piece().id().toString()))
                .collect(Collectors.groupingBy(Garment::category, () -> new EnumMap<>(ClothingCategory.class),
                        Collectors.toList()));
    }

    private static List<Look> ranked(List<List<Garment>> bases, Map<ClothingCategory, List<Garment>> extras,
                                     StyleRequest request, Optional<DayWeather> weather, LocalDate day) {
        return bases.stream()
                .filter(base -> colourScore(base) > ColourCompatibility.CLASH)
                .map(base -> bestVersion(base, extras, request, weather, day))
                .sorted(Comparator.comparingInt((Look look) -> look.occasionTier(request.occasion()))
                        .thenComparingInt(Look::score).reversed().thenComparing(Stylist::key))
                .limit(MAX_RANKED)
                .toList();
    }

    static List<ClothingCategory> missing(Collection<Garment> wardrobe, Occasion occasion) {
        Set<ClothingCategory> present = wardrobe.stream()
                .filter(garment -> garment.piece().occasions().contains(occasion))
                .map(Garment::category).collect(Collectors.toSet());
        List<ClothingCategory> missing = new ArrayList<>();
        if (present.stream().noneMatch(ClothingCategory::isOnePiece)) {
            for (ClothingCategory needed : List.of(ClothingCategory.TOP, ClothingCategory.BOTTOM)) {
                if (!present.contains(needed)) {
                    missing.add(needed);
                }
            }
        }
        if (!present.contains(ClothingCategory.FOOTWEAR)) {
            missing.add(ClothingCategory.FOOTWEAR);
        }
        return List.copyOf(missing);
    }

    private static List<List<Garment>> bases(Map<ClothingCategory, List<Garment>> byCategory) {
        List<List<Garment>> bases = new ArrayList<>();
        for (Garment shoes : byCategory.getOrDefault(ClothingCategory.FOOTWEAR, List.of())) {
            for (Garment top : byCategory.getOrDefault(ClothingCategory.TOP, List.of())) {
                for (Garment bottom : byCategory.getOrDefault(ClothingCategory.BOTTOM, List.of())) {
                    bases.add(List.of(top, bottom, shoes));
                }
            }
            byCategory.forEach((category, garments) -> {
                if (category.isOnePiece()) {
                    garments.forEach(onePiece -> bases.add(List.of(onePiece, shoes)));
                }
            });
        }
        return bases;
    }

    /** Tries the base alone and with each suitable layer, then adds the accessories. */
    private static Look bestVersion(List<Garment> base, Map<ClothingCategory, List<Garment>> byCategory,
                                    StyleRequest request, Optional<DayWeather> weather, LocalDate day) {
        List<List<Garment>> versions = new ArrayList<>();
        versions.add(base);
        matching(base, byCategory.getOrDefault(ClothingCategory.OUTERWEAR, List.of()))
                .sorted(Comparator.comparingInt((Garment layer) -> layerFit(layer, weather)).reversed())
                .limit(MAX_LAYERS)
                .forEach(layer -> versions.add(with(base, layer)));
        List<Garment> accessories = accessories(base, byCategory.getOrDefault(ClothingCategory.ACCESSORY, List.of()),
                request.occasion(), weather);
        return versions.stream()
                .map(pieces -> with(pieces, accessories))
                .map(pieces -> judge(pieces, request, weather, day))
                .max(Comparator.comparingInt(Look::score))
                .orElseThrow();
    }

    /** The most useful accessory of each kind, up to {@link OutfitEngine#MAX_ACCESSORIES}. */
    private static List<Garment> accessories(List<Garment> base, List<Garment> owned, Occasion occasion,
                                             Optional<DayWeather> weather) {
        Map<ClothingType, Garment> bestOfKind = new EnumMap<>(ClothingType.class);
        matching(base, owned)
                .filter(extra -> usefulness(extra, occasion, weather) > 0)
                .sorted(byUsefulness(occasion, weather))
                .forEach(extra -> bestOfKind.putIfAbsent(extra.piece().accessoryKind(), extra));
        return bestOfKind.values().stream().sorted(byUsefulness(occasion, weather))
                .limit(OutfitEngine.MAX_ACCESSORIES).toList();
    }

    private static Comparator<Garment> byUsefulness(Occasion occasion, Optional<DayWeather> weather) {
        return Comparator.comparingInt((Garment extra) -> usefulness(extra, occasion, weather)).reversed();
    }

    /** 0 means it is better left at home, such as gloves on a warm day. */
    private static int usefulness(Garment extra, Occasion occasion, Optional<DayWeather> weather) {
        if (extra.rainReady() && weather.map(DayWeather::isWet).orElse(false)) {
            return 5;
        }
        Optional<Band> band = weather.map(DayWeather::band);
        boolean cold = band.filter(value -> value == Band.COLD).isPresent();
        boolean warm = band.filter(value -> value == Band.WARM || value == Band.HOT).isPresent();
        return switch (extra.piece().accessoryKind()) {
            case GLOVES -> cold ? 4 : 0;
            case SCARF -> cold ? 4 : warm ? 0 : 1;
            case CAP -> warm ? 3 : 1;
            case BAG -> 2;
            default -> extra.isJewellery() && isDressy(occasion) ? 3 : 1;
        };
    }

    static boolean isDressy(Occasion occasion) {
        return occasion == Occasion.PARTY || occasion == Occasion.ETHNIC_FESTIVE;
    }

    private static int layerFit(Garment layer, Optional<DayWeather> weather) {
        if (weather.isEmpty()) {
            return 0;
        }
        int wet = weather.get().isWet() && layer.rainReady() ? 3 : 0;
        return wet + (weather.get().band() == Band.COLD ? layer.warmth().ordinal() : -layer.warmth().ordinal());
    }

    static java.util.stream.Stream<Garment> matching(List<Garment> base, List<Garment> extras) {
        // Gold and silver go with every colour.
        return extras.stream().filter(extra -> extra.isJewellery() || base.stream().allMatch(piece ->
                ColourCompatibility.score(piece.colour(), extra.colour()) >= ColourCompatibility.OK));
    }

    private static List<Garment> with(List<Garment> pieces, Garment extra) {
        return with(pieces, List.of(extra));
    }

    private static List<Garment> with(List<Garment> pieces, List<Garment> extras) {
        List<Garment> all = new ArrayList<>(pieces);
        all.addAll(extras);
        return List.copyOf(all);
    }

    // ---- Scores ---------------------------------------------------------------------------------

    static Look judge(List<Garment> pieces, StyleRequest request, Optional<DayWeather> weather, LocalDate day) {
        Reasons reasons = new Reasons();
        Map<Aspect, Integer> aspects = new EnumMap<>(Aspect.class);
        aspects.put(Aspect.OCCASION, judgeOccasion(pieces, request.occasion(), reasons));
        weather.ifPresent(value -> aspects.put(Aspect.WEATHER, judgeWeather(pieces, value, reasons)));
        aspects.put(Aspect.FRESHNESS, judgeFreshness(pieces, day, reasons));
        if (request.hasWishes()) {
            aspects.put(Aspect.REQUEST, judgeRequest(pieces, request, reasons));
        }
        aspects.put(Aspect.COLOUR, judgeColour(pieces, reasons));
        if (pieces.stream().anyMatch(Garment::needsReview)) {
            reasons.con("Some tags were guessed from the photo, so check them");
        }
        if (reasons.cons.isEmpty()) {
            reasons.con(tradeOff(pieces, weather));
        }
        int weights = aspects.keySet().stream().mapToInt(Stylist::weight).sum();
        int total = aspects.entrySet().stream().mapToInt(entry -> weight(entry.getKey()) * entry.getValue()).sum();
        return new Look(pieces, Math.round((float) total / weights), Map.copyOf(aspects), reasons.pros(),
                reasons.cons());
    }

    private static int weight(Aspect aspect) {
        return switch (aspect) {
            case OCCASION -> 40;
            case WEATHER, FRESHNESS -> 20;
            case REQUEST -> 15;
            case COLOUR -> 10;
        };
    }

    private static int judgeColour(List<Garment> pieces, Reasons reasons) {
        List<Garment> base = body(pieces);
        int score = colourScore(base);
        long patterned = pieces.stream().filter(Garment::isPatterned).count();
        if (base.stream().allMatch(garment -> ColourCompatibility.isNeutral(garment.colour()))) {
            reasons.pro("Neutral colours that go together easily");
            score -= 5;
        } else if (score >= ColourCompatibility.GOOD) {
            reasons.pro("Colours that go well together");
        } else if (score == ColourCompatibility.SAME_COLOUR) {
            reasons.con("The same colour repeats, so it can look flat");
        } else {
            reasons.con("The colours work, but they are not a classic pairing");
        }
        if (patterned > 1) {
            reasons.con("More than one pattern competes for attention");
            score -= 25;
        } else if (patterned == 1) {
            reasons.pro("One pattern, balanced by plain pieces");
        }
        return clamp(score);
    }

    /** Layering on one scale: 0 is a light summer outfit, about 3 a warm outfit under a warm coat. */
    static double warmthOf(List<Garment> pieces) {
        double body = pieces.stream()
                .filter(garment -> !isExtra(garment) && garment.category() != ClothingCategory.FOOTWEAR)
                .mapToInt(garment -> garment.warmth().ordinal()).average().orElse(0);
        double layer = pieces.stream().filter(garment -> garment.category() == ClothingCategory.OUTERWEAR)
                .mapToDouble(garment -> 0.5 + 0.5 * garment.warmth().ordinal()).sum();
        return body + layer;
    }

    private static int judgeWeather(List<Garment> pieces, DayWeather weather, Reasons reasons) {
        double gap = warmthOf(pieces) - weather.band().idealWarmth;
        String feels = weather.feelsLikeC() + "°C";
        int score = 100 - (int) Math.round(35 * Math.abs(gap));
        if (Math.abs(gap) <= WARMTH_TOLERANCE) {
            reasons.pro(switch (weather.band()) {
                case HOT -> "Light enough for a day that feels like " + feels;
                case WARM -> "Comfortable for a day that feels like " + feels;
                case MILD -> "The right amount of layering for " + feels;
                case COLD -> "Warm layers for a day that feels like " + feels;
            });
        } else if (gap > 0) {
            reasons.con("May feel too warm when it feels like " + feels);
        } else {
            reasons.con("May feel cold when it feels like " + feels);
        }
        if (weather.isWet()) {
            Optional<Garment> cover = pieces.stream().filter(Garment::rainReady).findFirst();
            String chance = (weather.condition() == DayWeather.Condition.SNOW ? "Snow is likely" : "Rain is likely")
                    + weather.rainChance().map(percent -> " (" + percent + "%)").orElse("");
            if (cover.isPresent()) {
                reasons.pro(chance + " and your " + lower(cover.get().label()) + " can handle it");
            } else {
                reasons.con(chance + " and nothing here is rain-ready");
                score -= 25;
            }
            if (pieces.stream().anyMatch(garment -> garment.category() == ClothingCategory.BOTTOM
                    && PALE.contains(garment.colour()))) {
                reasons.con("Pale bottoms show splashes on a wet day");
                score -= 10;
            }
        }
        return clamp(score);
    }

    private static int judgeOccasion(List<Garment> pieces, Occasion occasion, Reasons reasons) {
        // A piece tagged for few occasions was made for them; one tagged for most is a fallback.
        // Layers and accessories follow the weather, so they don't change how well the outfit fits.
        double specific = body(pieces).stream()
                .mapToInt(garment -> 105 - 10 * garment.piece().occasions().size()).average().orElse(70);
        boolean formal = occasion == Occasion.FORMAL || occasion == Occasion.COLLEGE_OFFICE;
        if (formal && pieces.stream().anyMatch(garment -> garment.pattern().filter(pattern ->
                pattern == Pattern.PRINTED || pattern == Pattern.EMBELLISHED).isPresent())) {
            reasons.con("The print is less formal than plain pieces");
            specific -= 20;
        }
        Optional<Garment> jewellery = pieces.stream().filter(Garment::isJewellery).findFirst();
        if (isDressy(occasion) && jewellery.isPresent()) {
            reasons.pro("Your " + lower(jewellery.get().label()) + " dresses it up");
        } else if (isDressy(occasion) && pieces.stream().allMatch(garment -> ColourCompatibility.isNeutral(garment.colour()))
                && pieces.stream().noneMatch(Garment::isPatterned)) {
            reasons.con("Quite plain for a festive or party look");
            specific -= 10;
        }
        Optional<Garment> borrowed = pieces.stream().filter(garment -> !isMeantFor(garment, occasion)).findFirst();
        if (borrowed.isPresent()) {
            reasons.con("Your " + lower(borrowed.get().label()) + " is usually for other occasions");
            specific -= 30;
        } else if (specific >= GOOD_SCORE) {
            reasons.pro("Every piece is meant for this occasion");
        }
        return clamp((int) Math.round(specific));
    }

    private static int judgeFreshness(List<Garment> pieces, LocalDate day, Reasons reasons) {
        Optional<Garment> latest = pieces.stream().filter(garment -> garment.piece().lastWornOn().isPresent())
                .max(Comparator.comparing(garment -> garment.piece().lastWornOn().orElseThrow()));
        if (latest.isEmpty()) {
            reasons.pro("You haven't worn any of it yet");
            return 100;
        }
        long days = day.toEpochDay() - latest.get().piece().lastWornOn().orElseThrow().toEpochDay();
        if (days < OutfitEngine.RECENTLY_WORN_DAYS) {
            reasons.con("You wore your " + lower(latest.get().label()) + " in the last few days");
            return 20;
        }
        if (days >= 7) {
            reasons.pro("Nothing here was worn in the past week");
            return 90;
        }
        return 60;
    }

    private static int judgeRequest(List<Garment> pieces, StyleRequest request,
                                    Reasons reasons) {
        List<Integer> scores = new ArrayList<>();
        request.colour().ifPresent(colour -> {
            boolean hasColour = pieces.stream().anyMatch(garment -> garment.colour() == colour);
            reasons.add(hasColour, "Includes the " + words(colour) + " you asked for",
                    "Nothing " + words(colour) + " in this one");
            scores.add(hasColour ? 100 : 20);
        });
        for (StylePriority priority : StylePriority.values()) {
            if (request.wants(priority)) {
                scores.add(judgePriority(priority, pieces, reasons));
            }
        }
        return (int) Math.round(scores.stream().mapToInt(Integer::intValue).average().orElse(50));
    }

    private static int judgePriority(StylePriority priority, List<Garment> pieces, Reasons reasons) {
        double warmth = warmthOf(pieces);
        List<Garment> base = body(pieces);
        long bright = base.stream().filter(garment -> !ColourCompatibility.isNeutral(garment.colour())
                || garment.isPatterned()).count();
        boolean met = switch (priority) {
            case COMFORT -> pieces.stream().allMatch(garment -> garment.piece().occasions().contains(Occasion.CASUAL)
                    || garment.piece().occasions().contains(Occasion.GYM));
            case WARMTH -> warmth >= 2;
            case KEEP_COOL -> warmth <= 0.5;
            case RAIN_PROOF -> pieces.stream().anyMatch(Garment::rainReady);
            case SMART -> pieces.stream().allMatch(garment -> garment.piece().occasions().contains(Occasion.FORMAL)
                    || garment.piece().occasions().contains(Occasion.COLLEGE_OFFICE));
            case STAND_OUT -> bright > 0;
        };
        switch (priority) {
            case COMFORT -> reasons.add(met, "Easy, everyday pieces, as you wanted comfort",
                    "Dressier pieces, so less relaxed than you asked for");
            case WARMTH -> reasons.add(met, "Layered to keep you warm, as you asked", "Not as warm as you asked for");
            case KEEP_COOL -> reasons.add(met, "Light pieces to keep you cool, as you asked",
                    "Heavier than you asked for");
            case RAIN_PROOF -> reasons.add(met, "Has a rain-ready piece, as you asked",
                    "No rain-ready piece, though you asked for one");
            case SMART -> reasons.add(met, "Polished pieces, as you wanted a smart look",
                    "Some pieces are too relaxed for a smart look");
            case STAND_OUT -> reasons.add(met, "Has a colour or pattern that stands out, as you asked",
                    "All plain neutrals, so it won't stand out");
        }
        return met ? 100 : 25;
    }

    /** Every option names at least one honest trade-off. */
    private static String tradeOff(List<Garment> pieces, Optional<DayWeather> weather) {
        boolean layer = pieces.stream().anyMatch(garment -> garment.category() == ClothingCategory.OUTERWEAR);
        boolean accessory = pieces.stream().anyMatch(garment -> garment.category() == ClothingCategory.ACCESSORY);
        boolean hot = weather.map(value -> value.band() == Band.HOT).orElse(false);
        if (!layer && !hot) {
            return "No extra layer if the evening turns cooler";
        }
        if (!accessory) {
            return "No accessory to finish the look";
        }
        return layer ? "The extra layer is one more thing to carry" : "A simple look, so it won't surprise anyone";
    }

    // ---- Variety --------------------------------------------------------------------------------

    /** Picks the best look, then the best that differs from it, without giving up a better fit for the occasion. */
    private static List<Look> pickVaried(List<Look> ranked, Occasion occasion, int count) {
        List<Look> left = new ArrayList<>(ranked);
        List<Look> picked = new ArrayList<>();
        while (picked.size() < count && !left.isEmpty()) {
            Look next = left.stream()
                    .max(Comparator.comparingInt((Look look) -> look.occasionTier(occasion))
                            .thenComparingInt(look -> look.score() - overlap(look, picked)))
                    .orElseThrow();
            left.remove(next);
            picked.add(next);
        }
        return picked;
    }

    private static int overlap(Look look, List<Look> picked) {
        return picked.stream().mapToInt(other -> {
            Set<UUID> ids = other.ids();
            return look.pieces().stream().filter(garment -> ids.contains(garment.piece().id()))
                    .mapToInt(garment -> isExtra(garment) ? SHARED_EXTRA_PENALTY : SHARED_PIECE_PENALTY).sum();
        }).max().orElse(0);
    }

    /** The best match first; each other option is named after what it does better than that one. */
    private static List<Option> titled(List<Look> looks, boolean firstPage) {
        List<Option> options = new ArrayList<>();
        Set<Aspect> used = java.util.EnumSet.noneOf(Aspect.class);
        for (int i = 0; i < looks.size(); i++) {
            Look look = looks.get(i);
            if (i == 0) {
                options.add(new Option(firstPage ? "Best overall" : "Another good option", look));
                continue;
            }
            Look best = looks.get(0);
            Optional<Aspect> strength = look.aspects().entrySet().stream()
                    .filter(entry -> !used.contains(entry.getKey()))
                    .filter(entry -> entry.getValue() > best.aspects().getOrDefault(entry.getKey(), 0))
                    .max(Comparator.comparingInt((Map.Entry<Aspect, Integer> entry) -> entry.getValue()
                            - best.aspects().getOrDefault(entry.getKey(), 0)).thenComparing(Map.Entry::getKey))
                    .map(Map.Entry::getKey);
            strength.ifPresent(used::add);
            options.add(new Option(strength.map(aspect -> aspect.title).orElse("A different take"), look));
        }
        return List.copyOf(options);
    }

    static boolean isExtra(Garment garment) {
        return garment.category() == ClothingCategory.OUTERWEAR || garment.category() == ClothingCategory.ACCESSORY;
    }

    static List<Garment> body(List<Garment> pieces) {
        return pieces.stream().filter(garment -> !isExtra(garment)).toList();
    }

    private static int colourScore(List<Garment> pieces) {
        return ColourCompatibility.score(pieces.stream().map(Garment::colour).toList());
    }

    private static String key(Look look) {
        return look.ids().stream().map(UUID::toString).sorted().collect(Collectors.joining(","));
    }

    private static int clamp(int score) {
        return Math.max(0, Math.min(100, score));
    }

    static String words(Enum<?> value) {
        return value.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
    }

    /** "White shirt" inside a sentence is "white shirt"; "T-shirt" and "NASA tee" stay as they are. */
    static String lower(String label) {
        return label.length() > 1 && Character.isLowerCase(label.charAt(1))
                ? Character.toLowerCase(label.charAt(0)) + label.substring(1) : label;
    }

    private static final class Reasons {

        private final List<String> pros = new ArrayList<>();
        private final List<String> cons = new ArrayList<>();

        void pro(String reason) {
            pros.add(reason);
        }

        void con(String reason) {
            cons.add(reason);
        }

        void add(boolean good, String pro, String con) {
            if (good) {
                pro(pro);
            } else {
                con(con);
            }
        }

        List<String> pros() {
            return pros.stream().limit(MAX_REASONS).toList();
        }

        List<String> cons() {
            return cons.stream().limit(MAX_REASONS).toList();
        }
    }
}
