import type { Nutrition, NutritionBenefit, RecipeExtra, RecipeExtraOption, SpiceLevel } from '@/api/contract';

/**
 * Stand-in for the API's nutrition data (ADR 0034). Values are for one gram or millilitre, or one piece or packet:
 * kcal, protein, carbs, fat, fibre (g), iron, calcium, vitamin C (mg). Only what the sample recipes use.
 */
const PER_100G: Record<string, number[]> = {
  spinach: [23, 2.9, 3.6, 0.4, 2.2, 2.7, 99, 28],
  'spring-onion': [32, 1.8, 7.3, 0.2, 2.6, 1.5, 72, 19],
  carrot: [41, 0.9, 10, 0.2, 2.8, 0.3, 33, 6],
  'green-chilli': [40, 2, 9.5, 0.2, 1.5, 1.2, 18, 242],
  ginger: [80, 1.8, 18, 0.8, 2, 0.6, 16, 5],
  garlic: [149, 6.4, 33, 0.5, 2.1, 1.7, 181, 31],
  coriander: [23, 2.1, 3.7, 0.5, 2.8, 1.8, 67, 27],
  peas: [81, 5.4, 14, 0.4, 5.7, 1.5, 25, 40],
  mushroom: [22, 3.1, 3.3, 0.3, 1, 0.5, 3, 2],
  paneer: [300, 19, 4, 23, 0, 0.2, 480, 0],
  curd: [61, 3.5, 4.7, 3.3, 0, 0.1, 121, 1],
  butter: [717, 0.9, 0.1, 81, 0, 0, 24, 0],
  cheese: [350, 22, 3, 28, 0, 0.5, 700, 0],
  ghee: [820, 0, 0, 91, 0, 0, 0, 0],
  cream: [240, 2.5, 4, 24, 0, 0, 80, 0],
  rice: [360, 7, 79, 0.6, 1.3, 0.8, 10, 0],
  atta: [340, 12, 72, 2, 11, 3.9, 34, 0],
  'toor-dal': [343, 22, 63, 1.5, 15, 5.2, 130, 0],
  'moong-dal': [347, 24, 59, 1.2, 8, 3.9, 75, 0],
  rajma: [333, 24, 60, 0.8, 25, 6.7, 83, 4],
  poha: [346, 6.6, 77, 1.2, 2, 5, 20, 0],
  rava: [360, 12, 73, 1, 3.9, 1.2, 17, 0],
  pasta: [371, 13, 75, 1.5, 3.2, 1.3, 21, 0],
  oats: [389, 17, 66, 7, 10, 4.7, 54, 0],
  oil: [810, 0, 0, 92, 0, 0, 0, 0],
  'soy-sauce': [53, 8, 5, 0.6, 0.8, 1.5, 33, 0],
  ketchup: [101, 1, 27, 0.1, 0.3, 0.4, 15, 4],
  sugar: [387, 0, 100, 0, 0, 0, 1, 0],
  chicken: [190, 20, 0, 12, 0, 1, 11, 0],
  fish: [105, 20, 0, 2.5, 0, 0.8, 30, 0],
};
const PER_PIECE: Record<string, number[]> = {
  onion: [44, 1.2, 10, 0.1, 1.9, 0.2, 25, 8],
  tomato: [18, 0.9, 3.9, 0.2, 1.2, 0.3, 10, 14],
  potato: [115, 3, 26, 0.1, 3.2, 1.2, 18, 29],
  capsicum: [24, 1, 5.5, 0.2, 2, 0.4, 12, 95],
  cauliflower: [145, 11, 29, 1.6, 12, 2.4, 127, 280],
  lemon: [17, 0.6, 5.4, 0.2, 1.6, 0.3, 15, 31],
  banana: [105, 1.3, 27, 0.4, 3.1, 0.3, 6, 10],
  apple: [95, 0.5, 25, 0.3, 4.4, 0.2, 11, 8],
  eggs: [72, 6.3, 0.4, 4.8, 0, 0.9, 28, 0],
  milk: [310, 16, 24, 17, 0, 0.2, 600, 0],
  noodles: [330, 9, 65, 3, 3, 1.5, 20, 0],
  bread: [1060, 36, 196, 13, 11, 14, 600, 0],
};

