import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { Lightbulb, Luggage, Shuffle, Trash2 } from 'lucide-react';
import type { BagSize, ClothingCategory, Occasion, Trip, TripDay, TripUpdate } from '@/api/contract';
import {
  Badge, Banner, Button, Card, Checkbox, ChipGroup, ConfirmDialog, ErrorState, LoadingState, OverflowMenu, PageHeader, ProgressBar, QuickPickChip, SectionHeading, SegmentedControl, SelectField, SkeletonRows, useToast,
} from '@/design-system';
import { page } from '@/app/layout/page';
import { errorMessage } from '@/lib/errors/messages';
import { formatLongDate, formatShortDate, weekdayShort } from '@/lib/format/dates';
import { BAG_LABELS, OCCASION_LABELS } from '@/lib/format/labels';
import { useDeleteTrip, usePackItem, useTrip, useUpdateTrip } from '../api/queries';
import { AddClothesSheet } from '../components/AddClothesSheet';
import { ChangePiecesSheet } from '../components/ChangePiecesSheet';
import { ClothingPhoto } from '../components/ClothingPhoto';
import { itemName } from '../components/itemName';
import { ProsAndCons } from '../components/ProsAndCons';
import { WEATHER_ICONS, weatherText } from '../components/weather';
import { WorthAdding } from '../components/WorthAdding';
import styles from '../components/wardrobe.module.css';

/** S35 Trip: an outfit for each day, and one bag that covers them all (ADR 0032). */
export function TripPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const toast = useToast();
  const query = useTrip(id);
  const update = useUpdateTrip(id);
  const pack = usePackItem(id);
  const del = useDeleteTrip();
  const [confirming, setConfirming] = useState(false);
  const [adding, setAdding] = useState<{ open: boolean; category: ClothingCategory | null }>({ open: false, category: null });
  const [changing, setChanging] = useState<TripDay | null>(null);
  const trip = query.data;
  const onError = (e: Error) => toast.show({ message: errorMessage(e), tone: 'error' });
  const tick = (itemKey: string, packed: boolean) => pack.mutate({ itemKey, packed }, { onError });
  const change = (changes: TripUpdate, onSuccess?: () => void) => update.mutate(changes, { onSuccess, onError });

  return (
    <div className={page.container}>
      <PageHeader
        title={trip ? `Trip to ${trip.city.name}` : 'Trip'}
        subtitle={trip ? `${formatShortDate(trip.startsOn)} to ${formatShortDate(trip.endsOn)}` : undefined}
        back="/wardrobe/travel"
        actions={trip ? <OverflowMenu label="More actions for this trip" items={[{ label: 'Delete trip', icon: Trash2, danger: true, onSelect: () => setConfirming(true) }]} /> : undefined}
      />
      {query.isPending ? (
        <LoadingState>
          <SkeletonRows count={6} />
        </LoadingState>
      ) : !trip ? (
        <ErrorState title="Couldn't load this trip" reason={errorMessage(query.error)} onRetry={() => void query.refetch()} />
      ) : (
        <>
        {trip.packed ? (
          <div className={styles.packed}>
            <Banner icon={Luggage}>Your suitcase is packed. The outfits stay as they are, even if the forecast changes.</Banner>
            <Button variant="secondary" write loading={update.isPending} onClick={() => change({ packed: false })}>
              Unpack to make changes
            </Button>
          </div>
        ) : null}
        <div className={styles.trip} aria-busy={update.isPending}>
          <section aria-labelledby="days">
            <SectionHeading id="days" title="Day by day" first />
            <ol className={styles.days}>
              {trip.days.map((d, i) => (
                <DayCard
                  key={d.date}
                  day={d}
                  disabled={update.isPending}
                  isPacked={trip.packed}
                  onOccasion={(occasion) => change({ dayOccasions: trip.days.map((x, j) => (i === j ? occasion : x.occasion)) })}
                  onChangePieces={() => setChanging(d)}
                />
              ))}
            </ol>
          </section>
          <section aria-labelledby="bag">
            <SectionHeading id="bag" title="Your bag" first />
            <PackingList trip={trip} onTick={tick} onChange={change} loading={update.isPending} />
          </section>
          {trip.packed ? null : <WorthAdding gaps={trip.gaps} onAdd={(category) => setAdding({ open: true, category })} />}
        </div>
        </>
      )}
      {changing ? (
        <ChangePiecesSheet
          day={changing}
          loading={update.isPending}
          onClose={() => setChanging(null)}
          onSave={(clothingItemIds) => change({ dayOutfit: { date: changing.date, clothingItemIds } }, () => setChanging(null))}
        />
      ) : null}
      <AddClothesSheet open={adding.open} category={adding.category} onOpenChange={(open) => setAdding((a) => ({ ...a, open }))} />
      <ConfirmDialog
        open={confirming}
        onOpenChange={setConfirming}
        title={`Delete the trip to ${trip?.city.name ?? 'this city'}?`}
        description="The day plan and packing list are deleted. Your clothes stay."
        confirmLabel="Delete trip"
        tone="danger"
        write
        loading={del.isPending}
        onConfirm={() => del.mutate(id, { onSuccess: () => navigate('/wardrobe/travel', { replace: true }), onError })}
      />
    </div>
  );
}

