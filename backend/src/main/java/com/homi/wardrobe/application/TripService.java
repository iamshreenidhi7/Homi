package com.homi.wardrobe.application;

import com.homi.common.error.ConflictException;
import com.homi.common.error.ErrorCode;
import com.homi.common.error.NotFoundException;
import com.homi.common.error.ValidationException;
import com.homi.wardrobe.application.StylistViews.CityView;
import com.homi.wardrobe.application.StylistViews.EssentialView;
import com.homi.wardrobe.application.StylistViews.GapView;
import com.homi.wardrobe.application.StylistViews.PackedClothingView;
import com.homi.wardrobe.application.StylistViews.TripDayView;
import com.homi.wardrobe.application.StylistViews.TripSummaryView;
import com.homi.wardrobe.application.StylistViews.TripView;
import com.homi.wardrobe.application.StylistViews.WeatherView;
import com.homi.wardrobe.domain.BagSize;
import com.homi.wardrobe.domain.ClothingItem;
import com.homi.wardrobe.domain.DayWeather;
import com.homi.wardrobe.domain.Occasion;
import com.homi.wardrobe.domain.Place;
import com.homi.wardrobe.domain.Trip;
import com.homi.wardrobe.domain.TripPlanner;
import com.homi.wardrobe.domain.TripPlanner.Day;
import com.homi.wardrobe.domain.TripPlanner.Plan;
import com.homi.wardrobe.persistence.ClothingItemRepository;
import com.homi.wardrobe.persistence.TripRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The travel backpack (ADR 0032): a trip's choices are stored, and its itinerary and packing list
 * are planned on every read, so they follow the forecast and the wardrobe. {@link #plan} is not
 * transactional because the weather is an external call.
 */
@Service
public class TripService {

    static final int MAX_TRIPS = 50;
    static final int MAX_DAYS_AHEAD = 365;

    private final TripRepository trips;
    private final ClothingItemRepository items;
    private final WeatherProvider weather;
    private final StylistService stylist;
    private final WardrobeMapper mapper;

    TripService(TripRepository trips, ClothingItemRepository items, WeatherProvider weather, StylistService stylist,
                WardrobeMapper mapper) {
        this.trips = trips;
        this.items = items;
        this.weather = weather;
        this.stylist = stylist;
        this.mapper = mapper;
    }

    public record NewTrip(String cityName, Place place, LocalDate startsOn, LocalDate endsOn, BagSize bag,
                          List<Occasion> purposes) {
    }

    /** Null fields are left unchanged. */
    public record TripChanges(BagSize bag, List<Occasion> dayOccasions, Collection<String> packedKeys) {
    }

    @Transactional(readOnly = true)
    public List<TripSummaryView> list(UUID householdId, UUID userId) {
        return trips.findByHouseholdIdAndUserIdOrderByStartsOnDescIdAsc(householdId, userId).stream()
                .map(trip -> new TripSummaryView(trip.getId(), CityView.of(trip.getCityName(), trip.getPlace()),
                        trip.getStartsOn(), trip.getEndsOn(), trip.getBag()))
                .toList();
    }

    @Transactional
    public UUID create(UUID householdId, UUID userId, NewTrip request, LocalDate today) {
        long days = request.endsOn().toEpochDay() - request.startsOn().toEpochDay() + 1;
        if (request.startsOn().isBefore(today) || request.startsOn().isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            throw ValidationException.ofField("startsOn", "OUT_OF_RANGE", "Pick a day from today to a year ahead.");
        }
        if (days < 1 || days > TripPlanner.MAX_DAYS) {
            throw ValidationException.ofField("endsOn", "OUT_OF_RANGE", "A trip can be 1 to 21 days long.");
        }
        if (trips.countByHouseholdIdAndUserId(householdId, userId) >= MAX_TRIPS) {
            throw new ConflictException(ErrorCode.INVALID_STATE, "Delete an old trip before you add another.");
        }
        List<Occasion> purposes = request.purposes().stream().distinct().toList();
        return trips.save(new Trip(householdId, userId, request.cityName().strip(), request.place(),
                request.startsOn(), request.endsOn(), request.bag(),
                TripPlanner.spreadOccasions((int) days, purposes))).getId();
    }

    @Transactional
    public void update(UUID householdId, UUID userId, UUID tripId, TripChanges changes) {
        Trip trip = find(householdId, userId, tripId);
        if (changes.bag() != null) {
            trip.changeBag(changes.bag());
        }
        if (changes.dayOccasions() != null) {
            if (changes.dayOccasions().size() != trip.dayCount()) {
                throw ValidationException.ofField("dayOccasions", "INVALID_VALUE", "Pick one occasion for each day.");
            }
            trip.changeDayOccasions(changes.dayOccasions());
        }
        if (changes.packedKeys() != null) {
            trip.changePackedKeys(changes.packedKeys());
        }
    }

    @Transactional
    public void delete(UUID householdId, UUID userId, UUID tripId) {
        trips.delete(find(householdId, userId, tripId));
    }

    public TripView plan(UUID householdId, UUID userId, UUID tripId) {
        Trip trip = find(householdId, userId, tripId);
        List<ClothingItem> clothes = items.findByHouseholdIdAndUserId(householdId, userId);
        Map<LocalDate, DayWeather> forecast = weather.daily(trip.getPlace(), trip.getStartsOn(), trip.getEndsOn());
        List<Day> days = new ArrayList<>();
        for (int i = 0; i < trip.dayCount(); i++) {
            LocalDate date = trip.getStartsOn().plusDays(i);
            days.add(new Day(date, trip.getDayOccasions().get(i), Optional.ofNullable(forecast.get(date))));
        }
        Plan plan = TripPlanner.plan(clothes.stream().map(WardrobeMapper::garment).toList(), days, trip.getBag());
        Map<UUID, ClothingItem> byId = StylistService.byId(clothes);
        return new TripView(trip.getId(), CityView.of(trip.getCityName(), trip.getPlace()), trip.getStartsOn(),
                trip.getEndsOn(), trip.getBag(),
                plan.days().stream().map(day -> new TripDayView(day.day().date(), day.day().occasion(),
                        day.day().weather().map(WeatherView::of).orElse(null),
                        day.look().map(look -> stylist.view("Day outfit", look, byId, List.of()))
                                .orElse(null))).toList(),
                plan.clothes().stream().map(item -> new PackedClothingView(item.garment().piece().id().toString(),
                        mapper.view(byId.get(item.garment().piece().id())), item.wornDates(), item.wornInTransit()))
                        .toList(),
                plan.essentials().stream().map(item -> new EssentialView(item.code(), item.label(), item.quantity(),
                        item.reason())).toList(),
                trip.getPackedKeys(), plan.spaceUsed(), plan.capacity(), plan.tips(),
                plan.gaps().stream().map(GapView::of).toList());
    }

    private Trip find(UUID householdId, UUID userId, UUID tripId) {
        return trips.findByIdAndHouseholdIdAndUserId(tripId, householdId, userId).orElseThrow(NotFoundException::new);
    }
}
