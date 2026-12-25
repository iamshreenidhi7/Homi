package com.homi.wardrobe.application;

import com.homi.common.error.NotFoundException;
import com.homi.common.error.ValidationException;
import com.homi.common.web.ActionBatchRecorder;
import com.homi.common.web.ActionBatchRecorder.ChangeModule;
import com.homi.common.web.ActionBatchRecorder.ChangeType;
import com.homi.common.web.ActionBatchRecorder.RecordedChange;
import com.homi.common.web.PageResponse;
import com.homi.wardrobe.application.WardrobeViews.ClothingItemView;
import com.homi.wardrobe.application.WardrobeViews.OutfitSuggestionView;
import com.homi.wardrobe.application.WardrobeViews.OutfitView;
import com.homi.wardrobe.application.WardrobeViews.SuggestionsView;
import com.homi.wardrobe.domain.ClothingItem;
import com.homi.wardrobe.domain.Occasion;
import com.homi.wardrobe.domain.Outfit;
import com.homi.wardrobe.domain.OutfitEngine;
import com.homi.wardrobe.domain.OutfitEngine.Combination;
import com.homi.wardrobe.domain.OutfitEngine.Suggestions;
import com.homi.wardrobe.domain.OutfitWear;
import com.homi.wardrobe.domain.Season;
import com.homi.wardrobe.domain.events.OutfitSelected;
import com.homi.wardrobe.persistence.ClothingItemRepository;
import com.homi.wardrobe.persistence.OutfitRepository;
import com.homi.wardrobe.persistence.OutfitWearRepository;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Outfit suggestions, "Wear today" and saved outfits (FR-WARD-04 to 07, API.md §8.9). Suggestions
 * are computed per request and never stored; an outfit is stored only when it is worn or saved.
 */
@Service
public class OutfitService implements OutfitQueryService, OutfitCommandService {

    static final String WEAR_SUMMARY = "Marked %d items as worn today";
    static final String WARDROBE_PATH = "/wardrobe";
    private static final String PREVIOUS_WORN_ON = "wornOn";
    private static final String PREVIOUS_LAST_WORN = "lastWornOn";
    private static final String PREVIOUS_CREATED_OUTFIT = "createdOutfit";

    private final ClothingItemRepository items;
    private final OutfitRepository outfits;
    private final OutfitWearRepository wears;
    private final WardrobeMapper mapper;
    private final ActionBatchRecorder recorder;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    OutfitService(ClothingItemRepository items, OutfitRepository outfits, OutfitWearRepository wears,
                  WardrobeMapper mapper, ActionBatchRecorder recorder, ApplicationEventPublisher events, Clock clock) {
        this.items = items;
        this.outfits = outfits;
        this.wears = wears;
        this.mapper = mapper;
        this.recorder = recorder;
        this.events = events;
        this.clock = clock;
    }