const BENEFITS: [NutritionBenefit, (n: Nutrition) => boolean][] = [
  ['HIGH_PROTEIN', (n) => n.proteinG >= 20],
  ['HIGH_FIBRE', (n) => n.fibreG >= 5.6],
  ['IRON_RICH', (n) => n.ironMg >= 3.6],
  ['CALCIUM_RICH', (n) => n.calciumMg >= 260],
  ['VITAMIN_C_RICH', (n) => n.vitaminCMg >= 27],
  ['LOW_CARB', (n) => n.carbsG <= 15],
  ['LOW_FAT', (n) => n.fatG <= 5],
  ['LIGHT', (n) => n.calories <= 300],
];

/** Spices and other small amounts without data count as nothing. */
export function nutritionFor(lines: { ingredientId: string; quantity: number }[], servings: number): Nutrition {
  const total = Array.from({ length: 8 }, () => 0);
  for (const { ingredientId, quantity } of lines) {
    const key = ingredientId.replace(/^ing-/, '');
    const values = PER_PIECE[key] ?? PER_100G[key]?.map((v) => v / 100) ?? [];
    values.forEach((v, i) => (total[i] += (v * quantity) / servings));
  }
  const [calories, proteinG, carbsG, fatG, fibreG, ironMg] = total.map((v, i) => (i === 0 ? Math.round(v) : Math.round(v * 10) / 10));
  const nutrition: Nutrition = { calories, proteinG, carbsG, fatG, fibreG, ironMg, calciumMg: Math.round(total[6]), vitaminCMg: Math.round(total[7]), benefits: [], isComplete: true };
  return { ...nutrition, benefits: BENEFITS.filter(([, test]) => test(nutrition)).map(([b]) => b) };
}

/** The extras whose ingredient is in the sample catalogue. */
export const EXTRAS: (Pick<RecipeExtraOption, 'extra' | 'kind' | 'diet' | 'amountPerServing'> & { ingredientId: string })[] = [
  { extra: 'PANEER', kind: 'PROTEIN', diet: 'VEGETARIAN', amountPerServing: 50, ingredientId: 'ing-paneer' },
  { extra: 'EGGS', kind: 'PROTEIN', diet: 'EGGETARIAN', amountPerServing: 1, ingredientId: 'ing-eggs' },
  { extra: 'CHICKEN_BREAST', kind: 'PROTEIN', diet: 'NON_VEGETARIAN', amountPerServing: 75, ingredientId: 'ing-chicken' },
  { extra: 'SPINACH', kind: 'VEGETABLE', diet: 'VEGAN', amountPerServing: 40, ingredientId: 'ing-spinach' },
  { extra: 'MUSHROOM', kind: 'VEGETABLE', diet: 'VEGAN', amountPerServing: 50, ingredientId: 'ing-mushroom' },
  { extra: 'CARROT', kind: 'VEGETABLE', diet: 'VEGAN', amountPerServing: 40, ingredientId: 'ing-carrot' },
  { extra: 'GREEN_PEAS', kind: 'VEGETABLE', diet: 'VEGAN', amountPerServing: 40, ingredientId: 'ing-peas' },
];

export const SPICE: Record<SpiceLevel, { factor: number; addedPerServing: number }> = {
  MILD: { factor: 0.5, addedPerServing: 0 },
  REGULAR: { factor: 1, addedPerServing: 0 },
  HOT: { factor: 1.5, addedPerServing: 1 },
  EXTRA_HOT: { factor: 2, addedPerServing: 2 },
};
export const CHILLI_IDS = ['ing-green-chilli', 'ing-chilli-powder'];

export interface Choices {
  servings: number;
  spiceLevel: SpiceLevel;
  extras: RecipeExtra[];
}
