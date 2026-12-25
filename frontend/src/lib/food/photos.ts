import { INGREDIENT_PHOTOS, RECIPE_PHOTOS } from './photoManifest';

/**
 * Photos shipped with the app for common ingredients and dishes (ADR 0033), found by name so custom items and AI
 * ideas get one too. They are files in `public/food`; credits are in `public/food/credits.html`.
 */
const ingredientSlugs = new Set<string>(INGREDIENT_PHOTOS);
const recipeSlugs = new Set<string>(RECIPE_PHOTOS);

/** Other names people type for an ingredient that has a photo. */
const SAME_AS: Record<string, string> = {
  aubergine: 'brinjal',
  eggplant: 'brinjal',
  bell_pepper: 'capsicum',
  green_bell_pepper: 'capsicum',
  cilantro: 'coriander_leaves',
  coriander: 'coriander_leaves',
  mint: 'mint_leaves',
  basil: 'basil_leaves',
  curry_leaf: 'curry_leaves',
  lady_finger: 'okra',
  bhindi: 'okra',
  courgette: 'zucchini',
  scallion: 'spring_onion',
  corn: 'sweet_corn',
  chilli: 'green_chilli',
  yogurt: 'curd',
  yoghurt: 'curd',
  egg: 'eggs',
  maida: 'all_purpose_flour',
  atta: 'wheat_flour',
  besan: 'gram_flour',
  rava: 'semolina',
  suji: 'semolina',
  chickpea: 'chickpeas',
  garbanzo_bean: 'chickpeas',
  kidney_bean: 'rajma',
  shrimp: 'prawns',
  prawn: 'prawns',
  bread: 'white_bread',
  oil: 'cooking_oil',
  vegetable_oil: 'cooking_oil',
  ketchup: 'tomato_ketchup',
  pasta: 'penne_pasta',
  noodles: 'instant_noodles',
  peas: 'green_peas',
};

/** Dishes whose photo has a longer name. */
const DISH_SAME_AS: Record<string, string> = {
  fried_rice: 'veg_fried_rice',
  arrabbiata: 'penne_arrabbiata',
};

export function foodSlug(name: string): string {
  return name
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/\(.*?\)/g, ' ')
    .replace(/&/g, ' and ')
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '');
}

/** "tomatoes" → "tomato", "carrots" → "carrot", "berries" → "berry". */
function singulars(slug: string): string[] {
  const out = [slug];
  if (slug.endsWith('ies')) out.push(`${slug.slice(0, -3)}y`);
  if (slug.endsWith('es')) out.push(slug.slice(0, -2));
  if (slug.endsWith('s')) out.push(slug.slice(0, -1));
  return out;
}

export function ingredientPhoto(name: string): string | null {
  for (const slug of singulars(foodSlug(name))) {
    const found = ingredientSlugs.has(slug) ? slug : SAME_AS[slug];
    if (found && ingredientSlugs.has(found)) return `/food/ingredients/${found}.webp`;
  }
  return null;
}

/** The dish itself, or the longest dish name inside the title: "Mum's chicken biryani" shows chicken biryani. */
export function recipePhoto(name: string): string | null {
  const slug = foodSlug(name);
  if (recipeSlugs.has(slug)) return `/food/recipes/${slug}.webp`;
  const inside = [...RECIPE_PHOTOS, ...Object.keys(DISH_SAME_AS)].filter((s) => `_${slug}_`.includes(`_${s}_`)).sort((a, b) => b.length - a.length)[0];
  return inside ? `/food/recipes/${DISH_SAME_AS[inside] ?? inside}.webp` : null;
}
