package com.homi.voice.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpokenTextTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 31);

    @Test
    void readsOnlyExactDaysAndTimes() {
        assertThat(SpokenText.parseDate("2027-01-01")).contains(LocalDate.of(2027, 1, 1));
        assertThat(SpokenText.parseDate("2026-W53")).isEmpty();
        assertThat(SpokenText.parseDate("2027-01")).isEmpty();
        assertThat(SpokenText.parseDate("")).isEmpty();
        assertThat(SpokenText.parseTime("18:30")).contains(LocalTime.of(18, 30));
        assertThat(SpokenText.parseTime("EV")).isEmpty();
        assertThat(SpokenText.parseTime("")).isEmpty();
    }

    @Test
    void wordsDaysAndTimesForSpeech() {
        assertThat(SpokenText.day(TODAY, TODAY)).isEqualTo("today");
        assertThat(SpokenText.day(TODAY.plusDays(1), TODAY)).isEqualTo("tomorrow");
        assertThat(SpokenText.day(TODAY.plusDays(2), TODAY)).isEqualTo("on Saturday, 2 January");
        assertThat(SpokenText.time(LocalTime.of(18, 0))).isEqualTo("6 PM");
        assertThat(SpokenText.time(LocalTime.of(0, 5))).isEqualTo("12:05 AM");
    }

    @Test
    void shortensLongLists() {
        assertThat(SpokenText.list(List.of("a"), 3)).isEqualTo("a");
        assertThat(SpokenText.list(List.of("a", "b"), 3)).isEqualTo("a and b");
        assertThat(SpokenText.list(List.of("a", "b", "c"), 3)).isEqualTo("a, b and c");
        assertThat(SpokenText.list(List.of("a", "b", "c", "d", "e"), 3)).isEqualTo("a, b, c and 2 more");
    }
}
