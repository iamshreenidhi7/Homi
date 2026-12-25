import { useMemo, useState } from 'react';
import { Archive, Clock3, Plus } from 'lucide-react';
import type { IngredientCategory, PantryItem } from '@/api/contract';
import {
  Button,
  ChipRow,
  EmptyState,
  ErrorState,
  Fab,
  FilterChip,
  FilteredEmpty,
  LinkButton,
  ListContainer,
  LoadMore,
  LoadingState,
  SearchField,
  SectionHeading,
  SkeletonRows,
} from '@/design-system';
import { page } from '@/app/layout/page';
import { useToday } from '@/app/hooks/useToday';
import { KitchenHeader } from '@/features/kitchen';
import { errorMessage } from '@/lib/errors/messages';
import { INGREDIENT_CATEGORY_LABELS } from '@/lib/format/labels';
import { useDebouncedValue } from '@/lib/hooks/useDebouncedValue';
import { useHighlight } from '@/lib/hooks/useHighlight';
import { loadMoreProps, useLoadAll } from '@/lib/hooks/usePagedList';
import { useSessionState } from '@/lib/hooks/useSessionState';
import { usePantryItems, type PantryFilters } from '../api/queries';
import { PantryItemSheet } from '../components/PantryItemSheet';
import { PantryRow } from '../components/PantryRow';
import styles from '../components/pantry.module.css';

interface Filters {
  q: string;
  expiring: boolean;
  low: boolean;
  locations: string[];
  categories: IngredientCategory[];
}
const NO_FILTERS: Filters = { q: '', expiring: false, low: false, locations: [], categories: [] };

const LOCATIONS = [
  { value: 'FRIDGE', label: 'Fridge' },
  { value: 'FREEZER', label: 'Freezer' },
  { value: 'SHELF', label: 'Shelf' },
];

function isUseSoon(p: PantryItem) {
  return p.status.includes('EXPIRING_SOON') || (p.status.includes('EXPIRED') && p.batches.some((b) => b.status === 'EXPIRED'));
}

