import { useMemo, useState } from 'react';
import { Copy, Scale, ShoppingBasket, Trash2 } from 'lucide-react';
import type { IngredientCategory, ShoppingItem } from '@/api/contract';
import {
  Button,
  Checkbox,
  EmptyState,
  ErrorState,
  HomiTag,
  IconButton,
  ListContainer,
  ListRow,
  LoadingState,
  OverflowMenu,
  SectionHeading,
  SkeletonRows,
  useIsMobile,
  useToast,
} from '@/design-system';
import { page } from '@/app/layout/page';
import { IngredientPhoto } from '@/components/IngredientPhoto';
import { KitchenHeader } from '@/features/kitchen';
import { IngredientPicker } from '@/features/pantry';
import { errorMessage } from '@/lib/errors/messages';
import { INGREDIENT_CATEGORY_LABELS } from '@/lib/format/labels';
import { formatQty } from '@/lib/format/quantity';
import { highlightDomId, useHighlight } from '@/lib/hooks/useHighlight';
import { useLinger } from '@/lib/hooks/useLinger';
import { exportShoppingText, useAddShoppingItem, useDeleteShoppingItem, useShoppingItems, useUpdateShoppingItem } from '../api/queries';
import { RestockSheet } from '../components/RestockSheet';
import { ShoppingQuantitySheet } from '../components/ShoppingQuantitySheet';
import styles from '../components/shopping.module.css';

function itemName(i: ShoppingItem) {
  return i.ingredient?.name ?? i.customName ?? '';
}

/** Source label (DESIGN §7.12): "Low stock" or "For: Paneer Fried Rice". */
function sourceLabel(i: ShoppingItem): { text: string; reason: string } | null {
  const recipe = i.sources.find((s) => s.source === 'RECIPE' && s.recipeName);
  if (recipe) return { text: `For: ${recipe.recipeName}`, reason: `Added because ${recipe.recipeName} is planned.` };
  if (i.sources.some((s) => s.source === 'LOW_STOCK')) return { text: 'Low stock', reason: 'Added because it ran low in your pantry.' };
  return null;
}

