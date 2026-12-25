import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type {
  ActionResult,
  City,
  ClothingCategory,
  ClothingFromPhoto,
  ClothingItem,
  ClothingType,
  ClothingWrite,
  Occasion,
  Outfit,
  OutfitOptionsRequest,
  OutfitOptionsResponse,
  Trip,
  TripSummary,
  TripUpdate,
  TripWrite,
  WeatherCity,
} from '@/api/contract';
import { api } from '@/lib/apiClient';
import { usePagedList } from '@/lib/hooks/usePagedList';
import { QUERY_ROOTS } from '@/lib/queryRoots';

export interface WardrobeFilters {
  category?: string[];
  clothingType?: string[];
  colour?: string[];
  occasion?: string[];
}

export const wardrobeKeys = {
  all: [QUERY_ROOTS.wardrobe] as const,
  items: (f: WardrobeFilters) => [QUERY_ROOTS.wardrobe, 'items', f] as const,
};
export const outfitKeys = {
  all: [QUERY_ROOTS.outfits] as const,
  options: (request: OutfitOptionsRequest) => [QUERY_ROOTS.outfits, 'options', request] as const,
  saved: () => [QUERY_ROOTS.outfits, 'saved'] as const,
};
export const travelKeys = {
  city: () => [QUERY_ROOTS.wardrobe, 'weather-city'] as const,
  citySearch: (name: string) => ['wardrobe-cities', name] as const,
  trips: () => [QUERY_ROOTS.wardrobe, 'trips'] as const,
  trip: (id: string) => [QUERY_ROOTS.wardrobe, 'trips', id] as const,
};

export function useClothes(filters: WardrobeFilters = {}) {
  return usePagedList<ClothingItem>(wardrobeKeys.items(filters), '/wardrobe/items', { ...filters });
}

function useInvalidateWardrobe() {
  const qc = useQueryClient();
  return () => {
    void qc.invalidateQueries({ queryKey: wardrobeKeys.all });
    void qc.invalidateQueries({ queryKey: outfitKeys.all });
    void qc.invalidateQueries({ queryKey: [QUERY_ROOTS.briefing] });
  };
}

/** The user gives a photo and what it is; the server works out the rest (ADR 0032). */
export function useAddFromPhoto() {
  const invalidate = useInvalidateWardrobe();
  return useMutation({
    mutationFn: ({ category, clothingType, file }: { category: ClothingCategory; clothingType: ClothingType | null; file: File }) => {
      const form = new FormData();
      form.append('category', category);
      if (clothingType) form.append('clothingType', clothingType);
      form.append('file', file);
      return api.post<ClothingFromPhoto>('/wardrobe/items/from-photo', form);
    },
    onSuccess: invalidate,
  });
}

export function useUpdateClothing() {
  const invalidate = useInvalidateWardrobe();
  return useMutation({ mutationFn: ({ id, ...body }: Partial<ClothingWrite> & { id: string }) => api.patch<ClothingItem>(`/wardrobe/items/${id}`, body), onSuccess: invalidate });
}

export function useDeleteClothing() {
  const invalidate = useInvalidateWardrobe();
  return useMutation({ mutationFn: (id: string) => api.delete<void>(`/wardrobe/items/${id}`), onSuccess: invalidate });
}

/** Photo is uploaded separately, so a failed upload never loses the item (API.md §8.8). */
export function useUploadPhoto() {
  const invalidate = useInvalidateWardrobe();
  return useMutation({
    mutationFn: ({ id, file }: { id: string; file: File }) => {
      const form = new FormData();
      form.append('file', file);
      return api.put<ClothingItem & { warnings?: { code: string; message: string }[] }>(`/wardrobe/items/${id}/photo`, form);
    },
    onSettled: invalidate,
  });
}

export function useRemovePhoto() {
  const invalidate = useInvalidateWardrobe();
  return useMutation({ mutationFn: (id: string) => api.delete<ClothingItem>(`/wardrobe/items/${id}/photo`), onSuccess: invalidate });
}

export function useWearOutfit() {
  const invalidate = useInvalidateWardrobe();
  return useMutation({
    mutationFn: (body: { clothingItemIds: string[]; occasion: Occasion }) => api.post<ActionResult<Outfit>>('/outfits/wear', body),
    onSuccess: invalidate,
  });
}

export function useSavedOutfits() {
  return usePagedList<Outfit>(outfitKeys.saved(), '/outfits/saved');
}

