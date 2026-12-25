import { useState } from 'react';
import type { ClothingItem, OutfitExtra, OutfitOption } from '@/api/contract';
import { togglePiece } from './outfitPieces';

const isExtra = (item: ClothingItem) => item.category === 'OUTERWEAR' || item.category === 'ACCESSORY';

/** The outfit with the layers and accessories the user has added or taken off. */
export function useOutfitExtras(option: OutfitOption) {
  const [added, setAdded] = useState<ClothingItem[]>(() => option.items.filter(isExtra));
  const [isFull, setFull] = useState(false);
  const items = [...option.items.filter((i) => !isExtra(i)), ...added];

  const toggle = (item: ClothingItem) => {
    const next = togglePiece(added, item);
    setFull(next === null);
    if (next) setAdded(next);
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
