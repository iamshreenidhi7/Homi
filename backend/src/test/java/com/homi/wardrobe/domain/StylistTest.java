package com.homi.wardrobe.domain;

import static com.homi.wardrobe.domain.Clothes.TODAY;
import static com.homi.wardrobe.domain.Clothes.garment;
import static com.homi.wardrobe.domain.Clothes.patterned;
import static com.homi.wardrobe.domain.Clothes.rainReady;
import static com.homi.wardrobe.domain.Clothes.weather;
import static com.homi.wardrobe.domain.Clothes.worn;
import static com.homi.wardrobe.domain.Occasion.CASUAL;
import static org.assertj.core.api.Assertions.assertThat;

import com.homi.wardrobe.domain.Stylist.Aspect;
import com.homi.wardrobe.domain.Stylist.Option;
import com.homi.wardrobe.domain.Stylist.Options;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** ADR 0032, US-64: scoring on several attributes, pros and cons, variety and gaps. */
class StylistTest {

    private final Garment tee = garment("White tee", ClothingCategory.TOP, ClothingColour.WHITE, Warmth.LIGHT, CASUAL);
    private final Garment sweater = garment("Red sweater", ClothingCategory.TOP, ClothingColour.RED, Warmth.WARM,
            CASUAL);
    private final Garment jeans = garment("Blue jeans", ClothingCategory.BOTTOM, ClothingColour.BLUE, Warmth.MEDIUM,
            CASUAL);
    private final Garment shorts = garment("Beige shorts", ClothingCategory.BOTTOM, ClothingColour.BEIGE, Warmth.LIGHT,
            CASUAL);
    private final Garment sneakers = garment("Black sneakers", ClothingCategory.FOOTWEAR, ClothingColour.BLACK,
            Warmth.MEDIUM, CASUAL);
    private final Garment raincoat = rainReady(garment("Navy raincoat", ClothingCategory.OUTERWEAR,
            ClothingColour.NAVY, Warmth.LIGHT, CASUAL));
    private final Garment coat = garment("Black coat", ClothingCategory.OUTERWEAR, ClothingColour.BLACK, Warmth.WARM,
            CASUAL);
    private final List<Garment> wardrobe = List.of(tee, sweater, jeans, shorts, sneakers, raincoat, coat);

    @Test
    void dressesForTheTemperature_US_64() {
        assertThat(best(wardrobe, request(), 34, 0).pieces()).containsExactlyInAnyOrder(tee, shorts, sneakers);
        assertThat(best(wardrobe, request(), 6, 0).pieces()).contains(sweater, coat);
    }

    @Test
    void addsARainReadyLayerWhenRainIsLikely() {
        Stylist.Look look = best(wardrobe, request(), 25, 80);

        assertThat(look.pieces()).contains(raincoat);
        assertThat(look.pros()).anyMatch(pro -> pro.contains("Rain is likely (80%)") && pro.contains("navy raincoat"));
    }

    @Test
    void combinesDifferentAccessoriesThatSuitTheDay() {
        List<Garment> all = new java.util.ArrayList<>(wardrobe);
        Garment earrings = Clothes.accessory("Gold earrings", ClothingType.EARRINGS, ClothingColour.YELLOW, CASUAL);
        Garment bag = Clothes.accessory("Black tote", ClothingType.BAG, ClothingColour.BLACK, CASUAL);
        Garment secondBag = Clothes.accessory("Black sling", ClothingType.BAG, ClothingColour.BLACK, CASUAL);
        Garment gloves = Clothes.accessory("Black gloves", ClothingType.GLOVES, ClothingColour.BLACK, CASUAL);
        all.addAll(List.of(earrings, bag, secondBag, gloves));

        assertThat(best(all, request(), 34, 0).pieces()).contains(earrings).doesNotContain(gloves)
                .filteredOn(piece -> piece.type().filter(type -> type == ClothingType.BAG).isPresent()).hasSize(1);
        assertThat(best(all, request(), 6, 0).pieces()).contains(gloves);
    }

