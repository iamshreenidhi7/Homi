package com.homi.wardrobe.domain;

import static com.homi.wardrobe.domain.Clothes.TODAY;
import static com.homi.wardrobe.domain.Clothes.garment;
import static com.homi.wardrobe.domain.Clothes.weather;
import static com.homi.wardrobe.domain.Occasion.CASUAL;
import static com.homi.wardrobe.domain.Occasion.FORMAL;
import static com.homi.wardrobe.domain.Occasion.PARTY;
import static org.assertj.core.api.Assertions.assertThat;

import com.homi.wardrobe.domain.TripPlanner.Day;
import com.homi.wardrobe.domain.TripPlanner.Plan;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** ADR 0032: the travel backpack. */
class TripPlannerTest {

    private final List<Garment> wardrobe = List.of(
            garment("White tee", ClothingCategory.TOP, ClothingColour.WHITE, Warmth.LIGHT, CASUAL),
            garment("Grey tee", ClothingCategory.TOP, ClothingColour.GREY, Warmth.LIGHT, CASUAL),
            garment("Navy polo", ClothingCategory.TOP, ClothingColour.NAVY, Warmth.LIGHT, CASUAL),
            garment("Olive shirt", ClothingCategory.TOP, ClothingColour.OLIVE, Warmth.MEDIUM, CASUAL),
            garment("Jeans", ClothingCategory.BOTTOM, ClothingColour.BLUE, Warmth.MEDIUM, CASUAL),
            garment("Chinos", ClothingCategory.BOTTOM, ClothingColour.BEIGE, Warmth.MEDIUM, CASUAL),
            garment("Sneakers", ClothingCategory.FOOTWEAR, ClothingColour.WHITE, Warmth.MEDIUM, CASUAL),
            garment("Loafers", ClothingCategory.FOOTWEAR, ClothingColour.BROWN, Warmth.MEDIUM, CASUAL),
            garment("Parka", ClothingCategory.OUTERWEAR, ClothingColour.BLACK, Warmth.WARM, CASUAL));

    @Test
    void sharesPurposesBetweenCasualTravelDays() {
        assertThat(TripPlanner.spreadOccasions(5, List.of(FORMAL, PARTY)))
                .containsExactly(CASUAL, FORMAL, PARTY, FORMAL, CASUAL);
        assertThat(TripPlanner.spreadOccasions(2, List.of(FORMAL))).containsExactly(FORMAL, FORMAL);
    }

    @Test
    void reWearsShoesAndBottomsButChangesTops() {
        Plan plan = TripPlanner.plan(wardrobe, days(4, 24, 0), BagSize.BACKPACK, Set.of());

        assertThat(plan.days()).allSatisfy(day -> assertThat(day.look()).isPresent());
        assertThat(count(plan, ClothingCategory.FOOTWEAR)).isEqualTo(1);
        assertThat(count(plan, ClothingCategory.TOP)).isEqualTo(4);
        assertThat(plan.spaceUsed()).isLessThanOrEqualTo(plan.capacity());
        assertThat(plan.clothes()).anySatisfy(item -> assertThat(item.wornDates()).hasSize(4));
    }

    @Test
    void theFirstOutfitIsWornNotPacked() {
        Plan plan = TripPlanner.plan(wardrobe, days(1, 24, 0), BagSize.DAYPACK, Set.of());

        assertThat(plan.clothes()).allMatch(TripPlanner.PackedGarment::wornInTransit);
        assertThat(plan.spaceUsed()).isZero();
    }

    @Test
    void packsForTheWeather() {
        Plan cold = TripPlanner.plan(wardrobe, days(3, 4, 90), BagSize.BACKPACK, Set.of());

        assertThat(cold.clothes()).extracting(item -> item.garment().label()).contains("Parka");
        assertThat(codes(cold)).contains("THERMALS", "UMBRELLA").doesNotContain("SUNSCREEN");
        assertThat(cold.gaps()).extracting(WardrobeGaps.Gap::title).anyMatch(title -> title.contains("rain jacket"));
        assertThat(codes(TripPlanner.plan(wardrobe, days(3, 34, 0), BagSize.BACKPACK, Set.of())))
                .contains("SUNSCREEN").doesNotContain("THERMALS", "UMBRELLA");
    }

