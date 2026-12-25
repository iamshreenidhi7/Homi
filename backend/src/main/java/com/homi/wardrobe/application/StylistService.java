package com.homi.wardrobe.application;

import com.homi.common.error.ValidationException;
import com.homi.wardrobe.application.StylistViews.AspectView;
import com.homi.wardrobe.application.StylistViews.CityView;
import com.homi.wardrobe.application.StylistViews.ExtraView;
import com.homi.wardrobe.application.StylistViews.GapView;
import com.homi.wardrobe.application.StylistViews.OptionView;
import com.homi.wardrobe.application.StylistViews.OptionsView;
import com.homi.wardrobe.application.StylistViews.UnderstoodView;
import com.homi.wardrobe.application.StylistViews.WeatherView;
import com.homi.wardrobe.domain.ClothingColour;
import com.homi.wardrobe.domain.ClothingItem;
import com.homi.wardrobe.domain.DayWeather;
import com.homi.wardrobe.domain.Garment;
import com.homi.wardrobe.domain.Occasion;
import com.homi.wardrobe.domain.OutfitExtras;
import com.homi.wardrobe.domain.OutfitExtras.Extra;
import com.homi.wardrobe.domain.StylePriority;
import com.homi.wardrobe.domain.StyleRequest;
import com.homi.wardrobe.domain.StyleRequestParser;
import com.homi.wardrobe.domain.StyleRequestParser.Understood;
import com.homi.wardrobe.domain.Stylist;
import com.homi.wardrobe.domain.Stylist.Look;
import com.homi.wardrobe.domain.WardrobeGaps;
import com.homi.wardrobe.domain.WeatherCity;
import com.homi.wardrobe.persistence.ClothingItemRepository;
import com.homi.wardrobe.persistence.WeatherCityRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Outfit options for a request, a day and its weather (ADR 0032). Not transactional on purpose:
 * the weather is an external call (AGENTS.md §7.1). Nothing is stored until an outfit is worn or saved.
 */
@Service
public class StylistService {

    static final int MAX_DAYS_AHEAD = 14;

    private final ClothingItemRepository items;
    private final WeatherCityRepository cities;
    private final WeatherProvider weather;
    private final WardrobeMapper mapper;

    StylistService(ClothingItemRepository items, WeatherCityRepository cities, WeatherProvider weather,
                   WardrobeMapper mapper) {
        this.items = items;
        this.cities = cities;
        this.weather = weather;
        this.mapper = mapper;
    }

    /** Every field may be null: what the user picked wins over what their words say. */
    public record Wish(String text, Occasion occasion, LocalDate date, Set<StylePriority> priorities,
                       ClothingColour colour, int page) {
    }

    public OptionsView options(UUID householdId, UUID userId, Wish wish, LocalDate today) {
        Understood words = StyleRequestParser.parse(wish.text(), today);
        LocalDate date = Optional.ofNullable(wish.date()).or(words::date).orElse(today);
        if (date.isBefore(today) || date.isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            throw ValidationException.ofField("date", "OUT_OF_RANGE", "Pick a day in the next two weeks.");
        }
        Occasion occasion = Optional.ofNullable(wish.occasion()).or(words::occasion).orElse(usualOccasion(date));
        boolean guessed = wish.occasion() == null && words.occasion().isEmpty()
                && wish.text() != null && !wish.text().isBlank();
        Set<StylePriority> priorities = EnumSet.noneOf(StylePriority.class);
        priorities.addAll(words.priorities());
        priorities.addAll(wish.priorities() == null ? Set.of() : wish.priorities());
        StyleRequest request = new StyleRequest(occasion, priorities,
                Optional.ofNullable(wish.colour()).or(words::colour));

        List<ClothingItem> clothes = items.findByHouseholdIdAndUserId(householdId, userId);
        List<Garment> garments = clothes.stream().map(WardrobeMapper::garment).toList();
        Optional<WeatherCity> city = cities.findByUserIdAndHouseholdId(userId, householdId);
        Optional<DayWeather> day = city.map(value -> weather.daily(value.getPlace(), date, date).get(date));

        Stylist.Options result = Stylist.options(garments, request, day, date, wish.page());
        Map<UUID, ClothingItem> byId = byId(clothes);
        return new OptionsView(
                new UnderstoodView(occasion, guessed, date, priorities.stream().sorted().toList(),
                        request.colour().orElse(null)),
                city.map(value -> CityView.of(value.getName(), value.getPlace())).orElse(null),
                day.map(WeatherView::of).orElse(null),
                result.options().stream().map(option -> view(option.title(), option.look(), byId,
                        OutfitExtras.of(option.look().pieces(), garments, occasion, day))).toList(),
                result.missingCategories(),
                WardrobeGaps.find(garments, request, day, result.missingCategories(), result.options().size()).stream()
                        .map(GapView::of).toList());
    }

    OptionView view(String title, Look look, Map<UUID, ClothingItem> byId, List<Extra> extras) {
        return new OptionView(title,
                look.pieces().stream().map(garment -> mapper.view(byId.get(garment.piece().id()))).toList(),
                look.score(),
                look.aspects().entrySet().stream().sorted(Map.Entry.comparingByKey())
                        .map(entry -> new AspectView(entry.getKey(), entry.getValue())).toList(),
                look.pros(), look.cons(), extras.stream().map(extra -> new ExtraView(extra.category(),
                        extra.type().orElse(null), extra.fit(), extra.reason(),
                        extra.owned().stream().map(garment -> mapper.view(byId.get(garment.piece().id()))).toList(),
                        extra.idea().map(StringUtils::capitalize).orElse(null))).toList());
    }

    static Map<UUID, ClothingItem> byId(List<ClothingItem> clothes) {
        return clothes.stream().collect(Collectors.toMap(ClothingItem::getId, Function.identity()));
    }

    /** As in the Morning Briefing (FR-INT-04). */
    private static Occasion usualOccasion(LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY
                ? Occasion.CASUAL : Occasion.COLLEGE_OFFICE;
    }
}