/** S14 Pantry (DESIGN §15.5). Filters persist for the session (DESIGN §8.6). */
export function PantryPage() {
  const today = useToday();
  const [filters, setFilters] = useSessionState<Filters>('pantry.filters', NO_FILTERS);
  const [sheet, setSheet] = useState<{ open: boolean; item: PantryItem | null }>({ open: false, item: null });
  const { highlightedId, highlight } = useHighlight();

  const q = useDebouncedValue(filters.q.trim());
  const serverFilters: PantryFilters = {
    q: q || undefined,
    status: [...(filters.expiring ? ['EXPIRING_SOON', 'EXPIRED'] : []), ...(filters.low ? ['LOW_STOCK', 'OUT_OF_STOCK'] : [])],
    location: filters.locations,
    category: filters.categories,
  };
  const anyFilter = Boolean(serverFilters.q) || filters.expiring || filters.low || filters.locations.length > 0 || filters.categories.length > 0;
  const all = usePantryItems({});
  const filtered = usePantryItems(serverFilters);
  const source = anyFilter ? filtered.data : all.data;
  const items = useMemo(() => source?.items ?? [], [source]);

  const categoriesPresent = useMemo(
    () => Array.from(new Set((all.data?.items ?? []).map((p) => p.ingredient.category))).sort((a, b) => INGREDIENT_CATEGORY_LABELS[a].localeCompare(INGREDIENT_CATEGORY_LABELS[b])),
    [all.data],
  );

  const { useSoon, groups } = useMemo(() => {
    const soon = items.filter(isUseSoon).sort((a, b) => (a.nearestExpiryDate ?? '9999').localeCompare(b.nearestExpiryDate ?? '9999'));
    const rest = items.filter((p) => !isUseSoon(p));
    const byCat = new Map<IngredientCategory, PantryItem[]>();
    rest.forEach((p) => byCat.set(p.ingredient.category, [...(byCat.get(p.ingredient.category) ?? []), p]));
    const sorted = Array.from(byCat.entries())
      .map(([cat, list]) => [cat, list.sort((a, b) => a.ingredient.name.localeCompare(b.ingredient.name))] as const)
      .sort((a, b) => INGREDIENT_CATEGORY_LABELS[a[0]].localeCompare(INGREDIENT_CATEGORY_LABELS[b[0]]));
    return { useSoon: soon, groups: sorted };
  }, [items]);

  const toggleList = <T extends string>(list: T[], v: T) => (list.includes(v) ? list.filter((x) => x !== v) : [...list, v]);
  const openAdd = () => setSheet({ open: true, item: null });
  const query = anyFilter ? filtered : all;
  // Rows are grouped by "Use soon" and category, so every page is needed.
  useLoadAll(query);
  const pantryEmpty = all.isSuccess && all.data.totalItems === 0;

  return (
    <div className={page.container}>
      <KitchenHeader
        documentTitle="Pantry"
        primaryAction={
          <Button variant="primary" icon={Plus} onClick={openAdd}>
            Add item
          </Button>
        }
      />

      {!pantryEmpty ? (
        <div className={styles.toolbar}>
          <SearchField label="Search pantry" placeholder="Search pantry" value={filters.q} onValueChange={(q) => setFilters((f) => ({ ...f, q }))} />
          <ChipRow label="Filter pantry" showClear={anyFilter} onClear={() => setFilters(NO_FILTERS)}>
            <FilterChip label="Expiring" selected={filters.expiring} onToggle={() => setFilters((f) => ({ ...f, expiring: !f.expiring }))} />
            <FilterChip label="Running low" selected={filters.low} onToggle={() => setFilters((f) => ({ ...f, low: !f.low }))} />
            {LOCATIONS.map((l) => (
              <FilterChip key={l.value} label={l.label} selected={filters.locations.includes(l.value)} onToggle={() => setFilters((f) => ({ ...f, locations: toggleList(f.locations, l.value) }))} />
            ))}
            {categoriesPresent.map((c) => (
              <FilterChip key={c} label={INGREDIENT_CATEGORY_LABELS[c]} selected={filters.categories.includes(c)} onToggle={() => setFilters((f) => ({ ...f, categories: toggleList(f.categories, c) }))} />
            ))}
          </ChipRow>
        </div>
      ) : null}

      {query.isPending ? (
        <LoadingState>
          <SkeletonRows count={8} leading={false} />
        </LoadingState>
      ) : !query.data ? (
        <ErrorState title="Couldn't load your pantry" reason={errorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : pantryEmpty ? (
        <EmptyState
          icon={Archive}
          title="Your pantry is empty."
          description="Add what's in your kitchen to get recipe ideas."
          action={
            <Button variant="primary" icon={Plus} onClick={openAdd}>
              Add item
            </Button>
          }
        />
      ) : items.length === 0 ? (
        <FilteredEmpty title="No items match these filters." onClear={() => setFilters(NO_FILTERS)} />
      ) : (
        <>
          {useSoon.length ? (
            <section className={styles.group} aria-labelledby="use-soon">
              <SectionHeading
                id="use-soon"
                title="Use soon"
                count={useSoon.length}
                icon={Clock3}
                tone="attention"
                first
                action={
                  <LinkButton variant="ghost" size="sm" to={`/kitchen/recipes?usesIngredientId=${useSoon[0].ingredient.id}`}>
                    Find recipes
                  </LinkButton>
                }
              />
              <ListContainer>
                {useSoon.map((p) => (
                  <PantryRow key={p.id} item={p} today={today} highlighted={highlightedId === p.id} onOpen={() => setSheet({ open: true, item: p })} />
                ))}
              </ListContainer>
            </section>
          ) : null}
          {groups.map(([cat, list], i) => (
            <section key={cat} className={styles.group} aria-labelledby={`cat-${cat}`}>
              <SectionHeading id={`cat-${cat}`} title={INGREDIENT_CATEGORY_LABELS[cat]} count={list.length} first={i === 0 && !useSoon.length} />
              <ListContainer>
                {list.map((p) => (
                  <PantryRow key={p.id} item={p} today={today} highlighted={highlightedId === p.id} onOpen={() => setSheet({ open: true, item: p })} />
                ))}
              </ListContainer>
            </section>
          ))}
          <LoadMore {...loadMoreProps(query)} />
        </>
      )}

      <Fab label="Add item" onClick={openAdd} />
      <PantryItemSheet open={sheet.open} item={sheet.item} onOpenChange={(open) => setSheet((s) => ({ ...s, open }))} onSaved={(p) => highlight(p.id)} />
    </div>
  );
}
