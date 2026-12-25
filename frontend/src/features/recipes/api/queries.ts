import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ActionResult, ApiWarning, DeductionPreview, Ingredient, LocalDate, MealPlan, MealType, Page, Quantity, Recipe, RecipeCard, RecipeExtra, RecipeIdea, RecipeIdeas, RecipeIdeasRequest, RecipeWrite, SpiceLevel, Unit } from '@/api/contract';
import { api } from '@/lib/apiClient';
import { isApiError } from '@/lib/errors/ApiError';
import { mapPaged, nextPage, usePagedList, type PagedData } from '@/lib/hooks/usePagedList';
import { QUERY_ROOTS } from '@/lib/queryRoots';

export interface RecipeFilters {
  mealType?: string;
  diet?: string;
  cuisine?: string[];
  maxPrepMinutes?: number;
  difficulty?: string[];
  favouritesOnly?: boolean;
  usesIngredientId?: string;
  q?: string;
  /** Only recipes whose essential ingredients are all in the pantry (FR-COOK-10). */
  availableOnly?: boolean;
  highProtein?: boolean;
}

/** How the household wants a recipe cooked (FR-COOK-13). Anything left out is as the recipe is written. */
export interface RecipeChoices {
  servings?: number;
  spiceLevel?: SpiceLevel;
  extras?: RecipeExtra[];
}

export const recipeKeys = {
  all: [QUERY_ROOTS.recipes] as const,
  own: () => [QUERY_ROOTS.recipes, 'own'] as const,
  list: (f: RecipeFilters) => [QUERY_ROOTS.recipes, 'list', f] as const,
  detail: (id: string, choices: RecipeChoices = {}) => [QUERY_ROOTS.recipes, 'detail', id, choices] as const,
};

export const mealPlanKeys = {
  all: [QUERY_ROOTS.mealPlans] as const,
  range: (from: LocalDate, to: LocalDate) => [QUERY_ROOTS.mealPlans, 'range', from, to] as const,
  preview: (id: string) => [QUERY_ROOTS.mealPlans, 'preview', id] as const,
};

export function useRecipes(filters: RecipeFilters) {
  return usePagedList<RecipeCard>(recipeKeys.list(filters), '/recipes', { ...filters });
}

export function useRecipe(id: string, choices: RecipeChoices = {}) {
  return useQuery({
    queryKey: recipeKeys.detail(id, choices),
    queryFn: () => api.get<Recipe>(`/recipes/${id}`, { ...choices }),
    placeholderData: keepPreviousData,
    enabled: Boolean(id),
  });
}

export function useFavourite() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, favourite }: { id: string; favourite: boolean }) =>
      favourite ? api.put<void>(`/recipes/${id}/favourite`) : api.delete<void>(`/recipes/${id}/favourite`),
    onMutate: async ({ id, favourite }) => {
      await qc.cancelQueries({ queryKey: recipeKeys.all });
      const snapshots = qc.getQueriesData<Recipe | PagedData<RecipeCard>>({ queryKey: recipeKeys.all });
      snapshots.forEach(([key, data]) => {
        if (!data) return;
        if ('pages' in data) qc.setQueryData(key, mapPaged(data, (r) => (r.id === id ? { ...r, isFavourite: favourite } : r)));
        else if (data.id === id) qc.setQueryData(key, { ...data, isFavourite: favourite });
      });
      return { snapshots };
    },
    onError: (_e, _v, ctx) => ctx?.snapshots.forEach(([key, data]) => qc.setQueryData(key, data)),
    onSettled: () => qc.invalidateQueries({ queryKey: recipeKeys.all }),
  });
}

function useInvalidateMeals() {
  const qc = useQueryClient();
  return () =>
    [QUERY_ROOTS.mealPlans, QUERY_ROOTS.recipes, QUERY_ROOTS.tasks, QUERY_ROOTS.shopping, QUERY_ROOTS.pantry, QUERY_ROOTS.whatsNext, QUERY_ROOTS.briefing].forEach(
      (root) => void qc.invalidateQueries({ queryKey: [root] }),
    );
}

/** Cook this (J2): one call creates the meal plan, shopping additions and cooking task. */
export function useCookRecipe() {
  const invalidate = useInvalidateMeals();
  return useMutation({
    onSuccess: invalidate,
    mutationFn: ({ id, key, ...body }: { id: string; key: string; plannedDate: LocalDate; plannedTime: string; servings: number; spiceLevel?: SpiceLevel; extras?: RecipeExtra[] }) =>
      api.post<ActionResult<MealPlan>>(`/recipes/${id}/cook`, body, { idempotencyKey: key }),
  });
}

export function useCreateRecipe() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: RecipeWrite) => api.post<Recipe>('/recipes', body),
    onSuccess: () => qc.invalidateQueries({ queryKey: recipeKeys.all }),
  });
}

/** Names of the household's own recipes. Whether there are any decides if HOMI suggests new ones unasked. */
export function useOwnRecipeNames() {
  return useQuery({
    queryKey: recipeKeys.own(),
    queryFn: async () => {
      const names: string[] = [];
      for (let page: number | undefined = 0; page !== undefined; ) {
        const result: Page<RecipeCard> = await api.get<Page<RecipeCard>>('/recipes', { page, size: 100 });
        names.push(...result.items.filter((r) => r.isCustom).map((r) => r.name));
        page = nextPage(result);
      }
      return names;
    },
  });
}

export interface IdeaSearch {
  mealType: MealType;
  wish: string;
}
interface ShownIdeas extends IdeaSearch {
  ideas: RecipeIdea[];
}
const IDEAS_KEY = [QUERY_ROOTS.recipeIdeas] as const;

