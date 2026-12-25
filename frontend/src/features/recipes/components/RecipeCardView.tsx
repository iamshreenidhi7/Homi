import { Hourglass } from 'lucide-react';
import type { RecipeCard } from '@/api/contract';
import { Badge, Card, MatchMeter } from '@/design-system';
import { CUISINE_LABELS, DIET_LABELS, DIFFICULTY_LABELS } from '@/lib/format/labels';
import { formatDuration } from '@/lib/format/time';
import { NutritionLine } from './Nutrition';
import { RecipeImage } from './RecipeImage';
import styles from './recipes.module.css';

/** Recipe card (DESIGN §7.12): image, name, "Thai · 25 min · Easy · Veg", nutrition for one serving, match meter. */
export function RecipeCardView({ recipe }: { recipe: RecipeCard }) {
  return (
    <Card as="li" to={`/kitchen/recipes/${recipe.id}`} linkLabel={`${recipe.name}, ${recipe.matchScore}% match`}>
      <div className={styles.card}>
        <div className={styles.imageWrap}>
          <RecipeImage imageUrl={recipe.imageUrl} cuisine={recipe.cuisine} name={recipe.name} />
          {recipe.usesExpiringItems ? (
            <span className={styles.imageBadge}>
              <Badge tone="attention" icon={Hourglass}>
                Uses expiring items
              </Badge>
            </span>
          ) : null}
        </div>
        <h3 className={`t-h3 ${styles.name}`}>{recipe.name}</h3>
        <p className={styles.meta}>
          {CUISINE_LABELS[recipe.cuisine]} · {formatDuration(recipe.prepMinutes)} · {DIFFICULTY_LABELS[recipe.difficulty]} · {DIET_LABELS[recipe.diet]}
        </p>
        <NutritionLine nutrition={recipe.nutrition} />
        <MatchMeter score={recipe.matchScore} missingEssential={recipe.missingEssential} />
      </div>
    </Card>
  );
}