    @Test
    void aKurtaSetNeedsOnlyShoesAndJewelleryDressesItUp() {
        Garment set = garment("Maroon kurta set", ClothingCategory.KURTA_SET, ClothingColour.MAROON, Warmth.MEDIUM,
                Occasion.ETHNIC_FESTIVE);
        Garment juttis = garment("Beige juttis", ClothingCategory.FOOTWEAR, ClothingColour.BEIGE, Warmth.MEDIUM,
                Occasion.ETHNIC_FESTIVE);
        Garment necklace = Clothes.accessory("Gold necklace", ClothingType.NECKLACE, ClothingColour.YELLOW,
                Occasion.ETHNIC_FESTIVE);
        StyleRequest festive = StyleRequest.forOccasion(Occasion.ETHNIC_FESTIVE);

        Stylist.Look look = Stylist.options(List.of(set, juttis, necklace), festive, Optional.empty(), TODAY, 0)
                .options().get(0).look();

        assertThat(look.pieces()).containsExactly(set, juttis, necklace);
        assertThat(look.pros()).contains("Dressed up with your gold necklace");
        assertThat(WardrobeGaps.find(List.of(juttis), festive, Optional.empty(),
                Stylist.missing(List.of(juttis), Occasion.ETHNIC_FESTIVE), 0))
                .extracting(WardrobeGaps.Gap::category).containsExactly(ClothingCategory.KURTA_SET);
    }

    @Test
    void everyOptionHasProsAndConsAndOptionsDiffer() {
        Options result = Stylist.options(wardrobe, request(), Optional.of(weather(TODAY, 25, 10)), TODAY, 0);

        assertThat(result.options()).hasSize(3);
        assertThat(result.options().get(0).title()).isEqualTo("Best overall");
        assertThat(result.options()).allSatisfy(option -> {
            assertThat(option.look().pros()).isNotEmpty();
            assertThat(option.look().cons()).isNotEmpty();
            assertThat(option.look().aspects()).containsOnlyKeys(Aspect.OCCASION, Aspect.WEATHER);
            assertThat(option.look().score()).isBetween(0, 100);
        });
        Set<Set<ClothingColour>> bodies = new HashSet<>();
        for (Option option : result.options()) {
            bodies.add(Set.copyOf(option.look().pieces().stream()
                    .filter(piece -> piece.category() == ClothingCategory.TOP
                            || piece.category() == ClothingCategory.BOTTOM)
                    .map(Garment::colour).toList()));
        }
        assertThat(bodies).hasSize(3);
    }

    @Test
    void theOccasionBeatsTheWeatherAndFreshness() {
        Occasion office = Occasion.COLLEGE_OFFICE;
        Garment woolDress = worn(garment("Wool office dress", ClothingCategory.DRESS, ClothingColour.NAVY,
                Warmth.WARM, office), TODAY.minusDays(4));
        Garment linenDress = garment("Linen dress", ClothingCategory.DRESS, ClothingColour.NAVY, Warmth.LIGHT,
                office, CASUAL, Occasion.PARTY, Occasion.GYM);
        Garment flats = garment("Brown flats", ClothingCategory.FOOTWEAR, ClothingColour.BROWN, Warmth.LIGHT,
                office, CASUAL, Occasion.PARTY, Occasion.GYM);

        List<Option> options = Stylist.options(List.of(woolDress, linenDress, flats),
                StyleRequest.forOccasion(office), Optional.of(weather(TODAY, 36, 0)), TODAY, 0).options();

        assertThat(options).hasSize(2);
        Stylist.Look first = options.get(0).look();
        Stylist.Look second = options.get(1).look();
        assertThat(first.pieces()).contains(woolDress);
        assertThat(first.pros().get(0)).isEqualTo("Every piece is meant for this occasion");
        assertThat(second.aspects().get(Aspect.WEATHER)).isGreaterThan(first.aspects().get(Aspect.WEATHER));
    }

