import { useState } from 'react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import { Heart, Pencil, Trash2, Undo2 } from 'lucide-react';
import type { Recipe } from '@/api/contract';
import {
  Badge,
  Button,
  ConfirmDialog,
  ErrorState,
  IconButton,
  LinkButton,
  LoadingState,
  MatchMeter,
  OverflowMenu,
  PageHeader,
  QuantityStepper,
  SectionHeading,
  SkeletonBlock,
  SkeletonRows,
  useToast,
} from '@/design-system';
import { page } from '@/app/layout/page';
import { useRecentUndo } from '@/lib/actions/recentUndo';
import { isApiError } from '@/lib/errors/ApiError';
import { errorMessage } from '@/lib/errors/messages';
import { CUISINE_LABELS, DIET_LABELS, DIFFICULTY_LABELS } from '@/lib/format/labels';
import { formatDuration } from '@/lib/format/time';
import { useDeleteRecipe, useFavourite, useRecipe } from '../api/queries';
import { AvailabilityList } from '../components/AvailabilityList';
import { CookThisSheet } from '../components/CookThisSheet';
import { RecipeImage } from '../components/RecipeImage';
import styles from '../components/recipes.module.css';

/** S17 Recipe detail (DESIGN §15.5). */
export function RecipeDetailPage() {
  const { id = '' } = useParams();
  const [servings, setServings] = useState<number | undefined>(undefined);
  const query = useRecipe(id, servings);

  if (query.isPending) {
    return (
      <div className={page.container}>
        <PageHeader title="Recipe" back="/kitchen/recipes" />
        <LoadingState>
          <div className={styles.detail}>
            <SkeletonBlock height={240} radius="var(--radius-lg)" />
            <SkeletonRows count={6} />
          </div>
        </LoadingState>
      </div>
    );
  }
  if (query.error || !query.data) {
    const notFound = isApiError(query.error) && query.error.status === 404;
    return (
      <div className={page.container}>
        <PageHeader title="Recipe" back="/kitchen/recipes" />
        <ErrorState
          kind={notFound ? 'notFound' : 'error'}
          title={notFound ? 'This item no longer exists.' : "Couldn't load this recipe"}
          reason={notFound ? undefined : errorMessage(query.error)}
          onRetry={notFound ? undefined : () => void query.refetch()}
          action={notFound ? <LinkButton to="/kitchen/recipes">Back to recipes</LinkButton> : undefined}
        />
      </div>
    );
  }
  return <RecipeDetail recipe={query.data} onServingsChange={setServings} />;
}

