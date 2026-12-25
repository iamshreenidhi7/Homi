import type { ClothingItem } from '@/api/contract';

/** As the server allows (`OutfitEngine`): up to 3 accessories of different kinds, and one of everything else. */
export const MAX_ACCESSORIES = 3;

const isOnePiece = (i: ClothingItem) => i.category === 'DRESS' || i.category === 'KURTA_SET';
const isSeparate = (i: ClothingItem) => i.category === 'TOP' || i.category === 'BOTTOM';
const kindOf = (i: ClothingItem) => (i.category === 'ACCESSORY' ? (i.clothingType ?? 'OTHER_ACCESSORY') : i.category);

/** Two pieces for the same place: two tops, two bags, or a dress and jeans. */
const isInstead = (a: ClothingItem, b: ClothingItem) => kindOf(a) === kindOf(b) || (isOnePiece(a) && (isOnePiece(b) || isSeparate(b))) || (isOnePiece(b) && isSeparate(a));

/** Takes the piece off, or puts it on in place of what it replaces. Null when there are too many accessories. */
export function togglePiece(pieces: ClothingItem[], piece: ClothingItem): ClothingItem[] | null {
  if (pieces.some((i) => i.id === piece.id)) return pieces.filter((i) => i.id !== piece.id);
  const next = [...pieces.filter((i) => !isInstead(i, piece)), piece];
  return next.filter((i) => i.category === 'ACCESSORY').length > MAX_ACCESSORIES ? null : next;
}
