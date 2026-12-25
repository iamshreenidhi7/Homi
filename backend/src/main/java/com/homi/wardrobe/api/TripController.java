package com.homi.wardrobe.api;

import com.homi.common.security.HouseholdContext;
import com.homi.household.application.HouseholdTime;
import com.homi.wardrobe.api.StylistController.CityRequest;
import com.homi.wardrobe.application.StylistViews.TripSummaryView;
import com.homi.wardrobe.application.StylistViews.TripView;
import com.homi.wardrobe.application.TripService;
import com.homi.wardrobe.application.TripService.DayOutfit;
import com.homi.wardrobe.application.TripService.NewTrip;
import com.homi.wardrobe.application.TripService.TripChanges;
import com.homi.wardrobe.domain.BagSize;
import com.homi.wardrobe.domain.Occasion;
import jakarta.annotation.Nullable;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** API.md §8.9: the travel backpack, a trip's outfit itinerary and packing list (ADR 0032). SELF. */
@RestController
@RequestMapping("/api/v1/wardrobe/trips")
class TripController {

    private final TripService trips;
    private final HouseholdTime time;

    TripController(TripService trips, HouseholdTime time) {
        this.trips = trips;
        this.time = time;
    }

    @GetMapping
    List<TripSummaryView> list(HouseholdContext context) {
        return trips.list(context.requireHouseholdId(), context.userId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    TripView create(HouseholdContext context, @Valid @RequestBody CreateTripRequest request) {
        UUID householdId = context.requireHouseholdId();
        UUID id = trips.create(householdId, context.userId(), new NewTrip(request.city().name(),
                request.city().place(), request.startsOn(), request.endsOn(), request.bag(), request.purposes()),
                time.today(householdId));
        return trips.plan(householdId, context.userId(), id);
    }

    @GetMapping("/{id}")
    TripView get(HouseholdContext context, @PathVariable UUID id) {
        return trips.plan(context.requireHouseholdId(), context.userId(), id);
    }

    @PatchMapping("/{id}")
    TripView update(HouseholdContext context, @PathVariable UUID id, @Valid @RequestBody UpdateTripRequest request) {
        UUID householdId = context.requireHouseholdId();
        trips.update(householdId, context.userId(), id,
                new TripChanges(request.bag(), request.dayOccasions(), request.packedKeys(),
                        request.dayOutfit() == null ? null
                                : new DayOutfit(request.dayOutfit().date(), request.dayOutfit().clothingItemIds()),
                        request.leftOutIds(), request.packed()));
        return trips.plan(householdId, context.userId(), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(HouseholdContext context, @PathVariable UUID id) {
        trips.delete(context.requireHouseholdId(), context.userId(), id);
    }

    /** @param purposes shared out over the days; the first and last day of a longer trip are casual */
    record CreateTripRequest(@NotNull @Valid CityRequest city, @NotNull LocalDate startsOn,
                             @NotNull LocalDate endsOn, @NotNull BagSize bag,
                             @NotEmpty @Size(max = 6) List<@NotNull Occasion> purposes) {
    }

    /** @param clothingItemIds empty goes back to HOMI's suggestion */
    record DayOutfitRequest(@NotNull LocalDate date, @NotNull @Size(max = 7) List<@NotNull UUID> clothingItemIds) {
    }

    /**
     * Absent fields are left unchanged. {@code packedKeys} and {@code leftOutIds} replace the whole list.
     *
     * @param packed true packs the suitcase and keeps the outfits as they are; false allows changes again
     */
    record UpdateTripRequest(@Nullable BagSize bag, @Nullable @Size(min = 1, max = 21) List<@NotNull Occasion> dayOccasions,
                             @Nullable @Size(max = 200) Set<@NotNull @Pattern(regexp = "[A-Za-z0-9_-]{1,40}") String> packedKeys,
                             @Nullable @Valid DayOutfitRequest dayOutfit,
                             @Nullable @Size(max = 200) Set<@NotNull UUID> leftOutIds, @Nullable Boolean packed) {
    }
}