/** The ideas on screen. Kept until the user leaves the app, and only ever changed by {@link useAskForIdeas}. */
export function useShownIdeas(): ShownIdeas | undefined {
  return useQuery<ShownIdeas>({ queryKey: IDEAS_KEY, enabled: false, staleTime: Infinity, gcTime: Infinity }).data;
}

/** `POST /recipes/ideas` (ADR 0032). Asking again for the same thing adds different ideas. Limited to 20 a day. */
export function useAskForIdeas() {
  const qc = useQueryClient();
  const earlier = (s: IdeaSearch) => {
    const shown = qc.getQueryData<ShownIdeas>(IDEAS_KEY);
    return shown && shown.mealType === s.mealType && shown.wish === s.wish ? shown.ideas : [];
  };
  return useMutation({
    mutationKey: IDEAS_KEY,
    mutationFn: ({ mealType, wish }: IdeaSearch) => {
      const body: RecipeIdeasRequest = { mealType, wish: wish || null, exclude: earlier({ mealType, wish }).slice(-40).map((i) => i.name) };
      return api.post<RecipeIdeas>('/recipes/ideas', body);
    },
    onSuccess: (data, search) => {
      qc.setQueryData<ShownIdeas>(IDEAS_KEY, { ...search, ideas: [...earlier(search), ...data.ideas] });
    },
  });
}

const BASE_UNIT: Partial<Record<Unit, Unit>> = { KG: 'G', L: 'ML', DOZEN: 'PCS' };

/** Saves an idea as one of the household's recipes, first adding ingredients the catalogue doesn't have. */
export function useSaveIdea() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (idea: RecipeIdea) => {
      const ingredients: RecipeWrite['ingredients'] = [];
      for (const line of idea.ingredients) {
        const ingredient = line.ingredient ?? (await createIngredient(line.name, BASE_UNIT[line.unit] ?? line.unit));
        ingredients.push({ ingredientId: ingredient.id, quantity: line.quantity, unit: line.unit, isEssential: line.isEssential });
      }
      const { name, description, cuisine, diet, mealTypes, prepMinutes, difficulty, servings, steps } = idea;
      return api.post<Recipe>('/recipes', { name, description, cuisine, diet, mealTypes, prepMinutes, difficulty, servings, steps, ingredients } satisfies RecipeWrite);
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: recipeKeys.all }),
  });
}

async function createIngredient(name: string, canonicalUnit: Unit): Promise<Ingredient> {
  try {
    return await api.post<Ingredient>('/ingredients', { name, category: 'OTHER', canonicalUnit });
  } catch (e) {
    // 409 DUPLICATE returns the existing ingredient in `current` (API.md §8.5), e.g. after a first try that failed halfway.
    if (isApiError(e) && e.code === 'DUPLICATE' && e.current && typeof e.current === 'object') return e.current as Ingredient;
    throw e;
  }
}

export function useUpdateRecipe() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, ...body }: RecipeWrite & { id: string; version: number }) => api.patch<Recipe>(`/recipes/${id}`, body),
    onSuccess: () => qc.invalidateQueries({ queryKey: recipeKeys.all }),
  });
}

/** The photo is uploaded after the recipe itself, so a failed upload never loses the recipe (API.md §8.7). */
export function useUploadRecipePhoto() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, file }: { id: string; file: File }) => {
      const form = new FormData();
      form.append('file', file);
      return api.put<Recipe & { warnings: ApiWarning[] }>(`/recipes/${id}/photo`, form);
    },
    onSettled: () => qc.invalidateQueries({ queryKey: recipeKeys.all }),
  });
}

export function useRemoveRecipePhoto() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => api.delete<Recipe>(`/recipes/${id}/photo`),
    onSettled: () => qc.invalidateQueries({ queryKey: recipeKeys.all }),
  });
}

/** Can also cancel the recipe's planned meals, with their cooking tasks and shopping items. */
export function useDeleteRecipe() {
  const invalidate = useInvalidateMeals();
  return useMutation({
    mutationFn: ({ id, cancelPlannedMeals }: { id: string; cancelPlannedMeals?: boolean }) => api.delete<void>(`/recipes/${id}`, { cancelPlannedMeals }),
    onSuccess: invalidate,
  });
}

export function useMealPlans(from: LocalDate, to: LocalDate) {
  return useQuery({ queryKey: mealPlanKeys.range(from, to), queryFn: () => api.get<MealPlan[]>('/meal-plans', { from, to }) });
}

export function useCancelMeal() {
  const invalidate = useInvalidateMeals();
  return useMutation({
    onSuccess: invalidate,
    mutationFn: ({ id, key }: { id: string; key: string }) => api.post<ActionResult<MealPlan>>(`/meal-plans/${id}/cancel`, undefined, { idempotencyKey: key }),
  });
}

export function useDeductionPreview(mealPlanId: string | null) {
  return useQuery({
    queryKey: mealPlanKeys.preview(mealPlanId ?? ''),
    queryFn: () => api.get<DeductionPreview>(`/meal-plans/${mealPlanId}/deduction-preview`),
    enabled: Boolean(mealPlanId),
    staleTime: 0,
  });
}

export function useConfirmCooked() {
  const invalidate = useInvalidateMeals();
  return useMutation({
    onSuccess: invalidate,
    mutationFn: ({ id, key, deductions }: { id: string; key: string; deductions: { ingredientId: string; quantity: Quantity }[] }) =>
      api.post<ActionResult<MealPlan>>(`/meal-plans/${id}/cook-confirmation`, { deductions }, { idempotencyKey: key }),
  });
}
