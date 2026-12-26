package com.homi.voice.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/** Reads Alexa's date and time slot values and words them for speech. */
public final class SpokenText {

    private static final DateTimeFormatter WHOLE_HOUR = DateTimeFormatter.ofPattern("h a", Locale.ENGLISH);
    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH);

    private SpokenText() {
    }

    /** {@code AMAZON.DATE}: only exact days; weeks, months and seasons ("2026-W53") are empty. */
    public static Optional<LocalDate> parseDate(String slotValue) {
        try {
            return Optional.of(LocalDate.parse(slotValue));
        } catch (DateTimeParseException notADay) {
            return Optional.empty();
        }
    }

    /** {@code AMAZON.TIME}: only exact times; "MO", "EV" and other parts of the day are empty. */
    public static Optional<LocalTime> parseTime(String slotValue) {
        try {
            return Optional.of(LocalTime.parse(slotValue).withSecond(0).withNano(0));
        } catch (DateTimeParseException notATime) {
            return Optional.empty();
        }
    }

    /** "6 PM" or "6:30 PM". */
    public static String time(LocalTime time) {
        return (time.getMinute() == 0 ? WHOLE_HOUR : HOUR_MINUTE).format(time);
    }

    /** "today", "tomorrow" or "on Friday, 1 January". */
    public static String day(LocalDate date, LocalDate today) {
        if (date.equals(today)) {
            return "today";
        }
        return date.equals(today.plusDays(1)) ? "tomorrow" : "on " + DAY.format(date);
    }

    /** "a", "a and b", "a, b and c"; past {@code max} items the rest become "2 more". */
    public static String list(List<String> items, int max) {
        List<String> spoken = items.size() <= max ? items
                : Stream.concat(items.stream().limit(max),
                        Stream.of((items.size() - max) + " more")).toList();
        if (spoken.size() == 1) {
            return spoken.getFirst();
        }
        return String.join(", ", spoken.subList(0, spoken.size() - 1)) + " and " + spoken.getLast();
    }
}
