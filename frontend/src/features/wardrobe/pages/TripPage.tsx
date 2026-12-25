import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { Lightbulb, Trash2 } from 'lucide-react';
import type { BagSize, ClothingCategory, Occasion, Trip, TripDay } from '@/api/contract';
import {
  Badge, Card, Checkbox, ConfirmDialog, ErrorState, LoadingState, OverflowMenu, PageHeader, ProgressBar, SectionHeading, SegmentedControl, SelectField, SkeletonRows, useToast,
} from '@/design-system';
import { page } from '@/app/layout/page';
import { errorMessage } from '@/lib/errors/messages';
import { formatLongDate, formatShortDate, weekdayShort } from '@/lib/format/dates';
import { BAG_LABELS, OCCASION_LABELS } from '@/lib/format/labels';
import { useDeleteTrip, usePackItem, useTrip, useUpdateTrip } from '../api/queries';
import { AddClothesSheet } from '../components/AddClothesSheet';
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
  const trip = query.data;
  const onError = (e: Error) => toast.show({ message: errorMessage(e), tone: 'error' });
  const tick = (itemKey: string, packed: boolean) => pack.mutate({ itemKey, packed }, { onError });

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
        <div className={styles.trip} aria-busy={update.isPending}>
          <section aria-labelledby="days">
            <SectionHeading id="days" title="Day by day" first />
            <ol className={styles.days}>
              {trip.days.map((d, i) => (
                <DayCard
                  key={d.date}
                  day={d}
                  disabled={update.isPending}
                  onOccasion={(occasion) => update.mutate({ dayOccasions: trip.days.map((x, j) => (i === j ? occasion : x.occasion)) }, { onError })}
                />
              ))}
            </ol>
          </section>
          <section aria-labelledby="bag">
            <SectionHeading id="bag" title="Your bag" first />
            <PackingList trip={trip} onTick={tick} onBag={(bag) => update.mutate({ bag }, { onError })} />
          </section>
          <WorthAdding gaps={trip.gaps} onAdd={(category) => setAdding({ open: true, category })} />
        </div>
      )}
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

function DayCard({ day, disabled, onOccasion }: { day: TripDay; disabled: boolean; onOccasion: (occasion: Occasion) => void }) {
  const Icon = day.weather ? WEATHER_ICONS[day.weather.condition] : null;
  const names = day.outfit?.items.map(itemName).join(', ');
  return (
    <Card as="li" className={styles.optionCard}>
      <h3 className="t-h3">{formatLongDate(day.date)}</h3>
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
        disabled={disabled}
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
          <details className={styles.why}>
            <summary>Pros and cons</summary>
            <ProsAndCons pros={day.outfit.pros} cons={day.outfit.cons} />
          </details>
        </>
      ) : (
        <p className="t-small t-attention" style={{ margin: 0 }}>
          No outfit in your wardrobe for this day yet.
        </p>
      )}
    </Card>
  );
}

function PackingList({ trip, onTick, onBag }: { trip: Trip; onTick: (key: string, packed: boolean) => void; onBag: (bag: BagSize) => void }) {
  const isPacked = (key: string) => trip.packedKeys.includes(key);
  const toPack = trip.clothes.filter((c) => !c.wornInTransit);
  const keys = [...toPack.map((c) => c.key), ...trip.essentials.map((e) => e.key)];
  const packed = keys.filter(isPacked).length;
  const isTooFull = trip.spaceUsed > trip.capacity;
  return (
    <Card className={styles.optionCard}>
      <SegmentedControl<BagSize> label="Bag" value={trip.bag} onChange={onBag} options={(Object.keys(BAG_LABELS) as BagSize[]).map((b) => ({ value: b, label: BAG_LABELS[b] }))} />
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
              </li>
            );
          })}
        </ul>
      ) : (
        <p className="t-small t-secondary" style={{ margin: 0 }}>
          Add clothes to your wardrobe and they appear here.
        </p>
      )}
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
    </Card>
  );
}
