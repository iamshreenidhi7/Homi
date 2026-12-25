package com.homi.wardrobe.application;

import com.homi.wardrobe.application.WardrobeViews.ClothingItemView;
import com.homi.wardrobe.domain.BagSize;
import com.homi.wardrobe.domain.ClothingCategory;
import com.homi.wardrobe.domain.ClothingColour;
import com.homi.wardrobe.domain.ClothingType;
import com.homi.wardrobe.domain.DayWeather;
import com.homi.wardrobe.domain.DayWeather.Condition;
import com.homi.wardrobe.domain.DayWeather.Source;
import com.homi.wardrobe.domain.Occasion;
import com.homi.wardrobe.domain.OutfitExtras.Fit;
import com.homi.wardrobe.domain.Place;
import com.homi.wardrobe.domain.Stylist.Aspect;
import com.homi.wardrobe.domain.StylePriority;
import com.homi.wardrobe.domain.WardrobeGaps.Gap;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.util.StringUtils;

/** Read models of the stylist and trips (API.md §7.7, ADR 0032). */
public final class StylistViews {

    private StylistViews() {
    }

    @Schema(name = "City")
    public record CityView(String name, @Nullable String region, double latitude, double longitude) {

        static CityView of(String name, Place place) {
            return new CityView(name, place.region().orElse(null), place.latitude(), place.longitude());
        }
    }

    /** @param city null until the user picks one */
    @Schema(name = "WeatherCity")
    public record WeatherCityView(@Nullable CityView city) {
    }

    @Schema(name = "DayWeather")
    public record WeatherView(LocalDate date, Condition condition, int minC, int maxC, int feelsLikeC,
                              @Nullable Integer rainChance, int windKph, Source source) {

        static WeatherView of(DayWeather weather) {
            return new WeatherView(weather.date(), weather.condition(), weather.minC(), weather.maxC(),
                    weather.feelsLikeC(), weather.rainChance().orElse(null), weather.windKph(), weather.source());
        }
    }

    @Schema(name = "OutfitAspect")
    public record AspectView(Aspect aspect, int score) {
    }

    @Schema(name = "OutfitOption")
    public record OptionView(String title, List<ClothingItemView> items, int score, List<AspectView> aspects,
                             List<String> pros, List<String> cons, List<ExtraView> extras) {
    }

    /**
     * A layer or accessory that can be added to the outfit.
     *
     * @param items what the user owns, best first; empty when {@code idea} says what to look for
     */
    @Schema(name = "OutfitExtra")
    public record ExtraView(ClothingCategory category, @Nullable ClothingType clothingType, Fit fit, String reason,
                            List<ClothingItemView> items, @Nullable String idea) {
    }

    @Schema(name = "WardrobeGap")
    public record GapView(ClothingCategory category, String title, String reason) {

        static GapView of(Gap gap) {
            return new GapView(gap.category(), StringUtils.capitalize(gap.title()), gap.reason());
        }
    }

    /**
     * What the request was understood as, so the user can correct it.
     *
     * @param occasionGuessed the user's words named no occasion HOMI knows, so the day's usual one was used
     */
    @Schema(name = "UnderstoodRequest")
    public record UnderstoodView(Occasion occasion, boolean occasionGuessed, LocalDate date,
                                 List<StylePriority> priorities,
                                 @Nullable ClothingColour colour) {
    }

    /** @param weather null without a city, with weather off, or when the service failed */
    public record OptionsView(UnderstoodView understood, @Nullable CityView city, @Nullable WeatherView weather,
                              List<OptionView> options, List<ClothingCategory> missingCategories,
                              List<GapView> gaps) {
    }

    @Schema(name = "TripSummary")
    public record TripSummaryView(UUID id, CityView city, LocalDate startsOn, LocalDate endsOn, BagSize bag,
                                  boolean packed) {
    }

    /** @param chosen the user picked the outfit's pieces; otherwise it is HOMI's suggestion */
    @Schema(name = "TripDay")
    public record TripDayView(LocalDate date, Occasion occasion, @Nullable WeatherView weather,
                              @Nullable OptionView outfit, boolean chosen) {
    }

    /** @param key what {@code packedKeys} holds once it is ticked off: the clothing item's ID */
    @Schema(name = "PackedClothing")
    public record PackedClothingView(String key, ClothingItemView item, List<LocalDate> wornDates,
                                     boolean wornInTransit) {
    }

    @Schema(name = "PackingEssential")
    public record EssentialView(String key, String label, int quantity, String reason) {
    }

    /**
     * @param packed  the suitcase is packed, so the outfits stay as they are
     * @param leftOut clothes the user won't take
     */
    @Schema(name = "Trip")
    public record TripView(UUID id, CityView city, LocalDate startsOn, LocalDate endsOn, BagSize bag, boolean packed,
                           List<TripDayView> days, List<PackedClothingView> clothes, List<EssentialView> essentials,
                           List<String> packedKeys, List<ClothingItemView> leftOut, int spaceUsed, int capacity, List<String> tips,
                           List<GapView> gaps) {
    }
}
