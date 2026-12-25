package com.homi.wardrobe.domain;

import com.homi.common.persistence.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** DATABASE.md §4.8 {@code trips}: where, when and why; the itinerary itself is planned on request. */
@Entity
@Table(name = "trips")
@EntityListeners(AuditingEntityListener.class)
public class Trip extends AssignedIdEntity {

    @Column(name = "household_id", nullable = false, updatable = false)
    private UUID householdId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "city_name", nullable = false, updatable = false)
    private String cityName;

    @Embedded
    private Place place;

    @Column(name = "starts_on", nullable = false, updatable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false, updatable = false)
    private LocalDate endsOn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BagSize bag;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "day_occasions", nullable = false, columnDefinition = "text[]")
    private List<String> dayOccasions = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "packed_keys", nullable = false, columnDefinition = "text[]")
    private List<String> packedKeys = new ArrayList<>();

    /** The pieces the user picked, by date. Days without an entry follow HOMI's suggestion. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "chosen_outfits", nullable = false)
    private Map<String, List<String>> chosenOutfits = new HashMap<>();

    /** Pieces that stay at home, so no day suggests them. */
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "left_out_ids", nullable = false, columnDefinition = "uuid[]")
    private List<UUID> leftOutIds = new ArrayList<>();

    /** Every day's pieces once the suitcase is packed, so a new forecast doesn't change what is in it; else null. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "packed_outfits")
    private Map<String, List<String>> packedOutfits;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Trip() {
    }

    public Trip(UUID householdId, UUID userId, String cityName, Place place, LocalDate startsOn, LocalDate endsOn,
                BagSize bag, List<Occasion> dayOccasions) {
        super(UUID.randomUUID());
        this.householdId = Objects.requireNonNull(householdId);
        this.userId = Objects.requireNonNull(userId);
        this.cityName = Objects.requireNonNull(cityName);
        this.place = Objects.requireNonNull(place);
        this.startsOn = Objects.requireNonNull(startsOn);
        this.endsOn = Objects.requireNonNull(endsOn);
        changeBag(bag);
        changeDayOccasions(dayOccasions);
    }

    public void changeBag(BagSize newBag) {
        this.bag = Objects.requireNonNull(newBag);
    }

    public void changeDayOccasions(List<Occasion> occasions) {
        if (occasions.size() != dayCount()) {
            throw new IllegalArgumentException("One occasion per day is required");
        }
        // A picked outfit was for the old occasion.
        for (int i = 0; i < dayOccasions.size(); i++) {
            if (!dayOccasions.get(i).equals(occasions.get(i).name())) {
                chooseOutfit(startsOn.plusDays(i), List.of());
            }
        }
        this.dayOccasions = occasions.stream().map(Enum::name).collect(Collectors.toCollection(ArrayList::new));
    }

    public void changePackedKeys(Collection<String> keys) {
        this.packedKeys = keys.stream().distinct().sorted().collect(Collectors.toCollection(ArrayList::new));
    }

    /** Brings these pieces along even if they were left out. No pieces means HOMI's suggestion again. */
    public void chooseOutfit(LocalDate date, Collection<UUID> itemIds) {
        // A new map, because Hibernate compares JSON values as a whole.
        Map<String, List<String>> outfits = new HashMap<>(chosenOutfits);
        if (itemIds.isEmpty()) {
            outfits.remove(date.toString());
        } else {
            outfits.put(date.toString(), itemIds.stream().map(UUID::toString).toList());
        }
        this.chosenOutfits = outfits;
        this.leftOutIds = leftOutIds.stream().filter(id -> !itemIds.contains(id))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /** Picked outfits lose these pieces but keep the rest; a day with none left follows HOMI's suggestion again. */
    public void leaveOut(Collection<UUID> itemIds) {
        this.leftOutIds = itemIds.stream().distinct().collect(Collectors.toCollection(ArrayList::new));
        Set<String> ids = itemIds.stream().map(UUID::toString).collect(Collectors.toSet());
        Map<String, List<String>> outfits = new HashMap<>();
        chosenOutfits.forEach((date, pieces) -> {
            List<String> kept = pieces.stream().filter(id -> !ids.contains(id)).toList();
            if (!kept.isEmpty()) {
                outfits.put(date, kept);
            }
        });
        this.chosenOutfits = outfits;
    }

    public void pack(Map<LocalDate, List<UUID>> outfits) {
        this.packedOutfits = outfits.entrySet().stream().collect(Collectors.toMap(entry -> entry.getKey().toString(),
                entry -> entry.getValue().stream().map(UUID::toString).toList()));
    }

    public void unpack() {
        this.packedOutfits = null;
    }

    public boolean isPacked() {
        return packedOutfits != null;
    }

    /** What is packed for the day, which may be nothing. Empty unless the suitcase is packed. */
    public Optional<List<UUID>> packedOutfit(LocalDate date) {
        return Optional.ofNullable(packedOutfits).map(outfits -> ids(outfits.get(date.toString())));
    }

    /** The pieces the user picked for the day, or none. */
    public List<UUID> chosenOutfit(LocalDate date) {
        return ids(chosenOutfits.get(date.toString()));
    }

    private static List<UUID> ids(List<String> values) {
        return values == null ? List.of() : values.stream().map(UUID::fromString).toList();
    }

    public List<UUID> getLeftOutIds() {
        return List.copyOf(leftOutIds);
    }

    public int dayCount() {
        return (int) (endsOn.toEpochDay() - startsOn.toEpochDay()) + 1;
    }

    public String getCityName() {
        return cityName;
    }

    public Place getPlace() {
        return place;
    }

    public LocalDate getStartsOn() {
        return startsOn;
    }

    public LocalDate getEndsOn() {
        return endsOn;
    }

    public BagSize getBag() {
        return bag;
    }

    public List<Occasion> getDayOccasions() {
        return dayOccasions.stream().map(Occasion::valueOf).toList();
    }

    public List<String> getPackedKeys() {
        return List.copyOf(packedKeys);
    }
}
