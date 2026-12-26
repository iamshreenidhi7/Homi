/**
 * First element of every TanStack Query key, one per module. Features build their keys on these
 * (`api/queryKeys.ts`), and shared code invalidates by root after linked changes (ARCHITECTURE §5.3).
 */
export const QUERY_ROOTS = {
  me: 'me',
  household: 'household',
  tasks: 'tasks',
  chores: 'chores',
  pantry: 'pantry',
  ingredients: 'ingredients',
  recipes: 'recipes',
  /** Apart from `recipes`, so changes to recipes never ask the AI provider again. */
  recipeIdeas: 'recipe-ideas',
  mealPlans: 'meal-plans',
  shopping: 'shopping',
  wardrobe: 'wardrobe',
  outfits: 'outfits',
  devices: 'devices',
  whatsNext: 'whats-next',
  briefing: 'briefing',
  notifications: 'notifications',
  settings: 'settings',
  voice: 'voice',
} as const;

/** Which caches a linked change in a module affects. */
export const MODULE_ROOTS: Record<string, string[]> = {
  TASKS: [QUERY_ROOTS.tasks, QUERY_ROOTS.whatsNext, QUERY_ROOTS.briefing],
  PANTRY: [QUERY_ROOTS.pantry, QUERY_ROOTS.recipes, QUERY_ROOTS.whatsNext, QUERY_ROOTS.briefing],
  RECIPES: [QUERY_ROOTS.recipes, QUERY_ROOTS.mealPlans],
  SHOPPING: [QUERY_ROOTS.shopping, QUERY_ROOTS.whatsNext],
  WARDROBE: [QUERY_ROOTS.wardrobe, QUERY_ROOTS.outfits],
};