/** S22 Shopping list (DESIGN §15.5). */
export function ShoppingPage() {
  const toast = useToast();
  const isMobile = useIsMobile();
  const items = useShoppingItems();
  const add = useAddShoppingItem();
  const update = useUpdateShoppingItem();
  const del = useDeleteShoppingItem();
  const [restockOpen, setRestockOpen] = useState(false);
  const [quantityFor, setQuantityFor] = useState<ShoppingItem | null>(null);
  const { held, hold, release } = useLinger<'buy'>();
  const [pickerKey, setPickerKey] = useState(0);
  const { highlightedId, highlight } = useHighlight();

  const { groups, basket, bought } = useMemo(() => {
    const list = items.data ?? [];
    // A ticked item stays in its category for a moment before it moves to the basket (DESIGN §11.3).
    const toBuy = list.filter((i) => !i.bought || held[i.id]);
    const byCat = new Map<IngredientCategory, ShoppingItem[]>();
    toBuy.forEach((i) => byCat.set(i.category, [...(byCat.get(i.category) ?? []), i]));
    return {
      groups: Array.from(byCat.entries())
        .map(([c, l]) => [c, l.sort((a, b) => itemName(a).localeCompare(itemName(b)))] as const)
        .sort((a, b) => INGREDIENT_CATEGORY_LABELS[a[0]].localeCompare(INGREDIENT_CATEGORY_LABELS[b[0]])),
      basket: list.filter((i) => i.bought && !held[i.id]),
      bought: list.filter((i) => i.bought),
    };
  }, [items.data, held]);

  const addItem = (body: { ingredientId?: string; customName?: string }) =>
    add.mutate(body, {
      onSuccess: (item) => {
        setPickerKey((k) => k + 1);
        highlight(item.id);
        toast.show({
          message: `Added ${itemName(item).toLowerCase()}`,
          tone: 'success',
          action: item.quantity ? undefined : { label: 'Set quantity', onAction: () => setQuantityFor(item) },
        });
      },
      onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }),
    });

  const fail = (e: unknown) => toast.show({ message: errorMessage(e), tone: 'error' });

  const setBought = (item: ShoppingItem, isBought: boolean) => {
    if (isBought) hold(item.id, 'buy');
    else release(item.id);
    update.mutate(
      { id: item.id, bought: isBought },
      {
        onSuccess: () => isBought && toast.show({ message: 'Marked done', tone: 'success', action: { label: 'Undo', isUndo: true, onAction: () => setBought(item, false) } }),
        onError: (e) => {
          release(item.id);
          fail(e);
        },
      },
    );
  };

  const remove = (item: ShoppingItem) =>
    del.mutate(item.id, {
      onSuccess: () =>
        toast.show({
          message: `Removed ${itemName(item).toLowerCase()}`,
          tone: 'success',
          action: {
            label: 'Undo',
            isUndo: true,
            onAction: () =>
              add.mutate(
                { ...(item.ingredient ? { ingredientId: item.ingredient.id } : { customName: itemName(item) }), quantity: item.quantity },
                { onSuccess: (restored) => highlight(restored.id), onError: fail },
              ),
          },
        }),
      onError: fail,
    });

  const copy = async () => {
    try {
      const text = await exportShoppingText();
      await navigator.clipboard.writeText(text);
      toast.show({ message: 'Shopping list copied', tone: 'success' });
    } catch (e) {
      toast.show({ message: errorMessage(e), tone: 'error' });
    }
  };

  const row = (i: ShoppingItem) => {
    const src = sourceLabel(i);
    const auto = i.sources.some((s) => s.isAutomatic);
    return (
      <ListRow
        key={i.id}
        id={highlightDomId(i.id)}
        highlighted={highlightedId === i.id}
        done={i.bought}
        leading={
          <Checkbox
            checked={i.bought}
            label={`${itemName(i)}${i.quantity ? `, ${formatQty(i.quantity)}` : ''}`}
            onChange={(isBought) => setBought(i, isBought)}
          />
        }
        media={<IngredientPhoto name={itemName(i)} category={i.category} />}
        title={itemName(i)}
        meta={[i.quantity ? formatQty(i.quantity) : null, src ? src.text : null, auto && src ? <HomiTag key="homi" reason={src.reason} /> : null]}
        trailing={
          <OverflowMenu
            label={`Options for ${itemName(i)}`}
            items={[
              { label: i.quantity ? 'Change quantity' : 'Set quantity', icon: Scale, onSelect: () => setQuantityFor(i) },
              { label: 'Remove from list', icon: Trash2, danger: true, write: true, onSelect: () => remove(i) },
            ]}
          />
        }
      />
    );
  };

  const empty = items.isSuccess && items.data.length === 0;
  const canCopy = !empty && groups.length > 0;

  return (
    <div className={page.container}>
      <KitchenHeader
        documentTitle="Shopping list"
        actions={isMobile ? null : <IconButton icon={Copy} label="Copy as text" disabled={!canCopy} onClick={() => void copy()} />}
        menuItems={[{ label: 'Copy as text', icon: Copy, hidden: !isMobile || !canCopy, onSelect: () => void copy() }]}
      />

      <div className={styles.add}>
        <IngredientPicker
          key={pickerKey}
          label="Add an item"
          placeholder="Add an item, e.g. milk"
          allowCreate={false}
          clearOnPick
          onPick={(ing) => addItem({ ingredientId: ing.id })}
          onEnterWithoutSelection={(text) => text.trim() && addItem({ customName: text.trim() })}
        />
        <p className="t-small t-secondary" style={{ margin: 'var(--space-1) 0 0' }}>
          Pick a suggestion, or press Enter to add anything else.
        </p>
      </div>

      {items.isPending ? (
        <LoadingState>
          <SkeletonRows count={6} />
        </LoadingState>
      ) : items.error ? (
        <ErrorState title="Couldn't load the shopping list" reason={errorMessage(items.error)} onRetry={() => void items.refetch()} />
      ) : empty ? (
        <EmptyState
          icon={ShoppingBasket}
          title="Your shopping list is empty."
          description="HOMI adds items here when stock runs low or a planned meal needs them."
          action={
            <Button variant="primary" onClick={() => document.querySelector<HTMLInputElement>('[role="combobox"]')?.focus()}>
              Add item
            </Button>
          }
        />
      ) : (
        <>
          {groups.map(([cat, list], i) => (
            <section key={cat} className={styles.group} aria-labelledby={`shop-${cat}`}>
              <SectionHeading id={`shop-${cat}`} title={INGREDIENT_CATEGORY_LABELS[cat]} count={list.length} first={i === 0} />
              <ListContainer>{list.map(row)}</ListContainer>
            </section>
          ))}
          {basket.length ? (
            <section className={styles.group} aria-labelledby="in-basket">
              <SectionHeading id="in-basket" title="In basket" count={basket.length} first={!groups.length} />
              <ListContainer>{basket.map(row)}</ListContainer>
            </section>
          ) : null}
          {bought.length ? (
            <div className={styles.doneBar} data-action-bar>
              <Button variant="primary" size="lg" fullWidth onClick={() => setRestockOpen(true)}>
                Done shopping ({bought.length})
              </Button>
            </div>
          ) : null}
        </>
      )}
      <ShoppingQuantitySheet item={quantityFor} onClose={() => setQuantityFor(null)} />
      <RestockSheet items={bought} open={restockOpen} onOpenChange={setRestockOpen} />
    </div>
  );
}