    @Test
    void weatherAndFreshnessDecideBetweenEquallyFittingOutfits() {
        Garment linen = garment("Linen tee", ClothingCategory.TOP, ClothingColour.WHITE, Warmth.LIGHT, CASUAL);
        Garment wool = garment("Wool tee", ClothingCategory.TOP, ClothingColour.WHITE, Warmth.WARM, CASUAL);
        assertThat(best(List.of(linen, wool, shorts, sneakers), request(), 35, 0).pieces()).contains(linen);
        assertThat(best(List.of(linen, wool, jeans, sneakers), request(), 5, 0).pieces()).contains(wool);

        Garment wornLinen = worn(linen, TODAY.minusDays(4));
        assertThat(best(List.of(wornLinen, tee, shorts, sneakers), request(), 35, 0).pieces()).contains(tee);
    }

    @Test
    void honoursTheColourAndPrioritiesAsked() {
        StyleRequest red = new StyleRequest(CASUAL, Set.of(StylePriority.STAND_OUT), Optional.of(ClothingColour.RED));

        Stylist.Look look = Stylist.options(wardrobe, red, Optional.empty(), TODAY, 0).options().get(0).look();

        assertThat(look.pieces()).contains(sweater);
        assertThat(look.pros()).contains("Includes the red you asked for");
        assertThat(look.aspects()).containsOnlyKeys(Aspect.OCCASION);
        assertThat(look.score()).isEqualTo(look.aspects().get(Aspect.OCCASION));
    }

    @Test
    void anAccessoryMayMatchTheShoes() {
        Garment shoes = garment("Brown loafers", ClothingCategory.FOOTWEAR, ClothingColour.BROWN, Warmth.LIGHT, CASUAL);
        Garment brownBag = Clothes.accessory("Brown tote", ClothingType.BAG, ClothingColour.BROWN, CASUAL);
        Garment brownJacket = garment("Brown jacket", ClothingCategory.OUTERWEAR, ClothingColour.BROWN, Warmth.LIGHT,
                CASUAL);

        assertThat(Stylist.matching(List.of(tee, jeans, shoes), List.of(brownBag, brownJacket)))
                .containsExactly(brownBag);
        Garment pinkShoes = garment("Pink flats", ClothingCategory.FOOTWEAR, ClothingColour.PINK, Warmth.LIGHT, CASUAL);
        Garment redBag = Clothes.accessory("Red bag", ClothingType.BAG, ClothingColour.RED, CASUAL);
        assertThat(Stylist.matching(List.of(tee, jeans, pinkShoes), List.of(redBag))).isEmpty();
    }

    @Test
    void neverCombinesClashingColours() {
        Garment pink = garment("Pink skirt", ClothingCategory.BOTTOM, ClothingColour.PINK, Warmth.LIGHT, CASUAL);

        Options result = Stylist.options(List.of(sweater, pink, sneakers), request(), Optional.empty(), TODAY, 0);

        assertThat(result.options()).isEmpty();
        assertThat(result.missingCategories()).isEmpty();
        assertThat(WardrobeGaps.find(List.of(sweater, pink, sneakers), request(), Optional.empty(), List.of(), 0))
                .extracting(WardrobeGaps.Gap::title).anyMatch(title -> title.contains("neutral bottom"));
    }

    @Test
    void usesRecentlyWornPiecesOnlyWhenThereIsNothingElse_US_62() {
        Garment wornTee = worn(tee, TODAY.minusDays(1));

        Options scarce = Stylist.options(List.of(wornTee, jeans, sneakers), request(), Optional.empty(), TODAY, 0);
        assertThat(scarce.options()).hasSize(1);

        Garment polo = garment("Olive polo", ClothingCategory.TOP, ClothingColour.OLIVE, Warmth.LIGHT, CASUAL);
        Options rested = Stylist.options(List.of(wornTee, polo, jeans, sneakers), request(), Optional.empty(), TODAY, 0);
        assertThat(rested.options().get(0).look().pieces()).contains(polo);
    }

