import { useState } from 'react';
import type { ClothingItem, OutfitExtra, OutfitOption } from '@/api/contract';

/** As the server allows (`OutfitEngine`): one layer, and up to 3 accessories of different kinds. */
export const MAX_ACCESSORIES = 3;

const isExtra = (item: ClothingItem) => item.category === 'OUTERWEAR' || item.category === 'ACCESSORY';
const kindOf = (item: ClothingItem) => (item.category === 'OUTERWEAR' ? 'OUTERWEAR' : (item.clothingType ?? 'OTHER_ACCESSORY'));

/** The outfit with the layers and accessories the user has added or taken off. */
export function useOutfitExtras(option: OutfitOption) {
  const [added, setAdded] = useState<ClothingItem[]>(() => option.items.filter(isExtra));
  const [isFull, setFull] = useState(false);
  const items = [...option.items.filter((i) => !isExtra(i)), ...added];

  const toggle = (item: ClothingItem) => {
    const without = added.filter((i) => i.id !== item.id);
    if (without.length < added.length) {
      setFull(false);
      return setAdded(without);
    }
    // A second layer, or another of the same kind, takes the place of the first.
    const next = [...added.filter((i) => kindOf(i) !== kindOf(item)), item];
    const tooMany = next.filter((i) => i.category === 'ACCESSORY').length > MAX_ACCESSORIES;
    setFull(tooMany);
    if (!tooMany) setAdded(next);
  };

  return {
    items,
    toggle,
    isFull,
    isChosen: (item: ClothingItem) => added.some((i) => i.id === item.id),
    isChanged: items.length !== option.items.length || items.some((i) => !option.items.some((o) => o.id === i.id)),
  };
}

export const extraKey = (extra: OutfitExtra) => `${extra.category}-${extra.clothingType ?? 'ANY'}`;
