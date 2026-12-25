import { useEffect, useMemo } from 'react';
import { useSearchParams } from 'react-router-dom';
import { ChefHat, Heart, Plus } from 'lucide-react';
import type { Cuisine, Diet, Difficulty, MealType } from '@/api/contract';
import {
  Banner,
  Button,
  ChipRow,
  EmptyState,
  ErrorState,
  FilterChip,
  FilteredEmpty,
  LinkButton,
  LoadMore,
  LoadingState,
  SearchField,
  SegmentedControl,
  SkeletonCards,
  Toggle,
} from '@/design-system';
import { useNavigate } from 'react-router-dom';
import { page } from '@/app/layout/page';
import { KitchenHeader } from '@/features/kitchen';
import { useHousehold } from '@/features/household';
import { usePantryItems } from '@/features/pantry';
import { errorMessage } from '@/lib/errors/messages';
import { CUISINE_LABELS, DIET_LABELS, DIFFICULTY_LABELS, MEAL_TYPE_LABELS } from '@/lib/format/labels';
import { useDebouncedValue } from '@/lib/hooks/useDebouncedValue';
import { loadMoreProps } from '@/lib/hooks/usePagedList';
import { useSessionState } from '@/lib/hooks/useSessionState';
import { useRecipes, type RecipeFilters } from '../api/queries';
import { RecipeCardView } from '../components/RecipeCardView';
import { mealTypeForNow } from '../mealTime';
import styles from '../components/recipes.module.css';

interface Filters {
  mealType: MealType;
  diet: Diet | null;
  cuisines: Cuisine[];
  maxPrep: 15 | 30 | 60 | null;
  difficulties: Difficulty[];
  favourites: boolean;
  q: string;
  showAll: boolean;
  /** Household defaults applied once per session (DESIGN §15.5). */
  seeded: boolean;
}

const DEFAULTS: Filters = { mealType: mealTypeForNow(), diet: null, cuisines: [], maxPrep: null, difficulties: [], favourites: false, q: '', showAll: false, seeded: false };
const DIETS: Diet[] = ['VEGETARIAN', 'VEGAN', 'EGGETARIAN', 'NON_VEGETARIAN'];
const CUISINES: Cuisine[] = ['INDIAN', 'INDO_CHINESE', 'ITALIAN', 'MEXICAN', 'CONTINENTAL'];
const DIFFICULTIES: Difficulty[] = ['EASY', 'MEDIUM', 'HARD'];

