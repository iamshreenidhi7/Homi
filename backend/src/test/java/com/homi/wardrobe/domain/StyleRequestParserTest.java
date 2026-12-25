package com.homi.wardrobe.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.homi.wardrobe.domain.StyleRequestParser.Understood;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** ADR 0032: understanding a typed outfit request. 10 December 2026 is a Thursday. */
class StyleRequestParserTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    @Test
    void readsOccasionDayColourAndWishes() {
        Understood result = parse("Office PARTY tomorrow - something red, comfy & bold!");

        assertThat(result.occasion()).contains(Occasion.PARTY);
        assertThat(result.date()).contains(TODAY.plusDays(1));
        assertThat(result.colour()).contains(ClothingColour.RED);
        assertThat(result.priorities()).containsExactlyInAnyOrder(StylePriority.COMFORT, StylePriority.STAND_OUT);
    }

    @Test
    void readsWeekdaysAndTwoWordColours() {
        assertThat(parse("interview on monday").date()).contains(LocalDate.of(2026, 12, 14));
        assertThat(parse("interview on monday").occasion()).contains(Occasion.FORMAL);
        assertThat(parse("day after tomorrow").date()).contains(TODAY.plusDays(2));
        assertThat(parse("brunch at the weekend").date()).contains(LocalDate.of(2026, 12, 12));
        assertThat(parse("a light blue shirt").colour()).contains(ClothingColour.LIGHT_BLUE);
    }

    @Test
    void matchesWholeWordsAndRespectsNo() {
        Understood result = parse("training with fred, no red");

        assertThat(result.priorities()).isEmpty();
        assertThat(result.colour()).isEmpty();
        assertThat(result.occasion()).isEmpty();
    }

    @Test
    void knowsManyNamesForAnOccasion() {
        assertThat(parse("cousin's haldi").occasion()).contains(Occasion.ETHNIC_FESTIVE);
        assertThat(parse("college farewell").occasion()).contains(Occasion.PARTY);
        assertThat(parse("graduation day").occasion()).contains(Occasion.FORMAL);
        assertThat(parse("exam at the university").occasion()).contains(Occasion.COLLEGE_OFFICE);
        assertThat(parse("beach with friends").occasion()).contains(Occasion.CASUAL);
        assertThat(parse("badminton").occasion()).contains(Occasion.GYM);
    }

    @Test
    void understandsNothingFromNothing() {
        assertThat(parse(null).occasion()).isEmpty();
        assertThat(parse("  ").date()).isEmpty();
    }

    private static Understood parse(String text) {
        return StyleRequestParser.parse(text, TODAY);
    }
}
