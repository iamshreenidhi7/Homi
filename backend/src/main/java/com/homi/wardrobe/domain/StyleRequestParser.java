package com.homi.wardrobe.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Understands a request such as "office party tomorrow, something red and comfy" with fixed word
 * lists (ADR 0032): predictable, free, and nothing the user types leaves the server.
 */
public final class StyleRequestParser {

    /** Checked in order, so "office party" is a party and "wedding interview" is festive. */
    private static final Map<Occasion, List<String>> OCCASION_WORDS = new LinkedHashMap<>();
    private static final Map<StylePriority, List<String>> PRIORITY_WORDS = new LinkedHashMap<>();
    /** Longer names first, so "light blue" is not read as "blue". */
    private static final Map<String, ClothingColour> COLOUR_WORDS = new LinkedHashMap<>();

    static {
        OCCASION_WORDS.put(Occasion.GYM, List.of("gym", "workout", "work out", "run", "running", "yoga", "sports",
                "exercise", "jogging", "zumba", "badminton", "cricket", "football", "cycling", "marathon"));
        OCCASION_WORDS.put(Occasion.ETHNIC_FESTIVE, List.of("wedding", "festival", "festive", "ethnic", "puja",
                "pooja", "diwali", "eid", "navratri", "sangeet", "mehendi", "onam", "pongal", "traditional",
                "weddings", "shaadi", "haldi", "reception", "engagement", "garba", "dandiya", "holi", "rakhi",
                "raksha bandhan", "ganesh chaturthi", "durga puja", "karva chauth", "ugadi", "bihu", "lohri", "temple",
                "housewarming", "family function"));
        OCCASION_WORDS.put(Occasion.PARTY, List.of("party", "birthday", "club", "clubbing", "date", "date night",
                "night out", "concert", "dinner", "parties", "anniversary", "cocktail", "cocktails", "farewell",
                "freshers", "new year", "prom", "celebration", "pub", "bar"));
        OCCASION_WORDS.put(Occasion.FORMAL, List.of("formal", "interview", "presentation", "conference", "ceremony",
                "convocation", "client", "graduation", "seminar", "gala", "corporate", "job fair", "viva"));
        OCCASION_WORDS.put(Occasion.COLLEGE_OFFICE, List.of("college", "office", "work", "class", "classes",
                "lecture", "meeting", "campus", "university", "school", "internship", "exam", "library", "workshop"));
        OCCASION_WORDS.put(Occasion.CASUAL, List.of("casual", "brunch", "movie", "shopping", "walk", "coffee",
                "errands", "picnic", "hangout", "travel", "home", "lunch", "beach", "cafe", "mall", "park", "market",
                "airport", "road trip", "day out", "sightseeing", "friends"));

        PRIORITY_WORDS.put(StylePriority.COMFORT, List.of("comfortable", "comfy", "relaxed", "easy", "cozy", "cosy"));
        PRIORITY_WORDS.put(StylePriority.WARMTH, List.of("warm", "cold", "chilly", "winter", "layers", "freezing",
                "cozy", "cosy"));
        PRIORITY_WORDS.put(StylePriority.KEEP_COOL, List.of("hot", "summer", "breathable", "airy", "humid", "sweaty"));
        PRIORITY_WORDS.put(StylePriority.RAIN_PROOF, List.of("rain", "rainy", "raining", "monsoon", "wet",
                "waterproof"));
        PRIORITY_WORDS.put(StylePriority.SMART, List.of("smart", "polished", "elegant", "classy", "professional",
                "sharp", "dressy"));
        PRIORITY_WORDS.put(StylePriority.STAND_OUT, List.of("stand out", "bold", "bright", "colourful", "colorful",
                "statement", "striking", "fun"));

        COLOUR_WORDS.put("light blue", ClothingColour.LIGHT_BLUE);
        COLOUR_WORDS.put("sky blue", ClothingColour.LIGHT_BLUE);
        COLOUR_WORDS.put("navy", ClothingColour.NAVY);
        for (ClothingColour colour : ClothingColour.values()) {
            COLOUR_WORDS.putIfAbsent(colour.name().toLowerCase(Locale.ROOT).replace('_', ' '), colour);
        }
        COLOUR_WORDS.put("gray", ClothingColour.GREY);
        COLOUR_WORDS.put("burgundy", ClothingColour.MAROON);
        COLOUR_WORDS.put("cream", ClothingColour.BEIGE);
    }

    private StyleRequestParser() {
    }

    /** Each part is empty when the words don't say. */
    public record Understood(Optional<Occasion> occasion, Optional<LocalDate> date, Set<StylePriority> priorities,
                             Optional<ClothingColour> colour) {
    }

    public static Understood parse(String text, LocalDate today) {
        String words = " " + (text == null ? "" : text).toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z]+", " ").strip() + " ";
        Set<StylePriority> priorities = EnumSet.noneOf(StylePriority.class);
        PRIORITY_WORDS.forEach((priority, triggers) -> {
            if (containsAny(words, triggers)) {
                priorities.add(priority);
            }
        });
        return new Understood(
                OCCASION_WORDS.entrySet().stream().filter(entry -> containsAny(words, entry.getValue()))
                        .map(Map.Entry::getKey).findFirst(),
                date(words, today), Set.copyOf(priorities), colour(words));
    }

    private static Optional<ClothingColour> colour(String words) {
        return COLOUR_WORDS.entrySet().stream()
                .filter(entry -> has(words, entry.getKey()) && !has(words, "no " + entry.getKey())
                        && !has(words, "not " + entry.getKey()))
                .map(Map.Entry::getValue)
                .findFirst();
    }

    private static Optional<LocalDate> date(String words, LocalDate today) {
        if (has(words, "day after tomorrow")) {
            return Optional.of(today.plusDays(2));
        }
        if (has(words, "tomorrow")) {
            return Optional.of(today.plusDays(1));
        }
        if (has(words, "today") || has(words, "tonight")) {
            return Optional.of(today);
        }
        for (DayOfWeek day : DayOfWeek.values()) {
            if (has(words, day.name().toLowerCase(Locale.ROOT))) {
                return Optional.of(today.with(TemporalAdjusters.nextOrSame(day)));
            }
        }
        return has(words, "weekend") ? Optional.of(today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY)))
                : Optional.empty();
    }

    private static boolean containsAny(String words, List<String> triggers) {
        return triggers.stream().anyMatch(trigger -> has(words, trigger));
    }

    private static boolean has(String words, String trigger) {
        return words.contains(" " + trigger + " ");
    }
}
