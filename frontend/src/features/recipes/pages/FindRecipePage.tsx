import { useEffect, useRef, useState } from 'react';
import { ChefHat, Plus } from 'lucide-react';
import type { MealType, RecipeCard, RecipeIdea } from '@/api/contract';
import { Button, EmptyState, ErrorState, InlineError, LinkButton, LoadingState, PageHeader, SearchField, SectionHeading, SegmentedControl, SkeletonCards } from '@/design-system';
import { page } from '@/app/layout/page';
import { useHousehold } from '@/features/household';
import { isApiError } from '@/lib/errors/ApiError';
import { errorMessage } from '@/lib/errors/messages';
import { MEAL_TYPE_LABELS } from '@/lib/format/labels';
import { useDebouncedValue } from '@/lib/hooks/useDebouncedValue';
import { useSessionState } from '@/lib/hooks/useSessionState';
import { useAskForIdeas, useOwnRecipeNames, useRecipes, useShownIdeas } from '../api/queries';
import { IdeaCard } from '../components/IdeaCard';
import { IdeaSheet } from '../components/IdeaSheet';
import { RecipeCardView } from '../components/RecipeCardView';
import { mealTypeForNow } from '../mealTime';
import styles from '../components/recipes.module.css';

const MEALS: MealType[] = ['BREAKFAST', 'LUNCH', 'DINNER', 'SNACK'];
/** The rest of the recipe book is on the Recipes tab. */
const BOOK_LIMIT = 6;

/**
 * S20a Find a recipe (DESIGN §15.5, ADR 0032). The household's own recipes come first. When it has none, HOMI suggests
 * new ones by itself; otherwise the user asks for them, because every request costs money.
 */
export function FindRecipePage() {
  const [mealType, setMealType] = useSessionState<MealType>('findRecipe.meal', mealTypeForNow());
  const [text, setText] = useSessionState('findRecipe.text', '');
  const [open, setOpen] = useState<RecipeIdea | null>(null);
  const wish = text.trim();
  const q = useDebouncedValue(wish);
  const household = useHousehold();
  const own = useOwnRecipeNames();
  const shown = useShownIdeas();
  const ask = useAskForIdeas();
  const askedUnprompted = useRef(false);

  // Words search every meal: someone typing "dosa" wants it whatever the time of day.
  const recipes = useRecipes({ mealType: q ? undefined : mealType, diet: household.data?.dietaryPreference ?? undefined, q: q || undefined, showAll: true });
  const found = recipes.data?.items ?? [];
  const mine = found.filter((r) => r.isCustom);
  const book = found.filter((r) => !r.isCustom);

  const hasOwn = own.data ? own.data.length > 0 : undefined;
  const { mutate } = ask;
  useEffect(() => {
    if (hasOwn !== false || shown || askedUnprompted.current) return;
    askedUnprompted.current = true;
    mutate({ mealType, wish: '' });
  }, [hasOwn, shown, mutate, mealType]);

  const saved = new Set((own.data ?? []).map((n) => n.toLowerCase()));
  const ideas = (shown?.ideas ?? []).filter((i) => !saved.has(i.name.toLowerCase()));
  const sameSearch = shown?.mealType === mealType && shown.wish === wish;
  const meal = MEAL_TYPE_LABELS[mealType].toLowerCase();
  const notAvailable = isApiError(ask.error) && ask.error.status === 503;

  const askNow = () => {
    if (!ask.isPending) ask.mutate({ mealType, wish });
  };

  return (
    <div className={page.container}>
      <PageHeader title="Find a recipe" back="/kitchen/meals" />

      <form
        className={styles.ask}
        role="search"
        onSubmit={(e) => {
          e.preventDefault();
          askNow();
        }}
      >
        <SegmentedControl<MealType> label="Meal" hideLabel value={mealType} onChange={setMealType} options={MEALS.map((m) => ({ value: m, label: MEAL_TYPE_LABELS[m] }))} />
        <SearchField label="What do you feel like?" placeholder="What do you feel like? e.g. something light with paneer" value={text} onValueChange={setText} maxLength={200} />
        <div>
          <Button type="submit" variant="primary" icon={ChefHat} write loading={ask.isPending}>
            {ideas.length && sameSearch ? 'Suggest more' : `Suggest ${meal} ideas`}
          </Button>
        </div>
        <p className="t-small t-secondary" style={{ margin: 0 }}>
          HOMI uses AI and what's in your pantry to suggest new recipes.
        </p>
      </form>

      {mine.length ? <RecipeSection id="own-recipes" title="Your recipes" recipes={mine} /> : null}

      {ask.isPending || ask.isError || ideas.length ? (
        <section aria-labelledby="ideas" aria-busy={ask.isPending}>
          <SectionHeading id="ideas" title="Ideas from HOMI" count={ideas.length || undefined} />
          {ask.isError ? (
            <InlineError
              message={notAvailable ? "HOMI can't suggest new recipes right now. You can still use the recipes below." : errorMessage(ask.error)}
              onRetry={askNow}
            />
          ) : null}
          {ideas.length ? (
            <ul className={styles.grid} aria-label="Ideas from HOMI">
              {ideas.map((i) => (
                <IdeaCard key={i.name} idea={i} onOpen={() => setOpen(i)} />
              ))}
            </ul>
          ) : null}
          {ask.isPending ? (
            <>
              <p className="t-small t-secondary" role="status">
                Finding recipes that fit your kitchen. This can take up to a minute.
              </p>
              <SkeletonCards count={3} />
            </>
          ) : null}
        </section>
      ) : null}

      {recipes.isPending ? (
        <LoadingState>
          <SkeletonCards count={3} />
        </LoadingState>
      ) : !recipes.data ? (
        <ErrorState title="Couldn't load recipes" reason={errorMessage(recipes.error)} onRetry={() => void recipes.refetch()} />
      ) : book.length ? (
        <RecipeSection id="recipe-book" title="From the recipe book" recipes={book.slice(0, BOOK_LIMIT)} />
      ) : !mine.length && !ideas.length && !ask.isPending ? (
        <EmptyState
          icon={ChefHat}
          title="No saved recipe matches."
          description="Ask HOMI for ideas above, or add your own recipe."
          action={
            <LinkButton variant="secondary" to="/kitchen/recipes/new" icon={Plus}>
              Add recipe
            </LinkButton>
          }
        />
      ) : null}

      <IdeaSheet idea={open} onClose={() => setOpen(null)} />
    </div>
  );
}

function RecipeSection({ id, title, recipes }: { id: string; title: string; recipes: RecipeCard[] }) {
  return (
    <section aria-labelledby={id}>
      <SectionHeading id={id} title={title} />
      <ul className={styles.grid} aria-label={title}>
        {recipes.map((r) => (
          <RecipeCardView key={r.id} recipe={r} />
        ))}
      </ul>
    </section>
  );
}
