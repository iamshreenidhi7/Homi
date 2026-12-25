import type { ClothingCategory, ClothingType } from '@/api/contract';

/** The kinds within each category, as shown in the picker and filters (ADR 0032). The others need none. */
export const TYPE_GROUPS: Partial<Record<ClothingCategory, { label: string; types: ClothingType[] }[]>> = {
  TOP: [{ label: 'Tops', types: ['CASUAL_TEE', 'CROP_TOP', 'FITTED_TOP', 'SHORT_KURTI', 'LONG_KURTI', 'KURTA', 'HOODIE', 'OTHER_TOP'] }],
  OUTERWEAR: [{ label: 'Outerwear', types: ['JACKET', 'BLAZER', 'PULLOVER', 'SWEATER_HOODIE', 'COAT'] }],
  ACCESSORY: [
    { label: 'Jewellery', types: ['EARRINGS', 'BRACELET', 'RING', 'NECKLACE', 'OTHER_JEWELLERY'] },
    { label: 'Other accessories', types: ['BAG', 'SCARF', 'CAP', 'GLOVES', 'OTHER_ACCESSORY'] },
  ],
};

export const typesOf = (category: ClothingCategory): ClothingType[] => (TYPE_GROUPS[category] ?? []).flatMap((g) => g.types);
