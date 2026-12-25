package com.homi.wardrobe.domain;

import static com.homi.wardrobe.domain.Clothes.TODAY;
import static com.homi.wardrobe.domain.Clothes.accessory;
import static com.homi.wardrobe.domain.Clothes.garment;
import static com.homi.wardrobe.domain.Clothes.weather;
import static org.assertj.core.api.Assertions.assertThat;

import com.homi.wardrobe.domain.OutfitExtras.Extra;
import com.homi.wardrobe.domain.OutfitExtras.Fit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** ADR 0032: the layers and accessories offered with an outfit. */
class OutfitExtrasTest {

    private static final Occasion FESTIVE = Occasion.ETHNIC_FESTIVE;

    private final Garment set = garment("Maroon kurta set", ClothingCategory.KURTA_SET, ClothingColour.MAROON,
            Warmth.MEDIUM, FESTIVE);
    private final Garment juttis = garment("Beige juttis", ClothingCategory.FOOTWEAR, ClothingColour.BEIGE,
            Warmth.MEDIUM, FESTIVE);
    private final Garment jhumkas = accessory("Gold jhumkas", ClothingType.EARRINGS, ClothingColour.YELLOW, FESTIVE);
    private final Garment gymBag = accessory("Gym bag", ClothingType.BAG, ClothingColour.BLACK, Occasion.GYM);

    @Test
    void offersWhatIsOwnedAndIdeasForTheRest() {
        List<Extra> extras = extras(FESTIVE, Optional.empty());

        Extra earrings = kind(extras, ClothingType.EARRINGS).orElseThrow();
        assertThat(earrings.owned()).containsExactly(jhumkas);
        assertThat(earrings.idea()).isEmpty();
        assertThat(earrings.fit()).isEqualTo(Fit.RECOMMENDED);
        Extra bag = kind(extras, ClothingType.BAG).orElseThrow();
        assertThat(bag.owned()).as("the gym bag does not suit a festival").isEmpty();
        assertThat(bag.idea()).contains("a potli or an embroidered clutch");
        assertThat(extras.get(0).category()).isEqualTo(ClothingCategory.OUTERWEAR);
        for (ClothingType type : ClothingType.values()) {
            if (type.isJewellery()) {
                assertThat(kind(extras, type)).isPresent();
            }
        }
    }

    @Test
    void followsTheWeather() {
        assertThat(kind(extras(FESTIVE, Optional.of(weather(TODAY, 34, 0))), ClothingType.COAT)).isEmpty();
        assertThat(kind(extras(FESTIVE, Optional.of(weather(TODAY, 8, 0))), ClothingType.COAT).orElseThrow().fit())
                .isEqualTo(Fit.RECOMMENDED);
        assertThat(kind(extras(FESTIVE, Optional.of(weather(TODAY, 25, 90))), ClothingType.OTHER_ACCESSORY)
                .orElseThrow().idea()).contains("an umbrella");
    }

    @Test
    void showsOwnedPiecesEvenWhenTheDayIsWrongForThemAndSaysSo() {
        Garment coat = garment("Black coat", ClothingCategory.OUTERWEAR, ClothingColour.BLACK, Warmth.WARM, FESTIVE);
        Garment gloves = accessory("Black gloves", ClothingType.GLOVES, ClothingColour.BLACK, FESTIVE);

        List<Extra> extras = OutfitExtras.of(List.of(set, juttis), List.of(set, juttis, coat, gloves), FESTIVE,
                Optional.of(weather(TODAY, 34, 0)));

        assertThat(extras).filteredOn(extra -> extra.owned().contains(coat) || extra.owned().contains(gloves))
                .hasSize(2).allSatisfy(extra -> {
                    assertThat(extra.fit()).isEqualTo(Fit.NOT_TODAY);
                    assertThat(extra.reason()).isEqualTo("Better for a colder day");
                });
    }

    @Test
    void suggestsNoJewelleryForTheGym() {
        assertThat(extras(Occasion.GYM, Optional.empty())).noneMatch(extra ->
                extra.type().filter(ClothingType::isJewellery).isPresent());
    }

    private List<Extra> extras(Occasion occasion, Optional<DayWeather> weather) {
        return OutfitExtras.of(List.of(set, juttis), List.of(set, juttis, jhumkas, gymBag), occasion, weather);
    }

    private static Optional<Extra> kind(List<Extra> extras, ClothingType type) {
        return extras.stream().filter(extra -> extra.type().filter(value -> value == type).isPresent()).findFirst();
    }
}