function RecipeDetail({ recipe, onServingsChange }: { recipe: Recipe; onServingsChange: (n: number) => void }) {
  const navigate = useNavigate();
  const toast = useToast();
  const favourite = useFavourite();
  const del = useDeleteRecipe();
  const recentUndo = useRecentUndo(recipe.id);
  // Coming from "Save and plan" on Find a recipe, planning is the next step.
  const planNow = (useLocation().state as { plan?: boolean } | null)?.plan === true;
  const [cookOpen, setCookOpen] = useState(planNow);
  const [confirm, setConfirm] = useState<null | { plannedMeals: number }>(null);

  const have = recipe.availability.filter((a) => a.state !== 'MISSING' && a.state !== 'NOT_ENOUGH').length;

  const remove = (cancelPlannedMeals: boolean) =>
    del.mutate(
      { id: recipe.id, cancelPlannedMeals },
      {
        onSuccess: () => {
          toast.show({ message: 'Recipe deleted', tone: 'success' });
          navigate('/kitchen/recipes', { replace: true });
        },
        onError: (e) => {
          // 409 IN_USE: confirm cancelling the planned meals too (PRD §13.3).
          if (isApiError(e) && e.code === 'IN_USE') {
            const current = e.current as { plannedMeals?: number } | undefined;
            setConfirm({ plannedMeals: current?.plannedMeals ?? 1 });
          } else toast.show({ message: errorMessage(e), tone: 'error' });
        },
      },
    );

  return (
    <div className={page.container}>
      <PageHeader
        title={recipe.name}
        back="/kitchen/recipes"
        actions={
          <>
            <IconButton
              icon={Heart}
              write
              label={recipe.isFavourite ? 'Remove from favourites' : 'Add to favourites'}
              aria-pressed={recipe.isFavourite}
              tone={recipe.isFavourite ? 'primary' : 'ink'}
              className={recipe.isFavourite ? 'is-favourite' : undefined}
              onClick={() => favourite.mutate({ id: recipe.id, favourite: !recipe.isFavourite }, { onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }) })}
            />
            <OverflowMenu
              label="Recipe options"
              items={[
                { label: 'Undo cook this', icon: Undo2, hidden: !recentUndo, write: true, onSelect: () => recentUndo?.() },
                { label: 'Edit recipe', icon: Pencil, hidden: !recipe.canEdit, onSelect: () => navigate(`/kitchen/recipes/${recipe.id}/edit`) },
                { label: 'Delete recipe', icon: Trash2, danger: true, hidden: !recipe.canEdit, onSelect: () => setConfirm({ plannedMeals: 0 }) },
              ]}
            />
          </>
        }
      />
      <div className={styles.detail}>
        <div className={styles.aside}>
          <RecipeImage imageUrl={recipe.imageUrl} cuisine={recipe.cuisine} name={recipe.name} ingredients={recipe.ingredients.map((i) => i.ingredient.name)} />
          <p className={styles.meta} style={{ fontSize: 'var(--type-body-size)' }}>
            {formatDuration(recipe.prepMinutes)} · {DIFFICULTY_LABELS[recipe.difficulty]} · {DIET_LABELS[recipe.diet]} · {CUISINE_LABELS[recipe.cuisine]}
            {recipe.isCustom ? ' · ' : ''}
            {recipe.isCustom ? <Badge tone="neutral">Your recipe</Badge> : null}
          </p>
          {recipe.description ? <p className="t-body">{recipe.description}</p> : null}
          <div>
            <MatchMeter score={recipe.matchScore} missingEssential={recipe.missingEssential} />
            <p className="t-small t-secondary" style={{ margin: 'var(--space-1) 0 0' }}>
              You have {have} of {recipe.availability.length} ingredients
            </p>
          </div>
          <div className={styles.stickyBar} data-action-bar="phone">
            <Button variant="primary" size="lg" fullWidth onClick={() => setCookOpen(true)}>
              Cook this
            </Button>
          </div>
        </div>

        <div className={page.stack}>
          <section aria-labelledby="ingredients">
            <SectionHeading
              id="ingredients"
              title="Ingredients"
              first
              action={
                <QuantityStepper
                  value={recipe.servings}
                  onChange={onServingsChange}
                  step={1}
                  min={1}
                  max={20}
                  itemName="servings"
                  format={(v) => `${v} ${v === 1 ? 'serving' : 'servings'}`}
                />
              }
            />
            <AvailabilityList items={recipe.availability} />
          </section>
          <section aria-labelledby="method">
            <SectionHeading id="method" title="Steps" first />
            <ol className={`t-body ${styles.steps}`}>
              {recipe.steps.map((s, i) => (
                <li key={i}>{s}</li>
              ))}
            </ol>
          </section>
        </div>
      </div>

      <CookThisSheet recipe={recipe} open={cookOpen} onOpenChange={setCookOpen} />
      <ConfirmDialog
        open={confirm !== null}
        onOpenChange={(o) => !o && setConfirm(null)}
        title="Delete this recipe?"
        description={
          confirm?.plannedMeals
            ? `${confirm.plannedMeals} planned ${confirm.plannedMeals === 1 ? 'meal uses' : 'meals use'} this recipe. Deleting it cancels ${confirm.plannedMeals === 1 ? 'that meal' : 'those meals'} and their cooking tasks.`
            : "This can't be undone."
        }
        confirmLabel={confirm?.plannedMeals ? 'Delete and cancel meals' : 'Delete'}
        tone="danger"
        loading={del.isPending}
        onConfirm={() => remove(Boolean(confirm?.plannedMeals))}
      />
    </div>
  );
}