interface DayCardProps {
  day: TripDay;
  disabled: boolean;
  isPacked: boolean;
  onOccasion: (occasion: Occasion) => void;
  onChangePieces: () => void;
}

function DayCard({ day, disabled, isPacked, onOccasion, onChangePieces }: DayCardProps) {
  const Icon = day.weather ? WEATHER_ICONS[day.weather.condition] : null;
  const names = day.outfit?.items.map(itemName).join(', ');
  return (
    <Card as="li" className={styles.optionCard}>
      <div className={styles.optionHead}>
        <h3 className="t-h3">{formatLongDate(day.date)}</h3>
        {day.chosen ? <Badge tone="info">Your pick</Badge> : null}
      </div>
      {day.weather && Icon ? (
        <p className={`t-small t-secondary ${styles.dayWeather}`}>
          <Icon size={20} strokeWidth={1.5} aria-hidden />
          <span>
            {weatherText(day.weather)}
            {day.weather.source === 'TYPICAL' ? ' (as on this day last year; the forecast comes two weeks before)' : ''}
          </span>
        </p>
      ) : (
        <p className="t-small t-secondary" style={{ margin: 0 }}>
          No forecast for this day right now.
        </p>
      )}
      <SelectField
        label={`Plan for ${weekdayShort(day.date)}`}
        value={day.occasion}
        disabled={disabled || isPacked}
        onChange={(e) => onOccasion(e.target.value as Occasion)}
        options={(Object.keys(OCCASION_LABELS) as Occasion[]).map((o) => ({ value: o, label: OCCASION_LABELS[o] }))}
      />
      {day.outfit ? (
        <>
          <div className={styles.outfitPhotos} role="img" aria-label={`Outfit: ${names}`}>
            {day.outfit.items.map((i) => (
              <ClothingPhoto key={i.id} item={i} size={24} />
            ))}
          </div>
          <p className="t-small" style={{ margin: 0 }}>
            {names}
          </p>
          {day.outfit.items.some((i) => i.category === 'FOOTWEAR') ? null : (
            <p className="t-small t-attention" style={{ margin: 0 }}>
              No shoes for this day.
            </p>
          )}
          <details className={styles.why}>
            <summary>Pros and cons</summary>
            <ProsAndCons pros={day.outfit.pros} cons={day.outfit.cons} />
          </details>
        </>
      ) : (
        <p className="t-small t-attention" style={{ margin: 0 }}>
          {isPacked ? 'Nothing packed for this day.' : 'No full outfit for this day from the clothes coming along.'}
        </p>
      )}
      {isPacked ? null : (
        <Button variant="secondary" icon={Shuffle} write disabled={disabled} aria-label={`Change pieces for ${formatLongDate(day.date)}`} onClick={onChangePieces}>
          Change pieces
        </Button>
      )}
    </Card>
  );
}

interface PackingListProps {
  trip: Trip;
  loading: boolean;
  onTick: (key: string, packed: boolean) => void;
  onChange: (changes: TripUpdate, onSuccess?: () => void) => void;
}

