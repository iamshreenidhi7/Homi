import { InlineError, SkeletonBlock } from '@/design-system';
import { useToday } from '@/app/hooks/useToday';
import { ClothingPhoto, itemName, useOutfitOptions } from '@/features/wardrobe';
import { OCCASION_LABELS } from '@/lib/format/labels';
import { DashCard } from './DashCard';
import styles from './dashboard.module.css';

/** HOMI's best outfit for today's usual occasion and the forecast. */
export function OutfitOfTheDayCard() {
  const today = useToday();
  const ideas = useOutfitOptions({ date: today });
  const best = ideas.data?.options[0];
  return (
    <DashCard id="outfit-h" title="Outfit for the day" link={best || !ideas.data ? { to: '/wardrobe/outfits', label: 'See outfits' } : { to: '/wardrobe', label: 'Open Wardrobe' }}>
      {ideas.isPending ? (
        <SkeletonBlock height={120} />
      ) : ideas.error && !ideas.data ? (
        <InlineError message="Couldn't load an outfit idea." onRetry={() => void ideas.refetch()} />
      ) : best && ideas.data ? (
        <>
          <ul className={styles.outfit}>
            {best.items.map((i) => (
              <li key={i.id}>
                <ClothingPhoto item={i} size={24} />
                <span className="t-small">{itemName(i)}</span>
              </li>
            ))}
          </ul>
          <p className="t-small t-secondary" style={{ margin: 0 }}>
            {[OCCASION_LABELS[ideas.data.understood.occasion], ...best.pros.slice(0, 2)].join(' · ')}
          </p>
        </>
      ) : (
        <p className="t-small t-secondary" style={{ margin: 0 }}>
          Add a few more clothes and HOMI can put an outfit together each day.
        </p>
      )}
    </DashCard>
  );
}