/** S16 What's Cooking? (DESIGN §15.5, FR-COOK-03–05). */
export function RecipesPage() {
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const usesIngredientId = params.get('usesIngredientId') ?? undefined;
  const [f, setF] = useSessionState<Filters>('recipes.filters', DEFAULTS);
  const household = useHousehold();
  const pantry = usePantryItems({});

  useEffect(() => {
    if (f.seeded || !household.data) return;
    setF((prev) => ({ ...prev, seeded: true, diet: household.data.dietaryPreference, cuisines: household.data.preferredCuisines.filter((c) => c !== 'OTHER') }));
  }, [f.seeded, household.data, setF]);

  const q = useDebouncedValue(f.q.trim());
  const filters: RecipeFilters = {
    mealType: usesIngredientId ? undefined : f.mealType,
    diet: f.diet ?? undefined,
    cuisine: f.cuisines,
    maxPrepMinutes: f.maxPrep ?? undefined,
    difficulty: f.difficulties,
    favouritesOnly: f.favourites || undefined,
    usesIngredientId,
    q: q || undefined,
    showAll: f.showAll || undefined,
  };
  const recipes = useRecipes(filters);
  const usingIngredient = useMemo(() => pantry.data?.items.find((p) => p.ingredient.id === usesIngredientId)?.ingredient.name, [pantry.data, usesIngredientId]);

  const extraFilters = Boolean(f.cuisines.length || f.maxPrep || f.difficulties.length || f.favourites || f.q.trim());
  const clear = () => setF((prev) => ({ ...prev, cuisines: [], maxPrep: null, difficulties: [], favourites: false, q: '', diet: null }));
  const toggle = <T,>(list: T[], v: T) => (list.includes(v) ? list.filter((x) => x !== v) : [...list, v]);
  const pantryEmpty = pantry.isSuccess && pantry.data.totalItems === 0;
  const items = recipes.data?.items ?? [];
  const count = recipes.data?.totalItems ?? 0;

  return (
    <div className={page.container}>
      <KitchenHeader
        documentTitle="What's Cooking?"
        menuItems={[{ label: 'Find a new recipe', icon: ChefHat, onSelect: () => navigate('/kitchen/recipes/find') }, { label: 'Add recipe', icon: Plus, onSelect: () => navigate('/kitchen/recipes/new') }]}
      />

      {usesIngredientId ? (
        <Banner
          tone="info"
          onDismiss={() => {
            params.delete('usesIngredientId');
            setParams(params, { replace: true });
          }}
        >
          Showing recipes that use {usingIngredient ? usingIngredient.toLowerCase() : 'this item'}.
        </Banner>
      ) : null}

      <div className={styles.filters}>
        {!usesIngredientId ? (
          <SegmentedControl<MealType>
            label="Meal"
            hideLabel
            value={f.mealType}
            onChange={(mealType) => setF((p) => ({ ...p, mealType }))}
            options={(['BREAKFAST', 'LUNCH', 'DINNER', 'SNACK'] as MealType[]).map((m) => ({ value: m, label: MEAL_TYPE_LABELS[m] }))}
          />
        ) : null}
        <SearchField label="Search recipes" placeholder="Search recipes" value={f.q} onValueChange={(q) => setF((p) => ({ ...p, q }))} />
        <ChipRow label="Filter recipes" showClear={extraFilters || f.diet !== null} onClear={clear}>
          <FilterChip label="Favourites" leading={<Heart size={14} strokeWidth={1.75} aria-hidden />} selected={f.favourites} onToggle={() => setF((p) => ({ ...p, favourites: !p.favourites }))} />
          {DIETS.map((d) => (
            <FilterChip key={d} label={DIET_LABELS[d]} selected={f.diet === d} onToggle={() => setF((p) => ({ ...p, diet: p.diet === d ? null : d }))} />
          ))}
          {([15, 30, 60] as const).map((m) => (
            <FilterChip key={m} label={`≤ ${m} min`} selected={f.maxPrep === m} onToggle={() => setF((p) => ({ ...p, maxPrep: p.maxPrep === m ? null : m }))} />
          ))}
          {CUISINES.map((c) => (
            <FilterChip key={c} label={CUISINE_LABELS[c]} selected={f.cuisines.includes(c)} onToggle={() => setF((p) => ({ ...p, cuisines: toggle(p.cuisines, c) }))} />
          ))}
          {DIFFICULTIES.map((d) => (
            <FilterChip key={d} label={DIFFICULTY_LABELS[d]} selected={f.difficulties.includes(d)} onToggle={() => setF((p) => ({ ...p, difficulties: toggle(p.difficulties, d) }))} />
          ))}
        </ChipRow>
      </div>

      {!pantryEmpty || f.showAll ? (
        <div className={styles.resultLine}>
          <p className="t-small" aria-live="polite" style={{ margin: 0 }}>
            {recipes.isSuccess ? (f.showAll ? `${count} ${count === 1 ? 'recipe' : 'recipes'}` : `${count} ${count === 1 ? 'recipe' : 'recipes'} you can almost make`) : ' '}
          </p>
          <Toggle write={false} label="Show all" checked={f.showAll} onChange={(showAll) => setF((p) => ({ ...p, showAll }))} />
        </div>
      ) : null}

      {recipes.isPending ? (
        <LoadingState>
          <div style={{ marginTop: 'var(--space-4)' }}>
            <SkeletonCards count={6} />
          </div>
        </LoadingState>
      ) : !recipes.data ? (
        <ErrorState title="Couldn't load recipes" reason={errorMessage(recipes.error)} onRetry={() => void recipes.refetch()} />
      ) : pantryEmpty && !f.showAll ? (
        <EmptyState
          icon={ChefHat}
          title="Add pantry items to see what you can cook."
          action={
            <div className={page.row}>
              <LinkButton variant="primary" to="/kitchen/pantry">
                Go to Pantry
              </LinkButton>
              <Button variant="secondary" onClick={() => setF((p) => ({ ...p, showAll: true }))}>
                Browse all recipes
              </Button>
            </div>
          }
        />
      ) : items.length === 0 && (extraFilters || f.diet) ? (
        <FilteredEmpty title="No recipes match these filters." onClear={clear} />
      ) : items.length === 0 && !f.showAll ? (
        <EmptyState
          icon={ChefHat}
          title="No close matches. Here are recipes needing a few items."
          action={
            <Button variant="primary" onClick={() => setF((p) => ({ ...p, showAll: true }))}>
              Show all
            </Button>
          }
        />
      ) : items.length === 0 ? (
        <EmptyState icon={ChefHat} title="No recipes for this meal yet." action={<LinkButton to="/kitchen/recipes/new" variant="primary">Add recipe</LinkButton>} />
      ) : (
        <>
          <ul className={styles.grid} aria-label="Recipes">
            {items.map((r) => (
              <RecipeCardView key={r.id} recipe={r} />
            ))}
          </ul>
          <LoadMore {...loadMoreProps(recipes)} />
        </>
      )}
    </div>
  );
}
