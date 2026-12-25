import type { ClothingItem, OutfitExtra } from '@/api/contract';
import { Badge, ChipGroup, FilterChip } from '@/design-system';
import { CLOTHING_TYPE_LABELS } from '@/lib/format/labels';
import { itemName } from './itemName';
import { extraKey } from './useOutfitExtras';
import styles from './wardrobe.module.css';

function kindLabel({ clothingType }: OutfitExtra): string {
  if (!clothingType) return 'Other layers';
  return clothingType === 'OTHER_ACCESSORY' ? 'Other accessories' : CLOTHING_TYPE_LABELS[clothingType];
}

interface ExtrasProps {
  title: string;
  extras: OutfitExtra[];
  isChosen: (item: ClothingItem) => boolean;
  onToggle: (item: ClothingItem) => void;
}

/** Layers or accessories for one outfit: what the user owns can be added, the rest are ideas (DESIGN S26). */
export function OutfitExtras({ title, extras, isChosen, onToggle }: ExtrasProps) {
  if (!extras.length) return null;
  const isUpFront = (e: OutfitExtra) => e.items.length > 0 || e.fit === 'RECOMMENDED';
  const more = extras.filter((e) => !isUpFront(e));
  const row = (extra: OutfitExtra) => {
    const label = kindLabel(extra);
    return (
      <li key={extraKey(extra)}>
        <span className={styles.extraHead}>
          <span className="t-label">{label}</span>
          {extra.fit === 'RECOMMENDED' ? <Badge tone="success">Recommended</Badge> : null}
        </span>
        <span className="t-small t-secondary">{extra.reason}</span>
        {extra.items.length ? (
          <ChipGroup label={`Add ${label.toLowerCase()}`}>
            {extra.items.map((i) => (
              <FilterChip key={i.id} label={itemName(i)} selected={isChosen(i)} onToggle={() => onToggle(i)} />
            ))}
          </ChipGroup>
        ) : (
          <span className="t-small">Idea: {extra.idea}</span>
        )}
      </li>
    );
  };
  return (
    <div>
      <h4 className="t-strong" style={{ margin: 0 }}>
        {title}
      </h4>
      <ul className={styles.extras}>{extras.filter(isUpFront).map(row)}</ul>
      {more.length ? (
        <details className={styles.why}>
          <summary className="t-small">
            {more.length} more {more.length === 1 ? 'idea' : 'ideas'}
          </summary>
          <ul className={styles.extras}>{more.map(row)}</ul>
        </details>
      ) : null}
    </div>
  );
}
