import { useEffect, useMemo, useRef, useState } from 'react';
import { AlarmClock, CalendarCheck, Refrigerator, ShoppingBasket } from 'lucide-react';
import type { MealType, Recipe } from '@/api/contract';
import { Button, ChipGroup, QuantityStepper, QuickPickChip, Sheet, TextField, useToast } from '@/design-system';
import { FieldGroup } from '@/components/forms/FieldGroup';
import { useToday } from '@/app/hooks/useToday';
import { useActionResult } from '@/lib/actions/useActionResult';
import { errorMessage } from '@/lib/errors/messages';
import { addDays, formatRelativeDate, formatShortDate, minutesToTime, timeToMinutes } from '@/lib/format/dates';
import { MEAL_TYPE_DEFAULT_TIME } from '@/lib/format/labels';
import { formatTime } from '@/lib/format/time';
import { newId } from '@/lib/ids';
import { useRestocksAutomatically } from '../useRestocksAutomatically';
import { useCookRecipe, useRecipe, type RecipeChoices } from '../api/queries';
import { describeChoices } from '../choices';
import styles from './recipes.module.css';

interface CookThisSheetProps {
  recipe: Recipe;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  /** Chosen on the recipe page (FR-COOK-13). */
  choices?: RecipeChoices;
  mealType?: MealType;
}

/** S18 Cook this (DESIGN §15.5): date, time, servings, then exactly what HOMI will do (J2, R2, R3). */
export function CookThisSheet({ recipe, open, onOpenChange, choices = {}, mealType }: CookThisSheetProps) {
  const today = useToday();
  const toast = useToast();
  const showResult = useActionResult();
  const cook = useCookRecipe();
  const defaultTime = MEAL_TYPE_DEFAULT_TIME[mealType ?? recipe.mealTypes[0] ?? 'DINNER'];
  const initialServings = choices.servings ?? recipe.servings;
  const { spiceLevel, extras } = choices;
  const yourVersion = describeChoices(choices);
  const [date, setDate] = useState(today);
  const [time, setTime] = useState(defaultTime);
  const [servings, setServings] = useState(initialServings);
  const [timeError, setTimeError] = useState<string>();
  const idempotencyKey = useRef(newId());
  const pickerRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (!open) return;
    setDate(today);
    setTime(defaultTime);
    setServings(initialServings);
    setTimeError(undefined);
    idempotencyKey.current = newId();
  }, [open, today, defaultTime, initialServings]);

  // Availability at the chosen servings, spice level and extras drives the shopping preview.
  const scaled = useRecipe(recipe.id, { servings, spiceLevel, extras });
  const toBuy = useMemo(() => (scaled.data ?? recipe).availability.filter((a) => a.state === 'MISSING' || a.state === 'NOT_ENOUGH'), [scaled.data, recipe]);
  // Enough for this meal and nothing more.
  const usedUp = (scaled.data ?? recipe).availability.filter((a) => a.state === 'AVAILABLE' && a.have?.unit === a.needed.unit && a.have.amount <= a.needed.amount);
  const restocks = useRestocksAutomatically();
  const reminder = time ? minutesToTime((timeToMinutes(time) - 30 + 1440) % 1440) : '';
  const tomorrow = addDays(today, 1);
  const isCustom = date !== today && date !== tomorrow;
  const dayText = date === today ? 'today' : date === tomorrow ? 'tomorrow' : `on ${formatShortDate(date)}`;

  const submit = async () => {
    if (!time) {
      setTimeError('Pick a time');
      return;
    }
    try {
      const result = await cook.mutateAsync({ id: recipe.id, key: idempotencyKey.current, plannedDate: date, plannedTime: time, servings, spiceLevel, extras });
      showResult(result, `${recipe.name} planned for ${formatRelativeDate(date, today).toLowerCase()}`, { itemIds: [recipe.id, result.data.id] });
      onOpenChange(false);
    } catch (e) {
      toast.show({ message: errorMessage(e), tone: 'error' });
    }
  };

  return (
    <Sheet
      open={open}
      onOpenChange={onOpenChange}
      title={`Cook ${recipe.name}`}
      onSubmit={(e) => {
        e.preventDefault();
        void submit();
      }}
      footer={
        <Button type="submit" variant="primary" fullWidth loading={cook.isPending}>
          Plan meal
        </Button>
      }
    >
      <div className={styles.form}>
        <FieldGroup legend="When">
          <ChipGroup label="Day">
            <QuickPickChip label="Today" current={date === today} onPick={() => setDate(today)} />
            <QuickPickChip label="Tomorrow" current={date === tomorrow} onPick={() => setDate(tomorrow)} />
            <QuickPickChip
              label={isCustom ? formatShortDate(date) : 'Pick date'}
              current={isCustom}
              onPick={() => {
                const el = pickerRef.current;
                if (el && typeof el.showPicker === 'function') el.showPicker();
                else el?.focus();
              }}
            />
          </ChipGroup>
          <input ref={pickerRef} type="date" className="visually-hidden" tabIndex={-1} aria-hidden min={today} max={addDays(today, 13)} value={date} onChange={(e) => e.target.value && setDate(e.target.value)} />
        </FieldGroup>
        <TextField label="Time" type="time" value={time} onChange={(e) => setTime(e.target.value)} error={timeError} />
        <FieldGroup legend="Servings">
          <div>
            <QuantityStepper value={servings} onChange={setServings} step={1} min={1} max={20} itemName="servings" format={(v) => `${v} ${v === 1 ? 'serving' : 'servings'}`} />
          </div>
        </FieldGroup>

        {yourVersion.length ? (
          <p className="t-body" style={{ margin: 0 }}>
            Your version: {yourVersion.join(' · ')}
          </p>
        ) : null}

        <section aria-labelledby="homi-will">
          <h3 id="homi-will" className="t-h3" style={{ margin: '0 0 var(--space-2)' }}>
            HOMI will:
          </h3>
          <ul className={styles.preview} aria-live="polite">
            <li>
              <ShoppingBasket size={18} strokeWidth={1.75} aria-hidden />
              <span>
                {toBuy.length
                  ? `Add ${toBuy.length} ${toBuy.length === 1 ? 'item' : 'items'} to your Shopping list: ${toBuy.map((a) => a.ingredient.name.toLowerCase()).join(', ')}`
                  : 'Add nothing to your Shopping list. You have everything.'}
              </span>
            </li>
            <li>
              <CalendarCheck size={18} strokeWidth={1.75} aria-hidden />
              <span>
                Schedule cooking at {formatTime(time) || '—'} {dayText} in My Day
              </span>
            </li>
            {restocks && usedUp.length ? (
              <li>
                <Refrigerator size={18} strokeWidth={1.75} aria-hidden />
                <span>Add what this uses up to your Shopping list once it's cooked: {usedUp.map((a) => a.ingredient.name.toLowerCase()).join(', ')}</span>
              </li>
            ) : null}
            {time ? (
              <li>
                <AlarmClock size={18} strokeWidth={1.75} aria-hidden />
                <span>Remind you at {formatTime(reminder)}</span>
              </li>
            ) : null}
          </ul>
          <p className="t-small t-secondary" style={{ marginTop: 'var(--space-2)' }}>
            You can undo all of this from the confirmation.
          </p>
        </section>
      </div>
    </Sheet>
  );
}
