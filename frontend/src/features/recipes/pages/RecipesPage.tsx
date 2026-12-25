import { useEffect, useMemo } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { ChefHat, Dumbbell, Heart, Plus } from 'lucide-react';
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
import styles from '../components/recipes.module.css';

interface Filters {
  mealType: MealType | 'ALL';
  diet: Diet | null;
  cuisines: Cuisine[];
  maxPrep: 15 | 30 | 60 | null;
  difficulties: Difficulty[];
  favourites: boolean;
  highProtein: boolean;
  q: string;
  /** Only what the pantry has all essential ingredients for. Off: every recipe (FR-COOK-10). */
  availableOnly: boolean;
  /** The household's diet, applied once per session (DESIGN §15.5). */
  seeded: boolean;
}

const DEFAULTS: Filters = { mealType: 'ALL', diet: null, cuisines: [], maxPrep: null, difficulties: [], favourites: false, highProtein: false, q: '', availableOnly: false, seeded: false };
const MEALS: Filters['mealType'][] = ['ALL', 'BREAKFAST', 'LUNCH', 'DINNER', 'SNACK'];
const DIETS: Diet[] = ['VEGETARIAN', 'VEGAN', 'EGGETARIAN', 'NON_VEGETARIAN'];
const CUISINES = (Object.keys(CUISINE_LABELS) as Cuisine[]).filter((c) => c !== 'OTHER');
const DIFFICULTIES: Difficulty[] = ['EASY', 'MEDIUM', 'HARD'];

/** S16 What's Cooking? (DESIGN §15.5, FR-COOK-03–05, 10, 14). */
export function RecipesPage() {
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const usesIngredientId = params.get('usesIngredientId') ?? undefined;
  const [f, setF] = useSessionState<Filters>('recipes.filters', DEFAULTS);
  const household = useHousehold();
  const pantry = usePantryItems({});

  useEffect(() => {
    if (f.seeded || !household.data) return;
    setF((prev) => ({ ...prev, seeded: true, diet: household.data.dietaryPreference }));
  }, [f.seeded, household.data, setF]);

  const q = useDebouncedValue(f.q.trim());
  const filters: RecipeFilters = {
    mealType: usesIngredientId || f.mealType === 'ALL' ? undefined : f.mealType,
    diet: f.diet ?? undefined,
    cuisine: f.cuisines,
    maxPrepMinutes: f.maxPrep ?? undefined,
    difficulty: f.difficulties,
    favouritesOnly: f.favourites || undefined,
    highProtein: f.highProtein || undefined,
    availableOnly: f.availableOnly || undefined,
    usesIngredientId,
    q: q || undefined,
  };
  const recipes = useRecipes(filters);
  const usingIngredient = useMemo(() => pantry.data?.items.find((p) => p.ingredient.id === usesIngredientId)?.ingredient.name, [pantry.data, usesIngredientId]);

  const filtered = Boolean(f.diet || f.cuisines.length || f.maxPrep || f.difficulties.length || f.favourites || f.highProtein || f.q.trim());
  const clear = () => setF((prev) => ({ ...DEFAULTS, seeded: true, mealType: prev.mealType, availableOnly: prev.availableOnly }));
  const showAll = () => setF((prev) => ({ ...prev, availableOnly: false }));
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
          <SegmentedControl<Filters['mealType']>
            label="Meal"
            hideLabel
            value={f.mealType}
            onChange={(mealType) => setF((p) => ({ ...p, mealType }))}
            options={MEALS.map((m) => ({ value: m, label: m === 'ALL' ? 'All' : MEAL_TYPE_LABELS[m] }))}
          />
        ) : null}
        <SearchField label="Search recipes" placeholder="Search recipes" value={f.q} onValueChange={(q) => setF((p) => ({ ...p, q }))} />
        <ChipRow label="Filter by cuisine" oneRow>
          {CUISINES.map((c) => (
            <FilterChip key={c} label={CUISINE_LABELS[c]} selected={f.cuisines.includes(c)} onToggle={() => setF((p) => ({ ...p, cuisines: toggle(p.cuisines, c) }))} />
          ))}
        </ChipRow>
        <ChipRow label="Filter recipes" showClear={filtered} onClear={clear}>
          <FilterChip label="Favourites" leading={<Heart size={14} strokeWidth={1.75} aria-hidden />} selected={f.favourites} onToggle={() => setF((p) => ({ ...p, favourites: !p.favourites }))} />
          <FilterChip label="High protein" leading={<Dumbbell size={14} strokeWidth={1.75} aria-hidden />} selected={f.highProtein} onToggle={() => setF((p) => ({ ...p, highProtein: !p.highProtein }))} />
          {DIETS.map((d) => (
            <FilterChip key={d} label={DIET_LABELS[d]} selected={f.diet === d} onToggle={() => setF((p) => ({ ...p, diet: p.diet === d ? null : d }))} />
          ))}
          {([15, 30, 60] as const).map((m) => (
            <FilterChip key={m} label={`≤ ${m} min`} selected={f.maxPrep === m} onToggle={() => setF((p) => ({ ...p, maxPrep: p.maxPrep === m ? null : m }))} />
          ))}
          {DIFFICULTIES.map((d) => (
            <FilterChip key={d} label={DIFFICULTY_LABELS[d]} selected={f.difficulties.includes(d)} onToggle={() => setF((p) => ({ ...p, difficulties: toggle(p.difficulties, d) }))} />
          ))}
        </ChipRow>
      </div>

      <div className={styles.resultLine}>
        <p className="t-small" aria-live="polite" style={{ margin: 0 }}>
          {recipes.isSuccess ? `${count} ${count === 1 ? 'recipe' : 'recipes'}${f.availableOnly ? ' you can cook now' : ''}` : ' '}
        </p>
        <Toggle write={false} label="Only from my pantry" checked={f.availableOnly} onChange={(availableOnly) => setF((p) => ({ ...p, availableOnly }))} />
      </div>

      {recipes.isPending ? (
        <LoadingState>
          <div style={{ marginTop: 'var(--space-4)' }}>
            <SkeletonCards count={6} />
          </div>
        </LoadingState>
      ) : !recipes.data ? (
        <ErrorState title="Couldn't load recipes" reason={errorMessage(recipes.error)} onRetry={() => void recipes.refetch()} />
      ) : items.length ? (
        <>
          <h2 className="visually-hidden">Recipes</h2>
          <ul className={styles.grid} aria-label="Recipes">
            {items.map((r) => (
              <RecipeCardView key={r.id} recipe={r} />
            ))}
          </ul>
          <LoadMore {...loadMoreProps(recipes)} />
        </>
      ) : f.availableOnly ? (
        <EmptyState
          icon={ChefHat}
          title={pantryEmpty ? 'Add pantry items to see what you can cook.' : 'Your pantry is missing something for each of these recipes.'}
          action={
            <div className={page.row}>
              <Button variant="primary" onClick={showAll}>
                Show all recipes
              </Button>
              <LinkButton variant="secondary" to="/kitchen/pantry">
                Go to Pantry
              </LinkButton>
            </div>
          }
        />
      ) : filtered ? (
        <FilteredEmpty title="No recipes match these filters." onClear={clear} />
      ) : (
        <EmptyState icon={ChefHat} title="No recipes for this meal yet." action={<LinkButton to="/kitchen/recipes/new" variant="primary">Add recipe</LinkButton>} />
      )}
    </div>
  );
}
