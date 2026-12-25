import type { ReactNode } from 'react';
import type { ClothingItem, OutfitOption } from '@/api/contract';
import { Badge, Card, ProgressBar } from '@/design-system';
import { STYLE_ASPECT_LABELS } from '@/lib/format/labels';
import { ClothingPhoto } from './ClothingPhoto';
import { itemName } from './itemName';
import { OutfitExtras } from './OutfitExtras';
import { ProsAndCons } from './ProsAndCons';
import { MAX_ACCESSORIES } from './outfitPieces';
import { useOutfitExtras } from './useOutfitExtras';
import styles from './wardrobe.module.css';

/**
 * One outfit option: the clothes, how well it suits the occasion and the weather, pros and cons, and what can be added
 * (DESIGN §7.12, S26). `actions` gets the clothes with the user's own additions.
 */
export function OutfitOptionCard({ option, actions }: { option: OutfitOption; actions: (items: ClothingItem[]) => ReactNode }) {
  const { items, toggle, isChosen, isChanged, isFull } = useOutfitExtras(option);
  const names = items.map(itemName).join(', ');
  return (
    <Card as="li" className={styles.optionCard}>
      <div className={styles.optionHead}>
        <h3 className="t-h3">{option.title}</h3>
        <Badge tone={option.score >= 75 ? 'success' : option.score >= 50 ? 'info' : 'attention'}>{option.score}% match</Badge>
      </div>
      <div className={styles.outfitPhotos} role="img" aria-label={`Outfit: ${names}`}>
        {items.map((i) => (
          <ClothingPhoto key={i.id} item={i} size={24} />
        ))}
      </div>
      <p className="t-small" style={{ margin: 0 }}>
        {names}
      </p>
      <dl className={styles.aspects}>
        {option.aspects.map((a) => (
          <div key={a.aspect}>
            <dt className="t-caption">{STYLE_ASPECT_LABELS[a.aspect]}</dt>
            <dd>
              <ProgressBar label={STYLE_ASPECT_LABELS[a.aspect]} value={a.score} />
            </dd>
          </div>
        ))}
      </dl>
      <ProsAndCons pros={option.pros} cons={option.cons} />
      <OutfitExtras title="Layers you can add" extras={option.extras.filter((e) => e.category === 'OUTERWEAR')} isChosen={isChosen} onToggle={toggle} />
      <OutfitExtras title="Accessories you can add" extras={option.extras.filter((e) => e.category === 'ACCESSORY')} isChosen={isChosen} onToggle={toggle} />
      <p className="t-small t-secondary" role="status" style={{ margin: 0 }}>
        {isFull ? `An outfit can have up to ${MAX_ACCESSORIES} accessories. Take one off first.` : isChanged ? 'You changed this outfit. The match, pros and cons are for the original.' : null}
      </p>
      <div className={styles.outfitActions}>{actions(items)}</div>
    </Card>
  );
}
