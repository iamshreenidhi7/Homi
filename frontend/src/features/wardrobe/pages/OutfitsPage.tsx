import { useState } from 'react';
import { Bookmark, Shirt, Shuffle, Sparkles } from 'lucide-react';
import type { ClothingCategory, ClothingColour, ClothingItem, Occasion, OutfitOption, OutfitOptionsRequest, StylePriority } from '@/api/contract';
import { Button, ChipRow, EmptyState, ErrorState, FilterChip, LoadingState, SegmentedControl, SelectField, SkeletonCards, TextField, useToast } from '@/design-system';
import { page } from '@/app/layout/page';
import { useToday } from '@/app/hooks/useToday';
import { useActionResult } from '@/lib/actions/useActionResult';
import { useSuggestionToasts } from '@/lib/actions/useSuggestions';
import { errorMessage } from '@/lib/errors/messages';
import { addDays, formatRelativeDate } from '@/lib/format/dates';
import { COLOUR_LABELS, OCCASION_LABELS, STYLE_PRIORITY_LABELS } from '@/lib/format/labels';
import { useSessionState } from '@/lib/hooks/useSessionState';
import { useOutfitOptions, useSaveOutfit, useWearOutfit } from '../api/queries';
import { AddClothesSheet } from '../components/AddClothesSheet';
import { OutfitCarousel } from '../components/OutfitCarousel';
import { OutfitOptionCard } from '../components/OutfitOptionCard';
import { WardrobeHeader } from '../components/WardrobeHeader';
import { WeatherPanel } from '../components/WeatherPanel';
import { WorthAdding } from '../components/WorthAdding';
import styles from '../components/wardrobe.module.css';

const OCCASIONS = Object.keys(OCCASION_LABELS) as Occasion[];
const PRIORITIES = Object.keys(STYLE_PRIORITY_LABELS) as StylePriority[];
const DAYS_AHEAD = 14;
const MAX_SHUFFLE = 20;

/**
 * S26 Outfit options (DESIGN §15.6, ADR 0032). The user types what they need; the controls below show what HOMI
 * understood and change it. The occasion decides first, then the forecast of their city and how fresh the clothes are.
 */