    @Test
    void namesWhatIsMissingAndWhatTheWeatherCallsFor_FR_WARD_07() {
        List<Garment> few = List.of(jeans);
        Options result = Stylist.options(few, request(), Optional.empty(), TODAY, 0);
        assertThat(result.missingCategories()).containsExactly(ClothingCategory.TOP, ClothingCategory.FOOTWEAR);

        List<WardrobeGaps.Gap> gaps = WardrobeGaps.find(List.of(tee, jeans, sneakers), request(),
                Optional.of(weather(TODAY, 8, 90)), List.of(), 1);
        assertThat(gaps).extracting(WardrobeGaps.Gap::title)
                .anyMatch(title -> title.contains("rain jacket")).anyMatch(title -> title.contains("warm coat"));
    }

    @Test
    void borrowsOnePieceFromARelatedOccasionToOfferMoreThanOneOutfit() {
        Garment partyTop = garment("Maroon silk top", ClothingCategory.TOP, ClothingColour.MAROON, Warmth.LIGHT,
                Occasion.PARTY);
        Garment partyJeans = garment("Black jeans", ClothingCategory.BOTTOM, ClothingColour.BLACK, Warmth.MEDIUM,
                Occasion.PARTY);
        Garment heels = garment("Black heels", ClothingCategory.FOOTWEAR, ClothingColour.BLACK, Warmth.LIGHT,
                Occasion.PARTY);
        Garment gymTop = garment("Grey gym top", ClothingCategory.TOP, ClothingColour.GREY, Warmth.LIGHT,
                Occasion.GYM);

        List<Option> options = Stylist.options(List.of(partyTop, partyJeans, heels, tee, jeans, gymTop),
                StyleRequest.forOccasion(Occasion.PARTY), Optional.empty(), TODAY, 0).options();

        assertThat(options).hasSize(3);
        assertThat(options.get(0).look().pieces()).containsExactlyInAnyOrder(partyTop, partyJeans, heels);
        assertThat(options.subList(1, 3)).allSatisfy(option -> {
            assertThat(option.look().cons()).anyMatch(con -> con.startsWith("Not your usual pick for this occasion: "));
            assertThat(option.look().pieces()).doesNotContain(gymTop);
        });
    }

    @Test
    void gradesOnlyTheOccasionAndTheWeather() {
        Optional<DayWeather> mild = Optional.of(weather(TODAY, 24, 0));
        Stylist.Look plain = Stylist.judge(List.of(tee, jeans, sneakers), request(), mild, TODAY);
        Stylist.Look busy = Stylist.judge(List.of(patterned(worn(tee, TODAY.minusDays(1))), patterned(jeans), sneakers),
                request(), mild, TODAY);

        assertThat(busy.score()).isEqualTo(plain.score());
        assertThat(busy.pros()).isEqualTo(plain.pros());
        assertThat(busy.cons()).isEqualTo(plain.cons());
        assertThat(plain.preference()).isGreaterThan(busy.preference());
        assertThat(plain.score()).isEqualTo(Math.round((40f * plain.aspects().get(Aspect.OCCASION)
                + 20f * plain.aspects().get(Aspect.WEATHER)) / 60));
    }

    @Test
    void shuffleGivesOtherOutfitsAndWrapsAround() {
        Options first = Stylist.options(wardrobe, request(), Optional.empty(), TODAY, 0);
        Options second = Stylist.options(wardrobe, request(), Optional.empty(), TODAY, 1);

        assertThat(second.options()).isNotEmpty();
        assertThat(second.options().get(0).look().ids()).isNotEqualTo(first.options().get(0).look().ids());
        assertThat(Stylist.options(wardrobe, request(), Optional.empty(), TODAY, 20).options()).isNotEmpty();
    }

    private static StyleRequest request() {
        return StyleRequest.forOccasion(CASUAL);
    }

    private static Stylist.Look best(List<Garment> wardrobe, StyleRequest request, int feelsLike, int rain) {
        return Stylist.options(wardrobe, request, Optional.of(weather(TODAY, feelsLike, rain)), TODAY, 0)
                .options().get(0).look();
    }
}
