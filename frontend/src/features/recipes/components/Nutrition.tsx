import { Flame } from 'lucide-react';
import type { Nutrition } from '@/api/contract';
import { Badge, SectionHeading } from '@/design-system';
import { NUTRITION_BENEFIT_LABELS } from '@/lib/format/labels';
import { formatNumber } from '@/lib/format/quantity';
import styles from './recipes.module.css';

const CARD_BENEFITS = 2;

/** On a recipe card: "420 kcal · 24 g protein" for one serving, and what it is good for (FR-COOK-12). */
export function NutritionLine({ nutrition }: { nutrition: Nutrition | null }) {
  if (!nutrition) return null;
  return (
    <div className={styles.nutritionLine}>
      <p className={styles.kcal}>
        <Flame size={16} strokeWidth={1.75} aria-hidden />
        <span>
          <strong>{nutrition.calories} kcal</strong> · {formatNumber(Math.round(nutrition.proteinG))} g protein
          <span className="visually-hidden"> per serving</span>
        </span>
      </p>
      {nutrition.benefits.length ? (
        <ul className={styles.benefits} aria-label="Good to know">
          {nutrition.benefits.slice(0, CARD_BENEFITS).map((b) => (
            <li key={b}>
              <Badge tone="success">{NUTRITION_BENEFIT_LABELS[b].label}</Badge>
            </li>
          ))}
        </ul>
      ) : null}
    </div>
  );
}

/** On the recipe page: every value for one serving, and what each benefit means. */
export function NutritionPanel({ nutrition }: { nutrition: Nutrition | null }) {
  if (!nutrition) return null;
  const facts: [string, string][] = [
    ['Calories', `${nutrition.calories} kcal`],
    ['Protein', `${formatNumber(nutrition.proteinG)} g`],
    ['Carbs', `${formatNumber(nutrition.carbsG)} g`],
    ['Fat', `${formatNumber(nutrition.fatG)} g`],
    ['Fibre', `${formatNumber(nutrition.fibreG)} g`],
    ['Iron', `${formatNumber(nutrition.ironMg)} mg`],
    ['Calcium', `${nutrition.calciumMg} mg`],
    ['Vitamin C', `${nutrition.vitaminCMg} mg`],
  ];
  return (
    <section aria-labelledby="nutrition" className={styles.nutrition}>
      <SectionHeading id="nutrition" title="Nutrition per serving" first />
      <dl className={styles.facts}>
        {facts.map(([name, value]) => (
          <div key={name}>
            <dt>{name}</dt>
            <dd>{value}</dd>
          </div>
        ))}
      </dl>
      {nutrition.benefits.length ? (
        <ul className={styles.benefitList} aria-label="Benefits">
          {nutrition.benefits.map((b) => (
            <li key={b}>
              <Badge tone="success">{NUTRITION_BENEFIT_LABELS[b].label}</Badge>
              <span className="t-small t-secondary">{NUTRITION_BENEFIT_LABELS[b].why}</span>
            </li>
          ))}
        </ul>
      ) : null}
      <p className="t-small t-secondary" style={{ margin: 0 }}>
        {nutrition.isComplete ? 'Estimated from the ingredients.' : "Estimated from the ingredients HOMI knows. Some have no nutrition data, so the real values are higher."}
      </p>
    </section>
  );
}
