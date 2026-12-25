package com.homi.wardrobe.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.homi.wardrobe.domain.OutfitEngine.Combination;
import com.homi.wardrobe.domain.OutfitEngine.Piece;
import com.homi.wardrobe.domain.OutfitEngine.Suggestions;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** FR-WARD-04/05/07, US-62: the outfit engine. */
class OutfitEngineTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);
    private static final Occasion OFFICE = Occasion.COLLEGE_OFFICE;

    @Test
    void buildsTopBottomFootwearAndDressFootwear() {
        Piece top = piece(ClothingCategory.TOP, ClothingColour.WHITE);
        Piece bottom = piece(ClothingCategory.BOTTOM, ClothingColour.NAVY);
        Piece shoes = piece(ClothingCategory.FOOTWEAR, ClothingColour.BLACK);
        Piece dress = piece(ClothingCategory.DRESS, ClothingColour.BLUE);

        Suggestions result = OutfitEngine.suggest(List.of(top, bottom, shoes, dress), OFFICE, null, TODAY, 0);

        assertThat(result.missingCategories()).isEmpty();
        assertThat(result.combinations()).extracting(combination -> ids(combination))
                .containsExactlyInAnyOrder(Set.of(top.id(), bottom.id(), shoes.id()), Set.of(dress.id(), shoes.id()));
    }

    @Test
    void neverCombinesClashingColours() {
        Piece red = piece(ClothingCategory.TOP, ClothingColour.RED);
        Piece pink = piece(ClothingCategory.BOTTOM, ClothingColour.PINK);
        Piece shoes = piece(ClothingCategory.FOOTWEAR, ClothingColour.BLACK);

        assertThat(OutfitEngine.suggest(List.of(red, pink, shoes), OFFICE, null, TODAY, 0).combinations()).isEmpty();
    }

    @Test
    void leavesOutItemsWornInTheLastThreeDays_US_62() {
        Piece wornYesterday = piece(ClothingCategory.TOP, ClothingColour.WHITE, TODAY.minusDays(1));
        Piece wornThreeDaysAgo = piece(ClothingCategory.TOP, ClothingColour.GREY, TODAY.minusDays(3));
        Piece bottom = piece(ClothingCategory.BOTTOM, ClothingColour.NAVY);
        Piece shoes = piece(ClothingCategory.FOOTWEAR, ClothingColour.BLACK);

        List<Combination> combinations = OutfitEngine.suggest(List.of(wornYesterday, wornThreeDaysAgo, bottom, shoes),
                OFFICE, null, TODAY, 0).combinations();

        assertThat(combinations).hasSize(1);
        assertThat(ids(combinations.get(0))).contains(wornThreeDaysAgo.id()).doesNotContain(wornYesterday.id());
    }

    @Test
    void reportsMissingCategories_FR_WARD_07() {
        Piece top = piece(ClothingCategory.TOP, ClothingColour.WHITE);

        Suggestions result = OutfitEngine.suggest(List.of(top), OFFICE, null, TODAY, 0);

        assertThat(result.combinations()).isEmpty();
        assertThat(result.missingCategories()).containsExactly(ClothingCategory.BOTTOM, ClothingCategory.FOOTWEAR);
    }

    @Test
    void filtersByOccasionAndSeason() {
        Piece gymTop = new Piece(UUID.randomUUID(), ClothingCategory.TOP, Optional.empty(), ClothingColour.WHITE, Set.of(Occasion.GYM),
                Set.of(Season.ALL), Optional.empty());
        Piece winterBottom = new Piece(UUID.randomUUID(), ClothingCategory.BOTTOM, Optional.empty(), ClothingColour.NAVY, Set.of(OFFICE),
                Set.of(Season.WINTER), Optional.empty());
        Piece top = piece(ClothingCategory.TOP, ClothingColour.WHITE);
        Piece shoes = piece(ClothingCategory.FOOTWEAR, ClothingColour.BLACK);
        List<Piece> wardrobe = List.of(gymTop, winterBottom, top, shoes);

        assertThat(OutfitEngine.suggest(wardrobe, OFFICE, Season.WINTER, TODAY, 0).combinations()).hasSize(1);
        assertThat(OutfitEngine.suggest(wardrobe, OFFICE, Season.SUMMER, TODAY, 0).missingCategories())
                .containsExactly(ClothingCategory.BOTTOM);
    }

    @Test
    void ranksByColourThenLeastRecentlyWornAndPagesWithShuffle() {
        List<Piece> wardrobe = new ArrayList<>();
        Piece shoes = piece(ClothingCategory.FOOTWEAR, ClothingColour.BLACK);
        wardrobe.add(shoes);
        Piece bottom = piece(ClothingCategory.BOTTOM, ClothingColour.BEIGE);
        wardrobe.add(bottom);
        for (int i = 0; i < 4; i++) {
            wardrobe.add(piece(ClothingCategory.TOP, ClothingColour.WHITE, TODAY.minusDays(10 + i)));
        }
        Piece greenTop = piece(ClothingCategory.TOP, ClothingColour.GREEN);
        wardrobe.add(greenTop);

        List<Combination> first = OutfitEngine.suggest(wardrobe, OFFICE, null, TODAY, 0).combinations();
        List<Combination> second = OutfitEngine.suggest(wardrobe, OFFICE, null, TODAY, 1).combinations();
        List<Combination> wrapped = OutfitEngine.suggest(wardrobe, OFFICE, null, TODAY, 2).combinations();

        // All score 100 on colour; the never-worn green top wins the tie, then the longest-unworn white tops.
        assertThat(first).hasSize(3).allMatch(combination -> combination.score() == ColourCompatibility.NEUTRAL);
        assertThat(first.get(0).pieces()).contains(greenTop);
        assertThat(first.get(0).reason()).isEqualTo("Colours that go well together, not worn yet");
        assertThat(first.get(1).reason()).isEqualTo("Neutral colours, not worn this week");
        assertThat(second).hasSize(2);
        assertThat(wrapped).isEqualTo(first);
    }

    @Test
    void addsMatchingOuterwearAndAccessory() {
        Piece top = piece(ClothingCategory.TOP, ClothingColour.GREEN);
        Piece bottom = piece(ClothingCategory.BOTTOM, ClothingColour.NAVY);
        Piece shoes = piece(ClothingCategory.FOOTWEAR, ClothingColour.BLACK);
        Piece clashingJacket = piece(ClothingCategory.OUTERWEAR, ClothingColour.RED);
        Piece belt = piece(ClothingCategory.ACCESSORY, ClothingColour.BROWN);

        Combination combination = OutfitEngine.suggest(List.of(top, bottom, shoes, clashingJacket, belt), OFFICE, null,
                TODAY, 0).combinations().get(0);

        assertThat(combination.pieces()).containsExactly(top, bottom, shoes, belt);
        assertThat(combination.score()).isEqualTo(ColourCompatibility.NEUTRAL);
    }

    @Test
    void validOutfitsFollowTheStructureAndOccasion() {
        Piece top = piece(ClothingCategory.TOP, ClothingColour.WHITE);
        Piece bottom = piece(ClothingCategory.BOTTOM, ClothingColour.NAVY);
        Piece shoes = piece(ClothingCategory.FOOTWEAR, ClothingColour.BLACK);
        Piece dress = piece(ClothingCategory.DRESS, ClothingColour.BLUE);
        Piece secondTop = piece(ClothingCategory.TOP, ClothingColour.GREY);

        assertThat(OutfitEngine.isValidOutfit(List.of(top, bottom, shoes), OFFICE)).isTrue();
        assertThat(OutfitEngine.isValidOutfit(List.of(dress, shoes), OFFICE)).isTrue();
        assertThat(OutfitEngine.isValidOutfit(List.of(top, bottom), OFFICE)).isFalse();
        assertThat(OutfitEngine.isValidOutfit(List.of(dress, top, shoes), OFFICE)).isFalse();
        assertThat(OutfitEngine.isValidOutfit(List.of(top, secondTop, bottom, shoes), OFFICE)).isFalse();
        assertThat(OutfitEngine.isValidOutfit(List.of(top, bottom, shoes), Occasion.PARTY)).isFalse();
    }

    @Test
    void oneMainPieceMayComeFromARelatedOccasion() {
        Piece top = piece(ClothingCategory.TOP, ClothingColour.WHITE);
        Piece bottom = piece(ClothingCategory.BOTTOM, ClothingColour.NAVY);
        Piece shoes = piece(ClothingCategory.FOOTWEAR, ClothingColour.BLACK);

        assertThat(OutfitEngine.isValidOutfit(List.of(top, bottom, tagged(shoes, Occasion.CASUAL)), OFFICE)).isTrue();
        assertThat(OutfitEngine.isValidOutfit(List.of(top, bottom, tagged(shoes, Occasion.GYM)), OFFICE)).isFalse();
        assertThat(OutfitEngine.isValidOutfit(List.of(top, tagged(bottom, Occasion.CASUAL),
                tagged(shoes, Occasion.CASUAL)), OFFICE)).isFalse();
        assertThat(OutfitEngine.isValidOutfit(List.of(top, bottom, shoes,
                tagged(piece(ClothingCategory.ACCESSORY, ClothingColour.BLACK), Occasion.CASUAL)), OFFICE)).isFalse();
    }

    private static Piece tagged(Piece piece, Occasion occasion) {
        return new Piece(piece.id(), piece.category(), piece.type(), piece.colour(), Set.of(occasion),
                piece.seasons(), piece.lastWornOn());
    }

    @Test
    void aKurtaSetIsWornLikeADress() {
        Piece set = piece(ClothingCategory.KURTA_SET, ClothingColour.MAROON);
        Piece shoes = piece(ClothingCategory.FOOTWEAR, ClothingColour.BROWN);
        Piece dress = piece(ClothingCategory.DRESS, ClothingColour.BLUE);

        assertThat(OutfitEngine.isValidOutfit(List.of(set, shoes), OFFICE)).isTrue();
        assertThat(OutfitEngine.isValidOutfit(List.of(set, dress, shoes), OFFICE)).isFalse();
        assertThat(OutfitEngine.suggest(List.of(set, shoes), OFFICE, null, TODAY, 0).combinations()).hasSize(1);
        assertThat(OutfitEngine.suggest(List.of(set), OFFICE, null, TODAY, 0).missingCategories())
                .containsExactly(ClothingCategory.FOOTWEAR);
    }

    @Test
    void upToThreeDifferentKindsOfAccessoryGoTogether() {
        List<Piece> base = List.of(piece(ClothingCategory.DRESS, ClothingColour.BLUE),
                piece(ClothingCategory.FOOTWEAR, ClothingColour.BLACK));

        assertThat(isValidWith(base, ClothingType.EARRINGS, ClothingType.NECKLACE, ClothingType.BAG)).isTrue();
        assertThat(isValidWith(base, ClothingType.BAG, ClothingType.BAG)).isFalse();
        assertThat(isValidWith(base, ClothingType.EARRINGS, ClothingType.NECKLACE, ClothingType.BAG,
                ClothingType.SCARF)).isFalse();
    }

    private static boolean isValidWith(List<Piece> base, ClothingType... accessories) {
        List<Piece> pieces = new java.util.ArrayList<>(base);
        for (ClothingType type : accessories) {
            pieces.add(new Piece(UUID.randomUUID(), type.category(), Optional.of(type), ClothingColour.BLACK,
                    Set.of(OFFICE), Set.of(Season.ALL), Optional.empty()));
        }
        return OutfitEngine.isValidOutfit(pieces, OFFICE);
    }

    private static Set<UUID> ids(Combination combination) {
        return Set.copyOf(combination.pieces().stream().map(Piece::id).toList());
    }

    private static Piece piece(ClothingCategory category, ClothingColour colour) {
        return new Piece(UUID.randomUUID(), category, Optional.empty(), colour, Set.of(OFFICE), Set.of(Season.ALL), Optional.empty());
    }

    private static Piece piece(ClothingCategory category, ClothingColour colour, LocalDate lastWornOn) {
        return new Piece(UUID.randomUUID(), category, Optional.empty(), colour, Set.of(OFFICE), Set.of(Season.ALL),
                Optional.of(lastWornOn));
    }
}