    /** {@code GET /outfits/suggestions}: up to 3 combinations, or the categories still missing (FR-WARD-07). */
    @Transactional(readOnly = true)
    public SuggestionsView suggestions(UUID householdId, UUID userId, Occasion occasion, Season season, int shuffle,
                                       LocalDate today) {
        List<ClothingItem> wardrobe = items.findByHouseholdIdAndUserId(householdId, userId);
        Suggestions result = OutfitEngine.suggest(wardrobe.stream().map(WardrobeMapper::piece).toList(), occasion,
                season, today, shuffle);
        Map<UUID, ClothingItem> byId = byId(wardrobe);
        return new SuggestionsView(
                result.combinations().stream().map(combination -> view(combination, occasion, byId)).toList(),
                result.missingCategories().stream().map(Enum::name).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OutfitSuggestionView> suggestionFor(UUID householdId, UUID userId, LocalDate today) {
        DayOfWeek day = today.getDayOfWeek();
        Occasion occasion = day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY
                ? Occasion.CASUAL : Occasion.COLLEGE_OFFICE;
        return suggestions(householdId, userId, occasion, null, 0, today).suggestions().stream().findFirst();
    }

    /**
     * {@code POST /outfits/wear} (FR-WARD-06, J7): stores the outfit if it is new, records the wear
     * and the items' new last-worn date as one undoable change, and publishes {@link OutfitSelected}
     * for R10. Wearing the same outfit again on the same day changes nothing.
     */
    @Transactional
    public OutfitView wear(UUID householdId, UUID userId, List<UUID> itemIds, Occasion occasion, LocalDate today,
                           UUID actionBatchId) {
        List<ClothingItem> pieces = validCombination(householdId, userId, itemIds, occasion);
        Optional<Outfit> existing = findSameOutfit(householdId, userId, occasion, itemIds);
        Outfit outfit = existing.orElseGet(() -> outfits.save(new Outfit(householdId, userId, occasion, itemIds)));
        OutfitWear.Key key = new OutfitWear.Key(outfit.getId(), today);
        if (wears.existsById(key)) {
            return view(outfit);
        }

        Map<String, Object> lastWorn = new HashMap<>();
        pieces.forEach(item -> lastWorn.put(item.getId().toString(),
                item.getLastWornOn().map(LocalDate::toString).orElse(null)));
        Map<String, Object> previousState = new HashMap<>();
        previousState.put(PREVIOUS_WORN_ON, today.toString());
        previousState.put(PREVIOUS_LAST_WORN, lastWorn);
        previousState.put(PREVIOUS_CREATED_OUTFIT, existing.isEmpty());

        pieces.forEach(item -> item.markWornOn(today));
        wears.save(new OutfitWear(outfit.getId(), today, clock.instant()));
        if (actionBatchId != null) {
            recorder.record(actionBatchId, new RecordedChange(ChangeModule.WARDROBE, ChangeType.UPDATE,
                    WEAR_TARGET_TABLE, outfit.getId(), previousState, WEAR_SUMMARY.formatted(pieces.size()),
                    WARDROBE_PATH));
        }
        events.publishEvent(new OutfitSelected(householdId, userId, outfit.getId(), today));
        return view(outfit);
    }

    @Override
    @Transactional
    public void undoWear(UUID householdId, UUID outfitId, Map<String, Object> previousState) {
        LocalDate wornOn = LocalDate.parse((String) previousState.get(PREVIOUS_WORN_ON));
        Object lastWornState = previousState.get(PREVIOUS_LAST_WORN);
        Map<?, ?> lastWorn = lastWornState instanceof Map<?, ?> map ? map : Map.of();
        Set<UUID> itemIds = lastWorn.keySet().stream().map(id -> UUID.fromString(id.toString()))
                .collect(Collectors.toSet());

        // Restore only dates this wear set: an item worn again since keeps its newer date.
        for (ClothingItem item : items.findByHouseholdIdAndIdIn(householdId, itemIds)) {
            if (item.getLastWornOn().filter(wornOn::equals).isPresent()) {
                Object previous = lastWorn.get(item.getId().toString());
                item.markWornOn(previous == null ? null : LocalDate.parse(previous.toString()));
            }
        }
        Optional<Outfit> outfit = outfits.findByIdAndHouseholdId(outfitId, householdId);
        if (outfit.isEmpty()) {
            return;
        }
        long wearCount = wears.countByIdOutfitId(outfitId);
        wears.findById(new OutfitWear.Key(outfitId, wornOn)).ifPresent(wears::delete);
        boolean createdByWear = Boolean.TRUE.equals(previousState.get(PREVIOUS_CREATED_OUTFIT));
        if (createdByWear && !outfit.get().isSaved() && wearCount <= 1) {
            outfits.delete(outfit.get());
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<OutfitView> saved(UUID householdId, UUID userId, int page, int size) {
        Page<Outfit> result = outfits.findByHouseholdIdAndUserIdAndSavedTrueOrderByCreatedAtDescIdAsc(householdId,
                userId, PageRequest.of(page, size));
        Map<UUID, OutfitView> views = views(householdId, userId, result.getContent());
        return PageResponse.of(result, outfit -> views.get(outfit.getId()));
    }

    /** {@code POST /outfits/saved} (US-63): returns the existing outfit if the same set is already stored. */
    @Transactional
    public OutfitView save(UUID householdId, UUID userId, List<UUID> itemIds, Occasion occasion) {
        validCombination(householdId, userId, itemIds, occasion);
        Outfit outfit = findSameOutfit(householdId, userId, occasion, itemIds)
                .orElseGet(() -> outfits.save(new Outfit(householdId, userId, occasion, itemIds)));
        outfit.save();
        return view(outfit);
    }

    /** {@code DELETE /outfits/saved/{id}}: worn outfits stay for their wear history. */
    @Transactional
    public void unsave(UUID householdId, UUID userId, UUID outfitId) {
        Outfit outfit = outfits.findByIdAndHouseholdIdAndUserId(outfitId, householdId, userId)
                .filter(Outfit::isSaved)
                .orElseThrow(NotFoundException::new);
        outfit.unsave();
        if (wears.countByIdOutfitId(outfitId) == 0) {
            outfits.delete(outfit);
        }
    }

    private List<ClothingItem> validCombination(UUID householdId, UUID userId, List<UUID> itemIds,
                                                Occasion occasion) {
        Set<UUID> distinct = new LinkedHashSet<>(itemIds);
        if (distinct.size() != itemIds.size() || distinct.size() < OutfitEngine.MIN_PIECES
                || distinct.size() > OutfitEngine.MAX_PIECES) {
            throw ValidationException.ofField("clothingItemIds", "OUT_OF_RANGE", "Pick 2 to 7 different items.");
        }
        List<ClothingItem> pieces = items.findByHouseholdIdAndUserIdAndIdIn(householdId, userId, distinct);
        if (pieces.size() != distinct.size()) {
            throw new NotFoundException();
        }
        if (!OutfitEngine.isValidOutfit(pieces.stream().map(WardrobeMapper::piece).toList(), occasion)) {
            throw ValidationException.ofField("clothingItemIds", "INVALID_VALUE",
                    "Pick a top, bottom and shoes, or a dress or set and shoes, that suit the occasion.");
        }
        return pieces;
    }

    private Optional<Outfit> findSameOutfit(UUID householdId, UUID userId, Occasion occasion, Collection<UUID> ids) {
        return outfits.findByHouseholdIdAndUserIdAndOccasion(householdId, userId, occasion).stream()
                .filter(outfit -> outfit.hasSameItems(ids))
                .findFirst();
    }

    private OutfitView view(Outfit outfit) {
        return views(outfit.getHouseholdId(), outfit.getUserId(), List.of(outfit)).get(outfit.getId());
    }

    private Map<UUID, OutfitView> views(UUID householdId, UUID userId, List<Outfit> page) {
        Set<UUID> itemIds = new HashSet<>();
        page.forEach(outfit -> itemIds.addAll(outfit.getItemIds()));
        Map<UUID, ClothingItem> byId = byId(items.findByHouseholdIdAndUserIdAndIdIn(householdId, userId, itemIds));
        Map<UUID, LocalDate> lastWears = page.isEmpty() ? Map.of()
                : wears.findLastWears(page.stream().map(Outfit::getId).toList()).stream()
                        .collect(Collectors.toMap(OutfitWearRepository.LastWear::getOutfitId,
                                OutfitWearRepository.LastWear::getLastWornOn));
        Map<UUID, OutfitView> views = new HashMap<>();
        for (Outfit outfit : page) {
            List<ClothingItemView> pieces = outfit.getItemIds().stream()
                    .map(byId::get)
                    .filter(java.util.Objects::nonNull)
                    .sorted(java.util.Comparator.comparing(ClothingItem::getCategory)
                            .thenComparing(item -> item.getId().toString()))
                    .map(mapper::view)
                    .toList();
            views.put(outfit.getId(), new OutfitView(outfit.getId(), pieces, outfit.getOccasion().name(),
                    outfit.isSaved(), lastWears.get(outfit.getId()), outfit.getCreatedAt()));
        }
        return views;
    }

    private OutfitSuggestionView view(Combination combination, Occasion occasion, Map<UUID, ClothingItem> byId) {
        List<ClothingItemView> pieces = combination.pieces().stream()
                .map(piece -> mapper.view(byId.get(piece.id())))
                .toList();
        return new OutfitSuggestionView(pieces, occasion.name(), combination.score(), combination.reason());
    }

    private static Map<UUID, ClothingItem> byId(Collection<ClothingItem> clothing) {
        return clothing.stream().collect(Collectors.toMap(ClothingItem::getId, Function.identity()));
    }
}