function PackingList({ trip, loading, onTick, onChange }: PackingListProps) {
  const [finishing, setFinishing] = useState(false);
  const isPacked = (key: string) => trip.packedKeys.includes(key);
  const toPack = trip.clothes.filter((c) => !c.wornInTransit);
  const keys = [...toPack.map((c) => c.key), ...trip.essentials.map((e) => e.key)];
  const packed = keys.filter(isPacked).length;
  const left = keys.length - packed;
  const leftOutIds = trip.leftOut.map((i) => i.id);
  const finish = () => onChange({ packed: true, packedKeys: keys }, () => setFinishing(false));
  const isTooFull = trip.spaceUsed > trip.capacity;
  return (
    <Card className={styles.optionCard}>
      {trip.packed ? (
        <p style={{ margin: 0 }}>{BAG_LABELS[trip.bag]}</p>
      ) : (
        <SegmentedControl<BagSize> label="Bag" value={trip.bag} onChange={(bag) => onChange({ bag })} options={(Object.keys(BAG_LABELS) as BagSize[]).map((b) => ({ value: b, label: BAG_LABELS[b] }))} />
      )}
      <div>
        <div className={styles.optionHead}>
          <span className="t-small">Space used by clothes</span>
          <Badge tone={isTooFull ? 'danger' : 'success'}>{isTooFull ? 'Too full' : 'Fits'}</Badge>
        </div>
        <ProgressBar label="Space used by clothes" value={Math.min(100, Math.round((trip.spaceUsed / trip.capacity) * 100))} />
      </div>
      {trip.tips.length ? (
        <ul className={styles.tips} aria-label="Tips">
          {trip.tips.map((t) => (
            <li key={t}>
              <Lightbulb size={16} strokeWidth={1.75} aria-hidden />
              {t}
            </li>
          ))}
        </ul>
      ) : null}
      <p className="t-strong" style={{ margin: 0 }} role="status">
        {packed} of {keys.length} packed
      </p>
      <h3 className="t-h3">Clothes</h3>
      {trip.clothes.length ? (
        <ul className={styles.packing} aria-label="Clothes to pack">
          {trip.clothes.map((c) => {
            const name = itemName(c.item);
            const days = c.wornDates.map(weekdayShort).join(', ');
            return (
              <li key={c.key}>
                {c.wornInTransit ? <span className={styles.packingSpacer} /> : <Checkbox label={`Pack ${name}`} checked={isPacked(c.key)} onChange={(v) => onTick(c.key, v)} />}
                <div className={styles.packingPhoto}>
                  <ClothingPhoto item={c.item} size={20} />
                </div>
                <div className={styles.weatherText}>
                  <span>{name}</span>
                  <span className="t-small t-secondary">{c.wornInTransit ? `Wear it on the way · ${days}` : `For ${days}`}</span>
                </div>
                {trip.packed ? null : (
                  <Button variant="ghost" size="sm" aria-label={`Leave out ${name}`} write disabled={loading} onClick={() => onChange({ leftOutIds: [...leftOutIds, c.item.id] })}>
                    Leave out
                  </Button>
                )}
              </li>
            );
          })}
        </ul>
      ) : (
        <p className="t-small t-secondary" style={{ margin: 0 }}>
          Add clothes to your wardrobe and they appear here.
        </p>
      )}
      {trip.leftOut.length && !trip.packed ? (
        <div>
          <p className="t-label" style={{ margin: '0 0 var(--space-2)' }}>
            Staying home (tap to bring back)
          </p>
          <ChipGroup label="Staying home">
            {trip.leftOut.map((i) => (
              <QuickPickChip key={i.id} label={itemName(i)} onPick={() => onChange({ leftOutIds: leftOutIds.filter((id) => id !== i.id) })} />
            ))}
          </ChipGroup>
        </div>
      ) : null}
      <h3 className="t-h3">Essentials</h3>
      <ul className={styles.packing} aria-label="Essentials to pack">
        {trip.essentials.map((e) => (
          <li key={e.key}>
            <Checkbox label={`Pack ${e.label}`} checked={isPacked(e.key)} onChange={(v) => onTick(e.key, v)} />
            <div className={styles.weatherText}>
              <span>
                {e.label}
                {e.quantity > 1 ? ` × ${e.quantity}` : ''}
              </span>
              <span className="t-small t-secondary">{e.reason}</span>
            </div>
          </li>
        ))}
      </ul>
      {trip.packed ? null : (
        <Button variant="primary" icon={Luggage} fullWidth write loading={loading} onClick={() => (left ? setFinishing(true) : finish())}>
          Mark suitcase as packed
        </Button>
      )}
      <ConfirmDialog
        open={finishing}
        onOpenChange={setFinishing}
        title="Is everything in?"
        description={`${left} ${left === 1 ? "thing isn't" : "things aren't"} ticked yet. HOMI will tick everything and keep the outfits as they are.`}
        confirmLabel="Everything is packed"
        dismissLabel="Keep packing"
        tone="primary"
        write
        loading={loading}
        onConfirm={finish}
      />
    </Card>
  );
}
