import type { MealPlan, RecipeExtra, SpiceLevel } from '@/api/contract';
import { RECIPE_EXTRA_LABELS, SPICE_LEVEL_LABELS } from '@/lib/format/labels';
import type { RecipeChoices } from './api/queries';

/** The most extras one meal can have (API.md §8.7). */
export const MAX_EXTRAS = 6;
export const MAX_SERVINGS = 20;

/** The choices in a recipe page's address (`?servings=3&spice=HOT&extras=PANEER,SPINACH`). Unknown values are ignored. */
export function readChoices(params: URLSearchParams): RecipeChoices {
  const servings = Number(params.get('servings'));
  const spice = params.get('spice') ?? '';
  const extras = (params.get('extras') ?? '').split(',').filter((e): e is RecipeExtra => Object.hasOwn(RECIPE_EXTRA_LABELS, e));
  return {
    servings: Number.isInteger(servings) && servings >= 1 && servings <= MAX_SERVINGS ? servings : undefined,
    spiceLevel: Object.hasOwn(SPICE_LEVEL_LABELS, spice) && spice !== 'REGULAR' ? (spice as SpiceLevel) : undefined,
    extras: extras.length ? Array.from(new Set(extras)).slice(0, MAX_EXTRAS) : undefined,
  };
}

export function writeChoices(params: URLSearchParams, { servings, spiceLevel, extras }: RecipeChoices): URLSearchParams {
  const next = new URLSearchParams(params);
  const put = (key: string, value: string | undefined) => (value ? next.set(key, value) : next.delete(key));
  put('servings', servings?.toString());
  put('spice', spiceLevel === 'REGULAR' ? undefined : spiceLevel);
  put('extras', extras?.join(','));
  return next;
}

/** Opens a recipe the way a planned meal will be cooked. */
export function choicesQuery(meal: Pick<MealPlan, 'servings' | 'spiceLevel' | 'extras'>): string {
  return `?${writeChoices(new URLSearchParams(), meal).toString()}`;
}

/** ["Extra hot", "With paneer, spinach"]; empty when the recipe is cooked as written. */
export function describeChoices({ spiceLevel, extras }: Pick<RecipeChoices, 'spiceLevel' | 'extras'>): string[] {
  const out: string[] = [];
  if (spiceLevel && spiceLevel !== 'REGULAR') out.push(SPICE_LEVEL_LABELS[spiceLevel]);
  if (extras?.length) out.push(`With ${extras.map((e) => RECIPE_EXTRA_LABELS[e].toLowerCase()).join(', ')}`);
  return out;
}
