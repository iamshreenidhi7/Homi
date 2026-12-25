import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Backpack, Plus } from 'lucide-react';
import type { BagSize, City, Occasion, TripSummary } from '@/api/contract';
import { Badge, Button, Card, ChipGroup, EmptyState, ErrorState, Fab, FilterChip, LoadingState, SegmentedControl, Sheet, SkeletonRows, TextField, useToast } from '@/design-system';
import { page } from '@/app/layout/page';
import { useToday } from '@/app/hooks/useToday';
import { FieldGroup } from '@/components/forms/FieldGroup';
import { errorMessage } from '@/lib/errors/messages';
import { addDays, daysBetween, formatShortDate } from '@/lib/format/dates';
import { BAG_LABELS, OCCASION_LABELS } from '@/lib/format/labels';
import { useCreateTrip, useTrips } from '../api/queries';
import { CityField } from '../components/CityField';
import { WardrobeHeader } from '../components/WardrobeHeader';
import styles from '../components/wardrobe.module.css';

const MAX_DAYS = 21;

function tripMeta(t: TripSummary, today: string): string {
  const days = daysBetween(t.startsOn, t.endsOn) + 1;
  const until = daysBetween(today, t.startsOn);
  const when = until > 1 ? `in ${until} days` : until === 1 ? 'tomorrow' : t.endsOn >= today ? 'now' : 'finished';
  return `${formatShortDate(t.startsOn)} to ${formatShortDate(t.endsOn)} · ${days} ${days === 1 ? 'day' : 'days'} · ${BAG_LABELS[t.bag]} · ${when}`;
}

/** S34 Travel: the user's trips, each with outfits per day and a packing list (ADR 0032). */
export function TripsPage() {
  const today = useToday();
  const trips = useTrips();
  const [open, setOpen] = useState(false);
  return (
    <div className={page.container}>
      <WardrobeHeader
        documentTitle="Travel"
        primaryAction={
          <Button variant="primary" icon={Plus} onClick={() => setOpen(true)}>
            Plan a trip
          </Button>
        }
      />
      {trips.isPending ? (
        <LoadingState>
          <SkeletonRows count={3} />
        </LoadingState>
      ) : !trips.data ? (
        <ErrorState title="Couldn't load your trips" reason={errorMessage(trips.error)} onRetry={() => void trips.refetch()} />
      ) : trips.data.length === 0 ? (
        <EmptyState
          icon={Backpack}
          title="Pack light for your next trip."
          description="Say where and when. HOMI checks the weather, plans an outfit for each day and makes a packing list that fits your bag."
          action={
            <Button variant="primary" icon={Plus} onClick={() => setOpen(true)}>
              Plan a trip
            </Button>
          }
        />
      ) : (
        <ul className={styles.trips} aria-label="Trips">
          {trips.data.map((t) => (
            <Card key={t.id} as="li" to={`/wardrobe/travel/${t.id}`} linkLabel={`Trip to ${t.city.name}, ${formatShortDate(t.startsOn)}`}>
              <div className={styles.optionHead}>
                <h2 className="t-h3" style={{ margin: 0 }}>
                  {t.city.name}
                </h2>
                {t.packed ? <Badge tone="success">Packed</Badge> : null}
              </div>
              <p className="t-small t-secondary" style={{ margin: 0 }}>
                {tripMeta(t, today)}
              </p>
            </Card>
          ))}
        </ul>
      )}
      <Fab label="Plan a trip" onClick={() => setOpen(true)} />
      {open ? <TripSheet onClose={() => setOpen(false)} /> : null}
    </div>
  );
}

function TripSheet({ onClose }: { onClose: () => void }) {
  const today = useToday();
  const toast = useToast();
  const navigate = useNavigate();
  const create = useCreateTrip();
  const [city, setCity] = useState<City | null>(null);
  const [startsOn, setStartsOn] = useState(addDays(today, 1));
  const [endsOn, setEndsOn] = useState(addDays(today, 3));
  const [bag, setBag] = useState<BagSize>('BACKPACK');
  const [purposes, setPurposes] = useState<Occasion[]>(['CASUAL']);
  const [errors, setErrors] = useState<{ city?: string; startsOn?: string; endsOn?: string; purposes?: string }>({});
  const [dirty, setDirty] = useState(false);

  const save = () => {
    const next: typeof errors = {};
    if (!city) next.city = 'Pick a city from the list';
    if (!startsOn || startsOn < today) next.startsOn = 'Pick today or a later day';
    if (!endsOn || endsOn < startsOn) next.endsOn = 'Pick a day after the start';
    else if (startsOn && daysBetween(startsOn, endsOn) >= MAX_DAYS) next.endsOn = `Plan up to ${MAX_DAYS} days at a time`;
    if (!purposes.length) next.purposes = 'Pick at least one';
    setErrors(next);
    if (Object.keys(next).length || !city) return;
    create.mutate(
      { city, startsOn, endsOn, bag, purposes },
      { onSuccess: (trip) => navigate(`/wardrobe/travel/${trip.id}`), onError: (e) => toast.show({ message: errorMessage(e), tone: 'error' }) },
    );
  };

  return (
    <Sheet
      open
      onOpenChange={(isOpen) => !isOpen && onClose()}
      title="Plan a trip"
      dirty={dirty}
      onSubmit={(e) => {
        e.preventDefault();
        save();
      }}
      footer={
        <Button type="submit" variant="primary" fullWidth write loading={create.isPending}>
          Plan my bag
        </Button>
      }
    >
      <div className={styles.form} onChange={() => setDirty(true)}>
        <CityField label="Where to?" value={city} onChange={setCity} error={errors.city} />
        <div className={styles.selects}>
          <TextField
            label="From"
            type="date"
            min={today}
            value={startsOn}
            error={errors.startsOn}
            onChange={(e) => {
              setStartsOn(e.target.value);
              if (e.target.value > endsOn) setEndsOn(e.target.value);
            }}
          />
          <TextField label="To" type="date" min={startsOn || today} value={endsOn} error={errors.endsOn} onChange={(e) => setEndsOn(e.target.value)} />
        </div>
        <SegmentedControl<BagSize> label="Bag" value={bag} onChange={setBag} options={(Object.keys(BAG_LABELS) as BagSize[]).map((b) => ({ value: b, label: BAG_LABELS[b] }))} />
        <FieldGroup legend="What will you do there?" error={errors.purposes} helper="You can change single days later.">
          <ChipGroup label="What will you do there?">
            {(Object.keys(OCCASION_LABELS) as Occasion[]).map((o) => (
              <FilterChip key={o} label={OCCASION_LABELS[o]} selected={purposes.includes(o)} onToggle={() => setPurposes((all) => (all.includes(o) ? all.filter((x) => x !== o) : [...all, o]))} />
            ))}
          </ChipGroup>
        </FieldGroup>
      </div>
    </Sheet>
  );
}
