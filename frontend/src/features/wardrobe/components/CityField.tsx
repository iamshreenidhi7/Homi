import { useState } from 'react';
import type { City } from '@/api/contract';
import { Autocomplete } from '@/design-system';
import { useDebouncedValue } from '@/lib/hooks/useDebouncedValue';
import { useCitySearch } from '../api/queries';

const idOf = (city: City) => `${city.latitude},${city.longitude}`;

/** Finds a city by name for the forecast. Nothing is chosen until the user picks one from the list. */
export function CityField({ label, value, onChange, error, helper, autoFocus }: { label: string; value: City | null; onChange: (city: City | null) => void; error?: string; helper?: string; autoFocus?: boolean }) {
  const [query, setQuery] = useState(value?.name ?? '');
  const search = useCitySearch(useDebouncedValue(value ? '' : query.trim(), 400));
  const found = search.data ?? [];
  const nothing = search.isSuccess && found.length === 0 && query.trim().length >= 2 && !value;
  return (
    <Autocomplete
      inlineList
      label={label}
      query={query}
      autoFocus={autoFocus}
      placeholder="e.g. Pune"
      loading={search.isFetching}
      options={found.map((c) => ({ id: idOf(c), label: c.name, meta: c.region ?? undefined }))}
      onQueryChange={(q) => {
        setQuery(q);
        if (value) onChange(null);
      }}
      onSelect={(option) => {
        const city = found.find((c) => idOf(c) === option.id);
        if (!city) return;
        setQuery(city.name);
        onChange(city);
      }}
      error={error ?? (search.isError && !value ? "Couldn't search for cities. Try again in a while." : undefined)}
      helper={nothing ? 'No city with that name.' : value?.region ?? helper}
    />
  );
}
