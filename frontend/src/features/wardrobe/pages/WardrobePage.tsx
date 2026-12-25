import { useState } from 'react';
import { Plus, Shirt } from 'lucide-react';
import type { ClothingCategory, ClothingColour, ClothingItem, ClothingType, Occasion } from '@/api/contract';
import { Badge, Button, ChipRow, EmptyState, ErrorState, Fab, FilterChip, FilteredEmpty, LoadMore, LoadingState, SkeletonCards } from '@/design-system';
import { page } from '@/app/layout/page';
import { useToday } from '@/app/hooks/useToday';
import { errorMessage } from '@/lib/errors/messages';
import { daysBetween } from '@/lib/format/dates';
import { CLOTHING_CATEGORY_LABELS, CLOTHING_TYPE_LABELS, COLOUR_LABELS, OCCASION_LABELS } from '@/lib/format/labels';
import { loadMoreProps } from '@/lib/hooks/usePagedList';
import { useSessionState } from '@/lib/hooks/useSessionState';
import { useClothes } from '../api/queries';
import { AddClothesSheet } from '../components/AddClothesSheet';
import { ClothingFormSheet } from '../components/ClothingFormSheet';
import { ClothingPhoto } from '../components/ClothingPhoto';
import { typesOf } from '../components/clothingTypes';
import { itemName } from '../components/itemName';
import { WardrobeHeader } from '../components/WardrobeHeader';
import styles from '../components/wardrobe.module.css';

interface Filters {
  categories: ClothingCategory[];
  types: ClothingType[];
  colours: ClothingColour[];
  occasions: Occasion[];
}
const NONE: Filters = { categories: [], types: [], colours: [], occasions: [] };

function wornLabel(item: ClothingItem, today: string) {
  if (!item.lastWornOn) return 'Not worn yet';
  const d = daysBetween(item.lastWornOn, today);
  return d <= 0 ? 'Worn today' : d === 1 ? 'Worn yesterday' : `Worn ${d} days ago`;
}

/** S24 Wardrobe items (DESIGN §15.6). Each member sees only their own clothes. */
export function WardrobePage() {
  const today = useToday();
  const [filters, setFilters] = useSessionState<Filters>('wardrobe.filters', NONE);
  const [adding, setAdding] = useState(false);
  const [edit, setEdit] = useState<{ open: boolean; item: ClothingItem | null }>({ open: false, item: null });
  const all = useClothes({});
  const any = filters.categories.length + filters.colours.length + filters.occasions.length > 0;
  const filtered = useClothes({ category: filters.categories, clothingType: filters.types, colour: filters.colours, occasion: filters.occasions });
  const query = any ? filtered : all;
  const items = query.data?.items ?? [];
  const toggle = <T,>(list: T[], v: T) => (list.includes(v) ? list.filter((x) => x !== v) : [...list, v]);
  const coloursPresent = Array.from(new Set((all.data?.items ?? []).map((i) => i.colour)));
  const empty = all.isSuccess && all.data.totalItems === 0;
  // Kinds narrow a chosen category, so they go away with it.
  const toggleCategory = (c: ClothingCategory) =>
    setFilters((f) => ({ ...f, categories: toggle(f.categories, c), types: f.categories.includes(c) ? f.types.filter((t) => !typesOf(c).includes(t)) : f.types }));
  const typeChips = filters.categories.flatMap(typesOf);
  const openNew = () => setAdding(true);

  return (
    <div className={page.container}>
      <WardrobeHeader
        documentTitle="Wardrobe"
        primaryAction={
          <Button variant="primary" icon={Plus} onClick={openNew}>
            Add clothing
          </Button>
        }
      />
      {!empty ? (
        <div className={styles.filters}>
          <ChipRow label="Filter clothes" showClear={any} onClear={() => setFilters(NONE)}>
            {(Object.keys(CLOTHING_CATEGORY_LABELS) as ClothingCategory[]).map((c) => (
              <FilterChip key={c} label={CLOTHING_CATEGORY_LABELS[c]} selected={filters.categories.includes(c)} onToggle={() => toggleCategory(c)} />
            ))}
            {(Object.keys(OCCASION_LABELS) as Occasion[]).map((o) => (
              <FilterChip key={o} label={OCCASION_LABELS[o]} selected={filters.occasions.includes(o)} onToggle={() => setFilters((f) => ({ ...f, occasions: toggle(f.occasions, o) }))} />
            ))}
            {coloursPresent.map((c) => (
              <FilterChip key={c} label={COLOUR_LABELS[c]} selected={filters.colours.includes(c)} onToggle={() => setFilters((f) => ({ ...f, colours: toggle(f.colours, c) }))} />
            ))}
          </ChipRow>
          {typeChips.length ? (
            <div className={styles.typeFilters}>
              <ChipRow label="Filter by kind">
                {typeChips.map((t) => (
                  <FilterChip key={t} label={CLOTHING_TYPE_LABELS[t]} selected={filters.types.includes(t)} onToggle={() => setFilters((f) => ({ ...f, types: toggle(f.types, t) }))} />
                ))}
              </ChipRow>
            </div>
          ) : null}
        </div>
      ) : null}
      {query.isPending ? (
        <LoadingState>
          <div style={{ marginTop: 'var(--space-4)' }}>
            <SkeletonCards count={8} imageRatio="1 / 1" />
          </div>
        </LoadingState>
      ) : !query.data ? (
        <ErrorState title="Couldn't load your wardrobe" reason={errorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : empty ? (
        <EmptyState
          icon={Shirt}
          title="Your wardrobe is empty. Add your first clothing item."
          description="Upload photos of what you own. HOMI sorts them and suggests outfits for the day."
          action={
            <Button variant="primary" icon={Plus} onClick={openNew}>
              Upload item
            </Button>
          }
        />
      ) : items.length === 0 ? (
        <FilteredEmpty title="No clothes match these filters." onClear={() => setFilters(NONE)} />
      ) : (
        <>
        <ul className={styles.grid} aria-label="Clothes">
          {items.map((i) => (
            <li key={i.id} className={styles.tile}>
              {/* Named by its visible text, with "Edit" in front for screen readers (WCAG 2.5.3 label in name). */}
              <button type="button" className={styles.tileButton} onClick={() => setEdit({ open: true, item: i })}>
                <span className="visually-hidden">Edit</span>{' '}
                <ClothingPhoto item={i} />
                <span className={styles.tileText}>
                  <span className="t-small t-strong">{itemName(i)}</span>
                  <span className="t-caption t-secondary">{wornLabel(i, today)}</span>
                  {i.needsReview ? <span><Badge tone="attention">Check tags</Badge></span> : null}
                </span>
              </button>
            </li>
          ))}
        </ul>
        <LoadMore {...loadMoreProps(query)} />
        </>
      )}
      <Fab label="Add clothing" onClick={openNew} />
      <AddClothesSheet open={adding} onOpenChange={setAdding} />
      {edit.item ? <ClothingFormSheet open={edit.open} item={edit.item} onOpenChange={(open) => setEdit((s) => ({ ...s, open }))} /> : null}
    </div>
  );
}
