import { useState } from 'react';
import type { ClothingCategory, ClothingItem, TripDay } from '@/api/contract';
import { Button, ChipGroup, ChipRow, ErrorState, FilterChip, InputChip, LoadingState, LoadMore, Sheet, SkeletonCards } from '@/design-system';
import { errorMessage } from '@/lib/errors/messages';
import { formatLongDate } from '@/lib/format/dates';
import { CLOTHING_CATEGORY_LABELS } from '@/lib/format/labels';
import { loadMoreProps } from '@/lib/hooks/usePagedList';
import { useClothes } from '../api/queries';
import { ClothingPhoto } from './ClothingPhoto';
import { itemName } from './itemName';
import { MAX_ACCESSORIES, togglePiece } from './outfitPieces';
import styles from './wardrobe.module.css';

interface ChangePiecesSheetProps {
  day: TripDay;
  loading: boolean;
  onClose: () => void;
  /** An empty list goes back to HOMI's suggestion. */
  onSave: (clothingItemIds: string[]) => void;
}

/** Swaps, adds or takes off single pieces of one day's outfit (S35). */
export function ChangePiecesSheet({ day, loading, onClose, onSave }: ChangePiecesSheetProps) {
  const original = day.outfit?.items ?? [];
  const [pieces, setPieces] = useState<ClothingItem[]>(original);
  const [category, setCategory] = useState<ClothingCategory>(original[0]?.category ?? 'TOP');
  const [message, setMessage] = useState<string>();
  const clothes = useClothes({ category: [category] });
  const isWorn = (item: ClothingItem) => pieces.some((i) => i.id === item.id);

  const toggle = (item: ClothingItem) => {
    const next = togglePiece(pieces, item);
    setMessage(next ? undefined : `An outfit can have up to ${MAX_ACCESSORIES} accessories. Take one off first.`);
    if (next) setPieces(next);
  };

  return (
    <Sheet
      open
      onOpenChange={(open) => (open ? undefined : onClose())}
      title="Change pieces"
      description={`Choose what to carry for ${formatLongDate(day.date)}.`}
      dirty={pieces.length !== original.length || pieces.some((i) => !original.some((o) => o.id === i.id))}
      onSubmit={(e) => {
        e.preventDefault();
        if (!pieces.length) return setMessage('Pick at least one piece.');
        onSave(pieces.map((i) => i.id));
      }}
      footer={
        <div className={styles.outfitActions}>
          <Button type="submit" variant="primary" write loading={loading}>
            Use these pieces
          </Button>
          {day.chosen ? (
            <Button variant="ghost" write disabled={loading} onClick={() => onSave([])}>
              Use HOMI's suggestion
            </Button>
          ) : null}
        </div>
      }
    >
      <div className={styles.form}>
        <div>
          <p className="t-label" style={{ margin: '0 0 var(--space-2)' }}>
            In this outfit
          </p>
          {pieces.length ? (
            <ChipGroup label="In this outfit">
              {pieces.map((i) => (
                <InputChip key={i.id} label={itemName(i)} onRemove={() => toggle(i)} />
              ))}
            </ChipGroup>
          ) : (
            <p className="t-small t-secondary" style={{ margin: 0 }}>
              Nothing yet. Pick pieces below.
            </p>
          )}
          <p className="t-small t-attention" role="status" style={{ margin: 0 }}>
            {message}
          </p>
        </div>
        <ChipRow label="Kind of clothing">
          {(Object.keys(CLOTHING_CATEGORY_LABELS) as ClothingCategory[]).map((c) => (
            <FilterChip key={c} label={CLOTHING_CATEGORY_LABELS[c]} selected={c === category} onToggle={() => setCategory(c)} />
          ))}
        </ChipRow>
        {clothes.isPending || clothes.isPlaceholderData ? (
          <LoadingState>
            <SkeletonCards count={3} imageRatio="1 / 1" />
          </LoadingState>
        ) : !clothes.data ? (
          <ErrorState title="Couldn't load your clothes" reason={errorMessage(clothes.error)} onRetry={() => void clothes.refetch()} />
        ) : clothes.data.items.length ? (
          <>
            <ul className={styles.choices} aria-label={CLOTHING_CATEGORY_LABELS[category]}>
              {clothes.data.items.map((i) => (
                <li key={i.id}>
                  <button type="button" className={styles.tileButton} aria-pressed={isWorn(i)} onClick={() => toggle(i)}>
                    <ClothingPhoto item={i} />
                    <span className="t-small">{itemName(i)}</span>
                  </button>
                </li>
              ))}
            </ul>
            <LoadMore {...loadMoreProps(clothes)} />
          </>
        ) : (
          <p className="t-small t-secondary" style={{ margin: 0 }}>
            You have none of these in your wardrobe yet.
          </p>
        )}
      </div>
    </Sheet>
  );
}
