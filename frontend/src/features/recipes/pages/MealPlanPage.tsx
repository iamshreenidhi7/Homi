import { useMemo, useRef, useState } from 'react';
import { CalendarRange, ChefHat, CookingPot, Undo2, X } from 'lucide-react';
import type { MealPlan } from '@/api/contract';
import { Badge, ConfirmDialog, EmptyState, ErrorState, LinkButton, ListContainer, ListRow, LoadingState, OverflowMenu, SectionHeading, SkeletonRows, useToast } from '@/design-system';
import { page } from '@/app/layout/page';
import { useToday } from '@/app/hooks/useToday';
import { KitchenHeader } from '@/features/kitchen';
import { useRecentUndo } from '@/lib/actions/recentUndo';
import { useActionResult } from '@/lib/actions/useActionResult';
import { errorMessage } from '@/lib/errors/messages';
import { addDays, formatFullDate, formatRelativeDate } from '@/lib/format/dates';
import { formatTime } from '@/lib/format/time';
import { newId } from '@/lib/ids';
import { useCancelMeal, useMealPlans } from '../api/queries';
import { CookedConfirmationSheet } from '../components/CookedConfirmationSheet';
import { choicesQuery, describeChoices } from '../choices';
import { RecipeThumb } from '../components/RecipeImage';
import styles from '../components/recipes.module.css';

const STATUS = {
  PLANNED: { tone: 'info', label: 'Planned' },
  COOKED: { tone: 'success', label: 'Cooked' },
  CANCELLED: { tone: 'neutral', label: 'Cancelled' },
} as const;

/** S20 Meal plan: the next 7 days (DESIGN §15.5, FR-COOK-09). */
export function MealPlanPage() {
  const today = useToday();
  const to = addDays(today, 6);
  const meals = useMealPlans(today, to);
  const cancel = useCancelMeal();
  const showResult = useActionResult();
  const toast = useToast();
  const [cooking, setCooking] = useState<string | null>(null);
  const [cancelling, setCancelling] = useState<MealPlan | null>(null);
  const cancelKeys = useRef(new Map<string, string>());

  const days = useMemo(() => {
    const list = (meals.data ?? []).filter((m) => m.status !== 'CANCELLED');
    return Array.from({ length: 7 }, (_, i) => addDays(today, i))
      .map((d) => ({ date: d, meals: list.filter((m) => m.plannedDate === d) }))
      .filter((d) => d.meals.length > 0);
  }, [meals.data, today]);

  const cancelMeal = (m: MealPlan) => {
    const key = cancelKeys.current.get(m.id) ?? newId();
    cancelKeys.current.set(m.id, key);
    cancel.mutate(
      { id: m.id, key },
      {
        onSuccess: (r) => {
          showResult(r, `Cancelled ${m.recipeName.toLowerCase()}`);
          setCancelling(null);
        },
        onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }),
      },
    );
  };

  return (
    <div className={page.container}>
      <KitchenHeader documentTitle="Meal plan" />
      {meals.isPending ? (
        <LoadingState>
          <SkeletonRows count={5} />
        </LoadingState>
      ) : meals.error ? (
        <ErrorState title="Couldn't load the meal plan" reason={errorMessage(meals.error)} onRetry={() => void meals.refetch()} />
      ) : days.length === 0 ? (
        <EmptyState
          icon={CalendarRange}
          title="No meals planned this week."
          description="Pick a recipe, or let HOMI suggest one. What's missing goes on your shopping list."
          action={
            <LinkButton variant="primary" to="/kitchen/recipes/find" icon={ChefHat}>
              Find a recipe
            </LinkButton>
          }
        />
      ) : (
        <>
          <div className={styles.find}>
            <LinkButton variant="secondary" to="/kitchen/recipes/find" icon={ChefHat}>
              Find a recipe
            </LinkButton>
          </div>
          {days.map((d, i) => (
            <section key={d.date} aria-labelledby={`day-${d.date}`} style={{ marginTop: 'var(--space-6)' }}>
              <SectionHeading id={`day-${d.date}`} title={d.date === today || d.date === addDays(today, 1) ? `${formatRelativeDate(d.date, today)} · ${formatFullDate(d.date)}` : formatFullDate(d.date)} first={i === 0} />
              <ListContainer>
                {d.meals.map((m) => (
                  <ListRow
                    key={m.id}
                    className={styles.mealRow}
                    media={<RecipeThumb name={m.recipeName} />}
                    title={m.recipeName}
                    to={m.recipeId ? `/kitchen/recipes/${m.recipeId}${choicesQuery(m)}` : undefined}
                    meta={[formatTime(m.plannedTime) || 'Anytime', `${m.servings} ${m.servings === 1 ? 'serving' : 'servings'}`, ...describeChoices(m)]}
                    trailing={
                      <>
                        <Badge tone={STATUS[m.status].tone}>{STATUS[m.status].label}</Badge>
                        <MealMenu meal={m} onCooked={() => setCooking(m.id)} onCancel={() => setCancelling(m)} />
                      </>
                    }
                  />
                ))}
              </ListContainer>
            </section>
          ))}
        </>
      )}
      {/* FR-COOK-09: cancelling can't be undone, so it asks first. */}
      <ConfirmDialog
        open={Boolean(cancelling)}
        onOpenChange={(o) => !o && setCancelling(null)}
        title={cancelling ? `Cancel ${cancelling.recipeName}?` : ''}
        description="Its cooking task and the ingredients you haven't bought yet are removed from My Day and the shopping list."
        confirmLabel="Cancel meal"
        dismissLabel="Keep meal"
        loading={cancel.isPending}
        onConfirm={() => cancelling && cancelMeal(cancelling)}
      />
      <CookedConfirmationSheet mealPlanId={cooking} onClose={() => setCooking(null)} />
    </div>
  );
}

/** Row actions; Undo stays here for 30 s after planning or cooking (DESIGN §13.2). */
function MealMenu({ meal, onCooked, onCancel }: { meal: MealPlan; onCooked: () => void; onCancel: () => void }) {
  const recentUndo = useRecentUndo(meal.id);
  const planned = meal.status === 'PLANNED';
  return (
    <OverflowMenu
      label={`Options for ${meal.recipeName}`}
      items={[
        { label: 'Undo last change', icon: Undo2, hidden: !recentUndo, write: true, onSelect: () => recentUndo?.() },
        { label: 'Mark as cooked', icon: CookingPot, hidden: !planned, onSelect: onCooked },
        { label: 'Cancel meal', icon: X, danger: true, hidden: !planned, onSelect: onCancel },
      ]}
    />
  );
}