export function useSaveOutfit() {
  const invalidate = useInvalidateWardrobe();
  return useMutation({ mutationFn: (body: { clothingItemIds: string[]; occasion: Occasion }) => api.post<Outfit>('/outfits/saved', body), onSuccess: invalidate });
}

export function useUnsaveOutfit() {
  const invalidate = useInvalidateWardrobe();
  return useMutation({ mutationFn: (id: string) => api.delete<void>(`/outfits/saved/${id}`), onSuccess: invalidate });
}

/** Whether the user has asked for outfits, by typing or by picking an occasion. */
export const isOutfitSearch = (request: OutfitOptionsRequest) => Boolean(request.text || request.occasion);

/** Several outfits with pros and cons for a typed or picked request. A POST that only reads. */
export function useOutfitOptions(request: OutfitOptionsRequest) {
  return useQuery({
    queryKey: outfitKeys.options(request),
    queryFn: () => api.post<OutfitOptionsResponse>('/outfits/options', request),
    // The answer from before the first search is for no request in particular, so it must not show as its result.
    placeholderData: (previous, query) => (query && isOutfitSearch(query.queryKey[2]) === isOutfitSearch(request) ? previous : undefined),
  });
}

/** Where the user is, for the forecast. */
export function useWeatherCity() {
  return useQuery({ queryKey: travelKeys.city(), queryFn: () => api.get<WeatherCity>('/wardrobe/weather-city') });
}

export function useCitySearch(name: string) {
  return useQuery({
    queryKey: travelKeys.citySearch(name),
    queryFn: () => api.post<City[]>('/wardrobe/cities/search', { name }),
    enabled: name.length >= 2,
    staleTime: Infinity,
    retry: false,
  });
}

export function useSetWeatherCity() {
  const invalidate = useInvalidateWardrobe();
  return useMutation({ mutationFn: (city: City) => api.put<WeatherCity>('/wardrobe/weather-city', city), onSuccess: invalidate });
}

export function useTrips() {
  return useQuery({ queryKey: travelKeys.trips(), queryFn: () => api.get<TripSummary[]>('/wardrobe/trips') });
}

export function useTrip(id: string) {
  return useQuery({ queryKey: travelKeys.trip(id), queryFn: () => api.get<Trip>(`/wardrobe/trips/${id}`) });
}

export function useCreateTrip() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: TripWrite) => api.post<Trip>('/wardrobe/trips', body),
    onSuccess: (trip) => {
      qc.setQueryData(travelKeys.trip(trip.id), trip);
      void qc.invalidateQueries({ queryKey: travelKeys.trips(), exact: true });
    },
  });
}

/** Changes to the bag, a day or what stays home plan the trip again; packing keeps it as it is. */
export function useUpdateTrip(id: string) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: TripUpdate) => api.patch<Trip>(`/wardrobe/trips/${id}`, body),
    scope: { id: `trip-${id}` },
    onSuccess: (trip) => {
      qc.setQueryData(travelKeys.trip(id), trip);
      void qc.invalidateQueries({ queryKey: travelKeys.trips(), exact: true });
    },
  });
}

/**
 * Ticks an item off the packing list. The tick shows at once. Requests of one trip run one after another and each sends
 * the whole list as it is when it starts, so quick taps cannot overwrite each other.
 */
export function usePackItem(id: string) {
  const qc = useQueryClient();
  const key = travelKeys.trip(id);
  return useMutation({
    mutationFn: () => api.patch<Trip>(`/wardrobe/trips/${id}`, { packedKeys: qc.getQueryData<Trip>(key)?.packedKeys ?? [] }),
    scope: { id: `trip-${id}` },
    onMutate: async (change: { itemKey: string; packed: boolean }) => {
      await qc.cancelQueries({ queryKey: key });
      qc.setQueryData<Trip>(key, (trip) => {
        if (!trip) return trip;
        const others = trip.packedKeys.filter((k) => k !== change.itemKey);
        return { ...trip, packedKeys: change.packed ? [...others, change.itemKey] : others };
      });
    },
    onError: () => void qc.invalidateQueries({ queryKey: key }),
  });
}

export function useDeleteTrip() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => api.delete<void>(`/wardrobe/trips/${id}`),
    onSuccess: () => qc.invalidateQueries({ queryKey: travelKeys.trips(), exact: true }),
  });
}