export function OutfitsPage() {
  const today = useToday();
  const toast = useToast();
  const showResult = useActionResult();
  const showSuggestions = useSuggestionToasts();
  const [text, setText] = useSessionState('outfits.text', '');
  const [request, setRequest] = useSessionState<OutfitOptionsRequest>('outfits.request', {});
  const [adding, setAdding] = useState<{ open: boolean; category: ClothingCategory | null }>({ open: false, category: null });
  const query = useOutfitOptions(request);
  const wear = useWearOutfit();
  const save = useSaveOutfit();
  const data = query.data;
  const understood = data?.understood;

  /** Touching a control keeps everything understood so far, so the words no longer decide. */
  const change = (patch: Partial<OutfitOptionsRequest>) => {
    if (!understood) return;
    setRequest({ occasion: understood.occasion, date: understood.date, priorities: understood.priorities, colour: understood.colour, ...patch });
  };
  const openAdd = (category: ClothingCategory | null) => setAdding({ open: true, category });
  const ids = (items: ClothingItem[]) => items.map((i) => i.id);
  const keyOf = (o: OutfitOption) => ids(o.items).join('-');
  const onError = (e: Error) => toast.show({ message: errorMessage(e), tone: 'error' });

  const onWear = (items: ClothingItem[], occasion: Occasion) =>
    wear.mutate(
      { clothingItemIds: ids(items), occasion },
      {
        onSuccess: (r) => {
          // One toast at a time (DESIGN §7.19): R10's "Iron outfit" offer (J7 step 5) replaces the plain confirmation.
          if (r.linkedChanges || r.warnings.length || !r.suggestions.length) showResult(r, 'Have a good day');
          showSuggestions(r.suggestions);
        },
        onError,
      },
    );

  return (
    <div className={page.container}>
      <WardrobeHeader documentTitle="Outfits" />
      <form
        className={styles.ask}
        onSubmit={(e) => {
          e.preventDefault();
          setRequest(text.trim() ? { text: text.trim() } : {});
        }}
      >
        <TextField label="What are you dressing for?" placeholder="e.g. Office party tomorrow, something red and comfy" maxLength={200} value={text} onChange={(e) => setText(e.target.value)} />
        <Button type="submit" variant="primary" icon={Sparkles} loading={query.isFetching && Boolean(request.text)}>
          Get outfits
        </Button>
      </form>

      {query.isPending ? (
        <LoadingState>
          <div style={{ marginTop: 'var(--space-4)' }}>
            <SkeletonCards count={3} imageRatio="1 / 1" />
          </div>
        </LoadingState>
      ) : !data || !understood ? (
        <ErrorState title="Couldn't get outfit ideas" reason={errorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : (
        <>
          <WeatherPanel city={data.city} weather={data.weather} date={understood.date} />
          <div className={styles.controls}>
            {understood.occasionGuessed ? (
              <p className="t-small" role="status" style={{ margin: 0 }}>
                HOMI couldn't tell the occasion from your words, so these are for {OCCASION_LABELS[understood.occasion].toLowerCase()}. Pick the right one here.
              </p>
            ) : null}
            <SegmentedControl<Occasion> label="Occasion" value={understood.occasion} onChange={(occasion) => change({ occasion })} options={OCCASIONS.map((o) => ({ value: o, label: OCCASION_LABELS[o] }))} />
            <ChipRow label="What matters">
              {PRIORITIES.map((p) => (
                <FilterChip
                  key={p}
                  label={STYLE_PRIORITY_LABELS[p]}
                  selected={understood.priorities.includes(p)}
                  onToggle={() => change({ priorities: understood.priorities.includes(p) ? understood.priorities.filter((x) => x !== p) : [...understood.priorities, p] })}
                />
              ))}
            </ChipRow>
            <div className={styles.selects}>
              <SelectField
                label="Day"
                value={understood.date}
                onChange={(e) => change({ date: e.target.value })}
                options={Array.from({ length: DAYS_AHEAD + 1 }, (_, i) => addDays(today, i)).map((d) => ({ value: d, label: formatRelativeDate(d, today) }))}
              />
              <SelectField
                label="Colour"
                value={understood.colour ?? ''}
                onChange={(e) => change({ colour: (e.target.value || null) as ClothingColour | null })}
                options={[{ value: '', label: 'Any colour' }, ...(Object.keys(COLOUR_LABELS) as ClothingColour[]).map((c) => ({ value: c, label: COLOUR_LABELS[c] }))]}
              />
            </div>
          </div>

          {data.options.length ? (
            <>
              <h2 className="visually-hidden">Outfit options</h2>
              <OutfitCarousel key={JSON.stringify(request)} label="Outfit ideas" live>
                {data.options.map((o) => (
                  <OutfitOptionCard
                    key={keyOf(o)}
                    option={o}
                    actions={(items) => (
                      <>
                        {understood.date === today ? (
                          <Button variant="primary" write loading={wear.isPending && wear.variables?.clothingItemIds.join() === ids(items).join()} onClick={() => onWear(items, understood.occasion)}>
                            Wear today
                          </Button>
                        ) : null}
                        <Button
                          variant="ghost"
                          icon={Bookmark}
                          write
                          onClick={() => save.mutate({ clothingItemIds: ids(items), occasion: understood.occasion }, { onSuccess: () => toast.show({ message: 'Outfit saved', tone: 'success' }), onError })}
                        >
                          Save
                        </Button>
                      </>
                    )}
                  />
                ))}
              </OutfitCarousel>
              <div style={{ marginTop: 'var(--space-4)' }}>
                <Button variant="secondary" icon={Shuffle} loading={query.isFetching} onClick={() => setRequest((r) => ({ ...r, shuffle: ((r.shuffle ?? 0) + 1) % (MAX_SHUFFLE + 1) }))}>
                  Show other options
                </Button>
              </div>
            </>
          ) : (
            <EmptyState
              icon={Shirt}
              title={`No complete outfit for ${OCCASION_LABELS[understood.occasion].toLowerCase()} yet.`}
              description={data.gaps.length ? 'Add one of the pieces below and HOMI can put an outfit together.' : 'Add more clothes and HOMI can put an outfit together.'}
              action={
                <Button variant="primary" onClick={() => openAdd(data.missingCategories[0] ?? null)}>
                  Upload item
                </Button>
              }
            />
          )}
          <WorthAdding gaps={data.gaps} onAdd={openAdd} />
        </>
      )}
      <AddClothesSheet open={adding.open} category={adding.category} onOpenChange={(open) => setAdding((a) => ({ ...a, open }))} />
    </div>
  );
}
