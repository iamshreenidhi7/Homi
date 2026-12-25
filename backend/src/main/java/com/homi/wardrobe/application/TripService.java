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
import com.homi.wardrobe.domain.OutfitEngine;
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
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The travel backpack (ADR 0032): a trip's choices are stored, and its itinerary and packing list
 * are planned on every read, so they follow the forecast and the wardrobe until the suitcase is packed. {@link #plan} is not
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
    private final TransactionTemplate transaction;

    TripService(TripRepository trips, ClothingItemRepository items, WeatherProvider weather, StylistService stylist,
                WardrobeMapper mapper, PlatformTransactionManager transactionManager) {
        this.trips = trips;
        this.items = items;
        this.weather = weather;
        this.stylist = stylist;
        this.mapper = mapper;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public record NewTrip(String cityName, Place place, LocalDate startsOn, LocalDate endsOn, BagSize bag,
                          List<Occasion> purposes) {
    }

    /** @param clothingItemIds empty goes back to HOMI's suggestion */
    public record DayOutfit(LocalDate date, List<UUID> clothingItemIds) {
    }

    /** Null fields are left unchanged. */
    public record TripChanges(BagSize bag, List<Occasion> dayOccasions, Collection<String> packedKeys,
                              DayOutfit dayOutfit, Collection<UUID> leftOutIds, Boolean packed) {

        boolean changesPlan() {
            return bag != null || dayOccasions != null || dayOutfit != null || leftOutIds != null;
        }
    }

    @Transactional(readOnly = true)
    public List<TripSummaryView> list(UUID householdId, UUID userId) {
        return trips.findByHouseholdIdAndUserIdOrderByStartsOnDescIdAsc(householdId, userId).stream()
                .map(trip -> new TripSummaryView(trip.getId(), CityView.of(trip.getCityName(), trip.getPlace()),
                        trip.getStartsOn(), trip.getEndsOn(), trip.getBag(), trip.isPacked()))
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

    /** Not transactional as a whole: packing needs the plan, and so the weather. */
    public void update(UUID householdId, UUID userId, UUID tripId, TripChanges changes) {
        transaction.executeWithoutResult(status -> apply(householdId, userId, find(householdId, userId, tripId), changes));
        if (Boolean.TRUE.equals(changes.packed())) {
            pack(householdId, userId, tripId);
        }
    }

    private void pack(UUID householdId, UUID userId, UUID tripId) {
        Trip planned = find(householdId, userId, tripId);
        if (planned.isPacked()) {
            return;
        }
        Map<LocalDate, List<UUID>> outfits = planOf(planned, items.findByHouseholdIdAndUserId(householdId, userId))
                .days().stream().collect(Collectors.toMap(day -> day.day().date(), day -> day.look()
                        .map(look -> look.pieces().stream().map(garment -> garment.piece().id()).toList())
                        .orElse(List.of())));
        transaction.executeWithoutResult(status -> find(householdId, userId, tripId).pack(outfits));
    }

    private void apply(UUID householdId, UUID userId, Trip trip, TripChanges changes) {
        if (Boolean.FALSE.equals(changes.packed())) {
            trip.unpack();
        }
        if (trip.isPacked() && changes.changesPlan()) {
            throw new ConflictException(ErrorCode.INVALID_STATE, "Unpack the suitcase before you change the trip.");
        }
        if (changes.bag() != null) {
            trip.changeBag(changes.bag());
        }
        if (changes.dayOccasions() != null) {
            if (changes.dayOccasions().size() != trip.dayCount()) {
                throw ValidationException.ofField("dayOccasions", "INVALID_VALUE", "Pick one occasion for each day.");
            }
            trip.changeDayOccasions(changes.dayOccasions());
        }
        if (changes.leftOutIds() != null) {
            owned(householdId, userId, changes.leftOutIds(), "leftOutIds");
            trip.leaveOut(changes.leftOutIds());
        }
        if (changes.dayOutfit() != null) {
            chooseOutfit(householdId, userId, trip, changes.dayOutfit());
        }
        if (changes.packedKeys() != null) {
            trip.changePackedKeys(changes.packedKeys());
        }
    }

    private void chooseOutfit(UUID householdId, UUID userId, Trip trip, DayOutfit outfit) {
        if (outfit.date().isBefore(trip.getStartsOn()) || outfit.date().isAfter(trip.getEndsOn())) {
            throw ValidationException.ofField("dayOutfit.date", "OUT_OF_RANGE", "Pick a day of the trip.");
        }
        List<ClothingItem> pieces = owned(householdId, userId, outfit.clothingItemIds(), "dayOutfit.clothingItemIds");
        if (!pieces.isEmpty()
                && !OutfitEngine.goTogether(pieces.stream().map(item -> WardrobeMapper.garment(item).piece()).toList())) {
            throw ValidationException.ofField("dayOutfit.clothingItemIds", "INVALID_VALUE",
                    "Pick at most one piece of each kind.");
        }
        trip.chooseOutfit(outfit.date(), pieces.stream().map(ClothingItem::getId).toList());
    }

    /** The user's clothes with these IDs. An ID that isn't theirs is refused like one that doesn't exist. */
    private List<ClothingItem> owned(UUID householdId, UUID userId, Collection<UUID> ids, String field) {
        List<ClothingItem> found = items.findByHouseholdIdAndUserId(householdId, userId).stream()
                .filter(item -> ids.contains(item.getId())).toList();
        if (found.size() != Set.copyOf(ids).size()) {
            throw ValidationException.ofField(field, "INVALID_VALUE", "Pick clothes from your wardrobe.");
        }
        return found;
    }

    @Transactional
    public void delete(UUID householdId, UUID userId, UUID tripId) {
        trips.delete(find(householdId, userId, tripId));
    }

    public TripView plan(UUID householdId, UUID userId, UUID tripId) {
        Trip trip = find(householdId, userId, tripId);
        List<ClothingItem> clothes = items.findByHouseholdIdAndUserId(householdId, userId);
        Plan plan = planOf(trip, clothes);
        Map<UUID, ClothingItem> byId = StylistService.byId(clothes);
        return new TripView(trip.getId(), CityView.of(trip.getCityName(), trip.getPlace()), trip.getStartsOn(),
                trip.getEndsOn(), trip.getBag(), trip.isPacked(),
                plan.days().stream().map(day -> new TripDayView(day.day().date(), day.day().occasion(),
                        day.day().weather().map(WeatherView::of).orElse(null),
                        day.look().map(look -> stylist.view("Day outfit", look, byId, List.of()))
                                .orElse(null),
                        !chosen(trip, day.day().date(), byId.keySet()).isEmpty())).toList(),
                plan.clothes().stream().map(item -> new PackedClothingView(item.garment().piece().id().toString(),
                        mapper.view(byId.get(item.garment().piece().id())), item.wornDates(), item.wornInTransit()))
                        .toList(),
                plan.essentials().stream().map(item -> new EssentialView(item.code(), item.label(), item.quantity(),
                        item.reason())).toList(),
                trip.getPackedKeys(),
                trip.getLeftOutIds().stream().filter(byId::containsKey).map(id -> mapper.view(byId.get(id))).toList(),
                plan.spaceUsed(), plan.capacity(), plan.tips(),
                plan.gaps().stream().map(GapView::of).toList());
    }

    private Plan planOf(Trip trip, List<ClothingItem> clothes) {
        Map<LocalDate, DayWeather> forecast = weather.daily(trip.getPlace(), trip.getStartsOn(), trip.getEndsOn());
        Set<UUID> owned = StylistService.byId(clothes).keySet();
        List<Day> days = new ArrayList<>();
        for (int i = 0; i < trip.dayCount(); i++) {
            LocalDate date = trip.getStartsOn().plusDays(i);
            Optional<List<UUID>> fixed = trip.packedOutfit(date)
                    .or(() -> Optional.of(chosen(trip, date, owned)).filter(ids -> !ids.isEmpty()));
            days.add(new Day(date, trip.getDayOccasions().get(i), Optional.ofNullable(forecast.get(date)), fixed));
        }
        return TripPlanner.plan(clothes.stream().map(WardrobeMapper::garment).toList(), days, trip.getBag(),
                Set.copyOf(trip.getLeftOutIds()));
    }

    /** What the user picked for the day, without clothes deleted since. */
    private static List<UUID> chosen(Trip trip, LocalDate date, Set<UUID> owned) {
        return trip.chosenOutfit(date).stream().filter(owned::contains).toList();
    }

    private Trip find(UUID householdId, UUID userId, UUID tripId) {
        return trips.findByIdAndHouseholdIdAndUserId(tripId, householdId, userId).orElseThrow(NotFoundException::new);
    }
}
