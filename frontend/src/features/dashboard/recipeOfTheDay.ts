import type { LocalDate, MealPlan, RecipeCard } from '@/api/contract';
import { daysBetween } from '@/lib/format/dates';

/** How many of the best matches take turns, so the pick changes each day but always suits the pantry. */
const ROTATION = 5;
const EPOCH = '1970-01-01';

/** Today's next planned meal that still has its recipe. */
export function plannedMeal(plans: MealPlan[]): (MealPlan & { recipeId: string }) | null {
  const planned = plans.filter((p): p is MealPlan & { recipeId: string } => p.status === 'PLANNED' && p.recipeId !== null);
  return planned.sort((a, b) => a.plannedTime.localeCompare(b.plannedTime))[0] ?? null;
}

/** A lunch or dinner the pantry can make, else the closest match. The same one all day; `recipes` come best first. */
export function pickRecipe(recipes: RecipeCard[], today: LocalDate): RecipeCard | null {
  const meals = recipes.filter((r) => r.mealTypes.includes('LUNCH') || r.mealTypes.includes('DINNER'));
  const pool = meals.length ? meals : recipes;
  const ready = pool.filter((r) => !r.missingEssential.length).slice(0, ROTATION);
  if (!ready.length) return pool[0] ?? null;
  return ready[daysBetween(EPOCH, today) % ready.length];
}