    @Test
    void aDayWithoutAnOutfitSaysWhatToAdd() {
        Plan plan = TripPlanner.plan(wardrobe, List.of(new Day(TODAY, FORMAL, Optional.empty())), BagSize.SUITCASE, Set.of());

        assertThat(plan.days().get(0).look()).isEmpty();
        assertThat(plan.gaps()).extracting(WardrobeGaps.Gap::category)
                .contains(ClothingCategory.TOP, ClothingCategory.BOTTOM, ClothingCategory.FOOTWEAR);
        assertThat(TripPlanner.plan(List.of(), days(2, 20, 0), BagSize.DAYPACK, Set.of()).clothes()).isEmpty();
    }

    @Test
    void whatStaysAtHomeIsNeverSuggested() {
        Garment sneakers = named("Sneakers");
        Plan plan = TripPlanner.plan(wardrobe, days(4, 24, 0), BagSize.BACKPACK, Set.of(id("Sneakers")));

        assertThat(plan.days()).allSatisfy(day -> assertThat(day.look().orElseThrow().ids())
                .doesNotContain(sneakers.piece().id()).contains(id("Loafers")));
        // With all shoes left behind there is no outfit, but nothing needs buying either.
        Plan barefoot = TripPlanner.plan(wardrobe, days(2, 24, 0), BagSize.BACKPACK, Set.of(id("Sneakers"), id("Loafers")));
        assertThat(barefoot.days()).allSatisfy(day -> assertThat(day.look()).isEmpty());
        assertThat(barefoot.gaps()).extracting(WardrobeGaps.Gap::category).doesNotContain(ClothingCategory.FOOTWEAR);
    }

    @Test
    void keepsThePiecesTheUserPickedAndPlansTheOtherDaysAroundThem() {
        List<Day> days = days(3, 24, 0);
        List<UUID> picked = List.of(id("Loafers"), id("Olive shirt"), id("Chinos"));
        days.set(2, new Day(TODAY.plusDays(2), CASUAL, days.get(2).weather(), Optional.of(picked)));

        Plan plan = TripPlanner.plan(wardrobe, days, BagSize.DAYPACK, Set.of());

        assertThat(plan.days().get(2).look().orElseThrow().ids()).containsExactlyInAnyOrderElementsOf(picked);
        assertThat(count(plan, ClothingCategory.FOOTWEAR)).isEqualTo(1);
        assertThat(plan.days().get(0).look().orElseThrow().pros()).noneMatch(pro -> pro.startsWith("Re-wears"));
        assertThat(plan.days().get(2).look().orElseThrow().pros()).anyMatch(pro -> pro.startsWith("Re-wears"));
    }

    @Test
    void anIncompleteOrEmptyDayStaysAsPacked() {
        Plan plan = TripPlanner.plan(wardrobe, List.of(
                new Day(TODAY, CASUAL, Optional.empty(), Optional.of(List.of(id("Parka")))),
                new Day(TODAY.plusDays(1), CASUAL, Optional.empty(), Optional.of(List.of()))), BagSize.DAYPACK, Set.of());

        assertThat(plan.days().get(0).look().orElseThrow().pieces()).hasSize(1);
        assertThat(plan.days().get(0).look().orElseThrow().pros()).isNotEmpty();
        assertThat(plan.days().get(1).look()).isEmpty();
    }

    private Garment named(String label) {
        return wardrobe.stream().filter(garment -> garment.label().equals(label)).findFirst().orElseThrow();
    }

    private UUID id(String label) {
        return named(label).piece().id();
    }

    private static List<Day> days(int count, int feelsLike, int rain) {
        List<Day> days = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            days.add(new Day(TODAY.plusDays(i), CASUAL, Optional.of(weather(TODAY.plusDays(i), feelsLike, rain))));
        }
        return days;
    }

    private static long count(Plan plan, ClothingCategory category) {
        return plan.clothes().stream().filter(item -> item.garment().category() == category).count();
    }

    private static List<String> codes(Plan plan) {
        return plan.essentials().stream().map(TripPlanner.Essential::code).toList();
    }
}
