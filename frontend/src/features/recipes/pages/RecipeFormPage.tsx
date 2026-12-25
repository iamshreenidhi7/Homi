import { useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { Controller, useFieldArray, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { ArrowDown, ArrowUp, Plus, X } from 'lucide-react';
import type { Cuisine, Diet, Difficulty, MealType, Recipe, RecipeWrite, Unit } from '@/api/contract';
import {
  Button,
  ChipGroup,
  ErrorState,
  FilterChip,
  IconButton,
  LoadingState,
  NumberUnitField,
  PageHeader,
  SectionHeading,
  SegmentedControl,
  SelectField,
  SkeletonRows,
  TextAreaField,
  TextField,
  Toggle,
  useToast,
} from '@/design-system';
import { FieldGroup } from '@/components/forms/FieldGroup';
import { FormErrorSummary } from '@/components/forms/FormErrorSummary';
import { PhotoField } from '@/components/forms/PhotoField';
import { photoUploadMessage, usePhotoDraft } from '@/components/forms/usePhotoDraft';
import formStyles from '@/components/forms/forms.module.css';
import { page } from '@/app/layout/page';
import { IngredientPicker } from '@/features/pantry';
import { applyServerFieldErrors } from '@/lib/errors/fieldErrors';
import { isApiError } from '@/lib/errors/ApiError';
import { errorMessage } from '@/lib/errors/messages';
import { CUISINE_LABELS, DIET_LONG_LABELS, DIFFICULTY_LABELS, MEAL_TYPE_LABELS } from '@/lib/format/labels';
import { UNIT_OPTIONS } from '@/lib/format/quantity';
import { useCreateRecipe, useRecipe, useRemoveRecipePhoto, useUpdateRecipe, useUploadRecipePhoto } from '../api/queries';
import styles from './RecipeFormPage.module.css';

const schema = z.object({
  name: z.string().trim().min(1, 'Enter a recipe name').max(100, 'Keep the name to 100 characters'),
  description: z.string().max(500, 'Keep the description to 500 characters'),
  cuisine: z.enum(['INDIAN', 'INDO_CHINESE', 'ITALIAN', 'MEXICAN', 'CONTINENTAL', 'OTHER']),
  diet: z.enum(['VEGETARIAN', 'VEGAN', 'EGGETARIAN', 'NON_VEGETARIAN']),
  mealTypes: z.array(z.enum(['BREAKFAST', 'LUNCH', 'DINNER', 'SNACK'])).min(1, 'Pick at least one meal'),
  prepMinutes: z.string().refine((v) => Number.isInteger(Number(v)) && Number(v) >= 1 && Number(v) <= 600, 'Enter minutes from 1 to 600'),
  difficulty: z.enum(['EASY', 'MEDIUM', 'HARD']),
  servings: z.string().refine((v) => Number.isInteger(Number(v)) && Number(v) >= 1 && Number(v) <= 20, 'Enter 1 to 20 servings'),
  ingredients: z
    .array(
      z.object({
        ingredientId: z.string().min(1, 'Choose an ingredient from the list'),
        name: z.string(),
        amount: z.string().refine((v) => Number(v) > 0, 'Enter a quantity above 0').refine((v) => !/\.\d{4,}$/.test(v), 'Use up to 3 decimal places'),
        unit: z.string(),
        isEssential: z.boolean(),
      }),
    )
    .min(1, 'Add at least one ingredient')
    .max(40, 'Use up to 40 ingredients')
    .superRefine((rows, ctx) => {
      rows.forEach((row, i) => {
        if (row.ingredientId && rows.findIndex((r) => r.ingredientId === row.ingredientId) < i) {
          ctx.addIssue({ code: 'custom', path: [i, 'ingredientId'], message: 'This ingredient is already in the list' });
        }
      });
    }),
  steps: z.array(z.object({ text: z.string().trim().min(1, 'Describe this step or remove it').max(1000, 'Keep each step to 1000 characters') })).min(1, 'Add at least one step').max(30, 'Use up to 30 steps'),
});
type Values = z.infer<typeof schema>;

const EMPTY: Values = {
  name: '',
  description: '',
  cuisine: 'INDIAN',
  diet: 'VEGETARIAN',
  mealTypes: ['DINNER'],
  prepMinutes: '30',
  difficulty: 'EASY',
  servings: '2',
  ingredients: [{ ingredientId: '', name: '', amount: '', unit: 'G', isEssential: true }],
  steps: [{ text: '' }],
};

function fromRecipe(r: Recipe): Values {
  return {
    name: r.name,
    description: r.description ?? '',
    cuisine: r.cuisine,
    diet: r.diet,
    mealTypes: r.mealTypes,
    prepMinutes: String(r.prepMinutes),
    difficulty: r.difficulty,
    servings: String(r.servings),
    ingredients: r.ingredients.map((i) => ({ ingredientId: i.ingredient.id, name: i.ingredient.name, amount: String(i.quantity), unit: i.unit, isEssential: i.isEssential })),
    steps: r.steps.map((text) => ({ text })),
  };
}

/** S21 Custom recipe form (DESIGN §15.5): a full page with Basics, Ingredients and Steps. */
export function RecipeFormPage() {
  const { id } = useParams();
  const existing = useRecipe(id ?? '', undefined);
  if (id && existing.isPending) {
    return (
      <div className={page.container}>
        <PageHeader title="Edit recipe" back />
        <LoadingState>
          <SkeletonRows count={6} leading={false} />
        </LoadingState>
      </div>
    );
  }
  if (id && (existing.error || !existing.data)) {
    return (
      <div className={page.container}>
        <PageHeader title="Edit recipe" back />
        <ErrorState title="Couldn't load this recipe" reason={errorMessage(existing.error)} onRetry={() => void existing.refetch()} />
      </div>
    );
  }
  if (id && existing.data && !existing.data.canEdit) {
    return (
      <div className={page.container}>
        <PageHeader title="Edit recipe" back />
        <ErrorState kind="forbidden" title="You don't have permission to do this." />
      </div>
    );
  }
  return <RecipeForm recipe={id ? existing.data : undefined} />;
}

function RecipeForm({ recipe }: { recipe?: Recipe }) {
  const navigate = useNavigate();
  const toast = useToast();
  const create = useCreateRecipe();
  const update = useUpdateRecipe();
  const uploadPhoto = useUploadRecipePhoto();
  const removePhoto = useRemoveRecipePhoto();
  const photo = usePhotoDraft(recipe?.imageUrl ?? null);
  const [pickerKeys, setPickerKeys] = useState<Record<number, number>>({});
  const form = useForm<Values>({ resolver: zodResolver(schema), mode: 'onTouched', defaultValues: recipe ? fromRecipe(recipe) : EMPTY });
  const { control, register, handleSubmit, formState, setValue, setError, watch, reset } = form;
  const ingredients = useFieldArray({ control, name: 'ingredients' });
  const steps = useFieldArray({ control, name: 'steps' });

  // The recipe refetches when the window gets focus again (after taking a photo, for one) and changes with the pantry.
  // Unsaved edits stay, with the version they are based on, until a save finds a newer one (API.md §14.3).
  const base = useRef(recipe);
  const { isDirty } = formState;
  useEffect(() => {
    if (!recipe || isDirty) return;
    base.current = recipe;
    reset(fromRecipe(recipe));
  }, [recipe, isDirty, reset]);

  const savePhoto = async (id: string): Promise<string | null> => {
    try {
      if (photo.file) {
        const res = await uploadPhoto.mutateAsync({ id, file: photo.file });
        if (res.warnings.some((w) => w.code === 'IMAGE_UPLOAD_FAILED')) throw new Error('upload');
      } else if (photo.removed && recipe?.imageUrl) {
        await removePhoto.mutateAsync(id);
      }
      return null;
    } catch (e) {
      return photo.file ? photoUploadMessage(e, 'recipe') : `Couldn't remove the photo. ${errorMessage(e)}`;
    }
  };

  const onSubmit = handleSubmit(
    async (v) => {
      const body: RecipeWrite = {
        name: v.name.trim(),
        description: v.description.trim() || null,
        cuisine: v.cuisine as Cuisine,
        diet: v.diet as Diet,
        mealTypes: v.mealTypes as MealType[],
        prepMinutes: Number(v.prepMinutes),
        difficulty: v.difficulty as Difficulty,
        servings: Number(v.servings),
        ingredients: v.ingredients.map((i) => ({ ingredientId: i.ingredientId, quantity: Number(i.amount), unit: i.unit as Unit, isEssential: i.isEssential })),
        steps: v.steps.map((s) => s.text.trim()),
      };
      try {
        const saved = recipe ? await update.mutateAsync({ id: recipe.id, ...body, version: (base.current ?? recipe).version }) : await create.mutateAsync(body);
        const done = recipe ? 'Recipe saved' : 'Recipe added';
        const photoProblem = await savePhoto(saved.id);
        if (photoProblem) toast.show({ message: `${done}. ${photoProblem}`, tone: 'info', duration: 6000 });
        else toast.show({ message: done, tone: 'success' });
        navigate(`/kitchen/recipes/${saved.id}`, { replace: true });
      } catch (e) {
        // Drop the edits so the latest version, which the query client is loading, can replace them.
        if (recipe && isApiError(e) && e.code === 'STALE_VERSION') {
          base.current = recipe;
          reset(fromRecipe(recipe));
        }
        if (!applyServerFieldErrors(e, setError)) toast.show({ message: errorMessage(e), tone: 'error' });
      }
    },
    () => {
      // Focus moves to the first invalid field (DESIGN §9.3); RHF handles registered inputs.
      requestAnimationFrame(() => document.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus());
    },
  );

  const errors = formState.errors;
  const errorCount = Object.keys(errors).length;
  const saving = create.isPending || update.isPending || uploadPhoto.isPending || removePhoto.isPending;
  const mealTypes = watch('mealTypes');

  return (
    <div className={page.container}>
      <PageHeader title={recipe ? 'Edit recipe' : 'New recipe'} back="/kitchen/recipes" />
      <form onSubmit={onSubmit} noValidate className={styles.form}>
        <FormErrorSummary count={formState.isSubmitted ? errorCount : 0} />

        <section aria-labelledby="basics" className={styles.section}>
          <SectionHeading id="basics" title="Basics" first />
          <TextField label="Recipe name" maxLength={100} {...register('name')} error={errors.name?.message} />
          <TextAreaField label="Short description" optional rows={2} maxLength={500} {...register('description')} error={errors.description?.message} />
          <div className={styles.pair}>
            <SelectField label="Cuisine" options={(Object.keys(CUISINE_LABELS) as Cuisine[]).map((c) => ({ value: c, label: CUISINE_LABELS[c] }))} {...register('cuisine')} />
            <SelectField label="Diet" options={(Object.keys(DIET_LONG_LABELS) as Diet[]).map((d) => ({ value: d, label: DIET_LONG_LABELS[d] }))} {...register('diet')} />
          </div>
          <FieldGroup legend="Meal" error={errors.mealTypes?.message}>
            <ChipGroup label="Meal">
              {(['BREAKFAST', 'LUNCH', 'DINNER', 'SNACK'] as MealType[]).map((m) => (
                <FilterChip
                  key={m}
                  label={MEAL_TYPE_LABELS[m]}
                  selected={mealTypes.includes(m)}
                  onToggle={() =>
                    setValue('mealTypes', mealTypes.includes(m) ? mealTypes.filter((x) => x !== m) : [...mealTypes, m], { shouldDirty: true, shouldValidate: formState.isSubmitted })
                  }
                />
              ))}
            </ChipGroup>
          </FieldGroup>
          <div className={styles.pair}>
            <TextField label="Prep time (minutes)" type="number" inputMode="numeric" min={1} max={600} {...register('prepMinutes')} error={errors.prepMinutes?.message} />
            <TextField label="Servings" type="number" inputMode="numeric" min={1} max={20} {...register('servings')} error={errors.servings?.message} />
          </div>
          <Controller
            control={control}
            name="difficulty"
            render={({ field }) => (
              <SegmentedControl<Difficulty>
                label="Difficulty"
                value={field.value as Difficulty}
                onChange={field.onChange}
                options={(['EASY', 'MEDIUM', 'HARD'] as Difficulty[]).map((d) => ({ value: d, label: DIFFICULTY_LABELS[d] }))}
              />
            )}
          />
        </section>

        <section aria-labelledby="ingredients-h" className={styles.section}>
          <SectionHeading id="ingredients-h" title="Ingredients" count={ingredients.fields.length} first />
          <p className="t-small t-secondary" style={{ margin: 0 }}>
            Mark an ingredient essential if the dish doesn't work without it. HOMI won't suggest the recipe when it's missing.
          </p>
          {errors.ingredients?.root?.message || errors.ingredients?.message ? (
            <p className={formStyles.error} role="alert">
              {errors.ingredients?.root?.message ?? errors.ingredients?.message}
            </p>
          ) : null}
          <ol className={styles.ingredientList}>
            {ingredients.fields.map((f, i) => {
              const row = watch(`ingredients.${i}`);
              const err = errors.ingredients?.[i];
              return (
                <li key={f.id} className={styles.ingredientRow}>
                  <div className={styles.ingredientHead}>
                    <span className="t-label">Ingredient {i + 1}</span>
                    <IconButton icon={X} label={`Remove ingredient ${i + 1}`} disabled={ingredients.fields.length === 1} onClick={() => ingredients.remove(i)} showTooltip={false} />
                  </div>
                  <IngredientPicker
                    key={pickerKeys[i] ?? 0}
                    label={`Ingredient ${i + 1}`}
                    hideLabel
                    initialQuery={row?.name ?? ''}
                    unitForNew={(row?.unit as Unit) ?? 'G'}
                    error={err?.ingredientId?.message}
                    onPick={(ing) => {
                      setValue(`ingredients.${i}.ingredientId`, ing.id, { shouldDirty: true, shouldValidate: true });
                      setValue(`ingredients.${i}.name`, ing.name);
                      setValue(`ingredients.${i}.unit`, ing.canonicalUnit);
                    }}
                  />
                  <Controller
                    control={control}
                    name={`ingredients.${i}.amount`}
                    render={({ field, fieldState }) => (
                      <NumberUnitField
                        label="Quantity"
                        amount={field.value}
                        onAmountChange={field.onChange}
                        onBlur={field.onBlur}
                        unit={row?.unit ?? 'G'}
                        onUnitChange={(u) => setValue(`ingredients.${i}.unit`, u, { shouldDirty: true })}
                        units={UNIT_OPTIONS}
                        error={fieldState.error?.message}
                      />
                    )}
                  />
                  <Controller
                    control={control}
                    name={`ingredients.${i}.isEssential`}
                    render={({ field }) => <Toggle write={false} label="Essential" checked={field.value} onChange={field.onChange} />}
                  />
                </li>
              );
            })}
          </ol>
          <div>
            <Button
              type="button"
              variant="secondary"
              icon={Plus}
              onClick={() => {
                ingredients.append({ ingredientId: '', name: '', amount: '', unit: 'G', isEssential: false });
                setPickerKeys((k) => ({ ...k, [ingredients.fields.length]: Date.now() }));
              }}
            >
              Add ingredient
            </Button>
          </div>
        </section>

        <section aria-labelledby="steps-h" className={styles.section}>
          <SectionHeading id="steps-h" title="Steps" count={steps.fields.length} first />
          {errors.steps?.root?.message || errors.steps?.message ? (
            <p className={formStyles.error} role="alert">
              {errors.steps?.root?.message ?? errors.steps?.message}
            </p>
          ) : null}
          <ol className={formStyles.steps}>
            {steps.fields.map((f, i) => (
              <li key={f.id} className={formStyles.stepRow}>
                <span className={formStyles.stepNumber} aria-hidden>
                  {i + 1}.
                </span>
                <TextAreaField label={`Step ${i + 1}`} hideLabel rows={2} maxLength={1000} {...register(`steps.${i}.text`)} error={errors.steps?.[i]?.text?.message} />
                <IconButton icon={ArrowUp} label={`Move step ${i + 1} up`} disabled={i === 0} onClick={() => steps.move(i, i - 1)} showTooltip={false} />
                <IconButton icon={ArrowDown} label={`Move step ${i + 1} down`} disabled={i === steps.fields.length - 1} onClick={() => steps.move(i, i + 1)} showTooltip={false} />
                <IconButton icon={X} label={`Remove step ${i + 1}`} disabled={steps.fields.length === 1} onClick={() => steps.remove(i)} showTooltip={false} />
              </li>
            ))}
          </ol>
          <div>
            <Button type="button" variant="secondary" icon={Plus} onClick={() => steps.append({ text: '' }, { shouldFocus: true })}>
              Add step
            </Button>
          </div>
        </section>

        <section aria-labelledby="photo-h" className={styles.section}>
          <SectionHeading id="photo-h" title="Photo" first />
          <PhotoField photo={photo} alt="Selected recipe photo" fit="cover" hideLegend />
        </section>

        <div className={styles.saveBar} data-action-bar>
          <Button type="button" variant="ghost" onClick={() => navigate(-1)} disabled={saving}>
            Cancel
          </Button>
          <Button type="submit" variant="primary" loading={saving}>
            {recipe ? 'Save recipe' : 'Add recipe'}
          </Button>
        </div>
      </form>
    </div>
  );
}
