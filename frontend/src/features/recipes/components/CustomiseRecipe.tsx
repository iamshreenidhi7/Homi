import type { Diet, Recipe, RecipeExtra, RecipeExtraOption } from '@/api/contract';
import { FieldGroup } from '@/components/forms/FieldGroup';
import { Button, ChipGroup, FilterChip, QuantityStepper, QuickPickChip, SectionHeading, useToast } from '@/design-system';
import { useHousehold } from '@/features/household';
import { SPICE_LEVEL_LABELS } from '@/lib/format/labels';
import { formatQuantity } from '@/lib/format/quantity';
import type { RecipeChoices } from '../api/queries';
import { MAX_EXTRAS, MAX_SERVINGS } from '../choices';
import styles from './recipes.module.css';

const GROUPS: { kind: RecipeExtraOption['kind']; legend: string }[] = [
  { kind: 'PROTEIN', legend: 'Extra protein' },
  { kind: 'VEGETABLE', legend: 'Extra veggies' },
  { kind: 'TOPPING', legend: 'Extra toppings' },
];

/** From the strictest diet to the least strict one; each includes the ones before it. */
const DIETS: Diet[] = ['VEGAN', 'VEGETARIAN', 'EGGETARIAN', 'NON_VEGETARIAN'];

interface CustomiseRecipeProps {
  recipe: Recipe;
  choices: RecipeChoices;
  onChange: (choices: RecipeChoices) => void;
}

/** "Make it yours" on the recipe page: servings, spice level and extras (DESIGN §15.5 S17, FR-COOK-08, FR-COOK-13). */
export function CustomiseRecipe({ recipe, choices, onChange }: CustomiseRecipeProps) {
  const toast = useToast();
  const household = useHousehold();
  const preference = household.data?.dietaryPreference;
  const extras = choices.extras ?? [];
  const spiceLevel = choices.spiceLevel ?? 'REGULAR';
  // An extra already chosen stays visible, so it can be removed.
  const offered = recipe.options.extras.filter((o) => !preference || extras.includes(o.extra) || DIETS.indexOf(o.diet) <= DIETS.indexOf(preference));
  const customised = Boolean(choices.servings || choices.spiceLevel || extras.length);

  const toggle = (extra: RecipeExtra) => {
    if (!extras.includes(extra) && extras.length >= MAX_EXTRAS) {
      toast.show({ message: `You can add up to ${MAX_EXTRAS} extras`, tone: 'info' });
      return;
    }
    onChange({ ...choices, extras: extras.includes(extra) ? extras.filter((e) => e !== extra) : [...extras, extra] });
  };

  return (
    <section aria-labelledby="customise" className={styles.form}>
      <SectionHeading
        id="customise"
        title="Make it yours"
        first
        action={
          customised ? (
            <Button variant="ghost" size="sm" onClick={() => onChange({})}>
              Reset
            </Button>
          ) : undefined
        }
      />
      <FieldGroup legend="Servings">
        <div>
          <QuantityStepper
            value={choices.servings ?? recipe.servings}
            onChange={(servings) => onChange({ ...choices, servings: servings === recipe.servings ? undefined : servings })}
            step={1}
            min={1}
            max={MAX_SERVINGS}
            itemName="servings"
            format={(v) => `${v} ${v === 1 ? 'serving' : 'servings'}`}
          />
        </div>
      </FieldGroup>
      {recipe.options.spiceLevels.length ? (
        <FieldGroup legend="Spice level">
          <ChipGroup label="Spice level">
            {recipe.options.spiceLevels.map((level) => (
              <QuickPickChip key={level} label={SPICE_LEVEL_LABELS[level]} current={spiceLevel === level} onPick={() => onChange({ ...choices, spiceLevel: level === 'REGULAR' ? undefined : level })} />
            ))}
          </ChipGroup>
        </FieldGroup>
      ) : null}
      {GROUPS.map(({ kind, legend }) => {
        const options = offered.filter((o) => o.kind === kind);
        return options.length ? (
          <FieldGroup key={kind} legend={legend} helper="Amounts are for one serving.">
            <ChipGroup label={legend}>
              {options.map((o) => (
                <FilterChip key={o.extra} label={`${o.ingredient.name} · ${formatQuantity(o.amountPerServing, o.unit)}`} selected={extras.includes(o.extra)} onToggle={() => toggle(o.extra)} />
              ))}
            </ChipGroup>
          </FieldGroup>
        ) : null;
      })}
    </section>
  );
}
