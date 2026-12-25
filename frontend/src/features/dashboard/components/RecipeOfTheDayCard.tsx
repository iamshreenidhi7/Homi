import { Hourglass } from 'lucide-react';
import type { RecipeCard } from '@/api/contract';
import { Badge, InlineError, LinkButton, MatchMeter, SkeletonBlock } from '@/design-system';
import { useToday } from '@/app/hooks/useToday';
import { RecipeImage, useMealPlans, useRecipe, useRecipes } from '@/features/recipes';
import { CUISINE_LABELS, DIFFICULTY_LABELS } from '@/lib/format/labels';
import { formatDuration, formatTime } from '@/lib/format/time';
import { pickRecipe, plannedMeal } from '../recipeOfTheDay';
import { DashCard } from './DashCard';
import styles from './dashboard.module.css';

type ShownRecipe = Pick<RecipeCard, 'id' | 'name' | 'imageUrl' | 'cuisine' | 'prepMinutes' | 'difficulty' | 'matchScore' | 'missingEssential' | 'usesExpiringItems'>;

/** The meal planned for today, else one that suits what is in the pantry. */
export function RecipeOfTheDayCard() {
  const today = useToday();
  const plans = useMealPlans(today, today);
  const recipes = useRecipes({});
  const plan = plannedMeal(plans.data ?? []);
  const planned = useRecipe(plan?.recipeId ?? '');
  // A plan that cannot be loaded gives way to the suggestion.
  const usesPlan = plan !== null && !planned.error;
  const recipe: ShownRecipe | null | undefined = usesPlan ? planned.data : pickRecipe(recipes.data?.items ?? [], today);
  const isPending = plans.isPending || (usesPlan ? planned.isPending : recipes.isPending);

  return (
    <DashCard id="recipe-h" title="Recipe for the day" link={{ to: '/kitchen/recipes', label: 'All recipes' }}>
      {isPending ? (
        <SkeletonBlock height={120} />
      ) : !usesPlan && recipes.error && !recipes.data ? (
        <InlineError message="Couldn't load a recipe." onRetry={() => void recipes.refetch()} />
      ) : recipe ? (
        <div className={styles.recipe}>
          <RecipeImage key={recipe.id} imageUrl={recipe.imageUrl} cuisine={recipe.cuisine} name={recipe.name} />
          <div className={styles.recipeText}>
            <h3 className={styles.recipeName}>{recipe.name}</h3>
            <p className={styles.reason}>
              {CUISINE_LABELS[recipe.cuisine]} · {formatDuration(recipe.prepMinutes)} · {DIFFICULTY_LABELS[recipe.difficulty]}
            </p>
            {usesPlan && plan ? <p className={styles.reason}>Planned for {formatTime(plan.plannedTime)}</p> : null}
            {recipe.usesExpiringItems ? (
              <Badge tone="attention" icon={Hourglass}>
                Uses expiring items
              </Badge>
            ) : null}
            <MatchMeter score={recipe.matchScore} missingEssential={recipe.missingEssential} />
            <LinkButton variant="secondary" size="sm" to={`/kitchen/recipes/${recipe.id}`}>
              View recipe
            </LinkButton>
          </div>
        </div>
      ) : (
        <p className="t-small t-secondary" style={{ margin: 0 }}>
          Add a recipe and HOMI can suggest one each day.
        </p>
      )}
    </DashCard>
  );
}
