import { useState } from 'react';
import { MapPin } from 'lucide-react';
import type { City, DayWeather, LocalDate } from '@/api/contract';
import { Button, Sheet, useToast } from '@/design-system';
import { useToday } from '@/app/hooks/useToday';
import { errorMessage } from '@/lib/errors/messages';
import { formatRelativeDate } from '@/lib/format/dates';
import { WEATHER_LABELS } from '@/lib/format/labels';
import { useSetWeatherCity } from '../api/queries';
import { CityField } from './CityField';
import { WEATHER_ICONS, weatherFacts } from './weather';
import styles from './wardrobe.module.css';

/** The forecast the outfits are chosen for, with the city to change. */
export function WeatherPanel({ city, weather, date }: { city: City | null; weather: DayWeather | null; date: LocalDate }) {
  const today = useToday();
  const toast = useToast();
  const setWeatherCity = useSetWeatherCity();
  const [open, setOpen] = useState(false);
  const [picked, setPicked] = useState<City | null>(null);
  const [error, setError] = useState<string>();
  const Icon = weather ? WEATHER_ICONS[weather.condition] : MapPin;

  return (
    <section className={styles.weather} aria-label="Weather">
      <Icon size={40} strokeWidth={1.5} aria-hidden />
      <div className={styles.weatherText}>
        {city ? (
          <>
            <span className="t-strong">
              {city.name}, {formatRelativeDate(date, today).toLowerCase()}
            </span>
            {weather ? (
              <>
                <span className={styles.weatherNow}>
                  {WEATHER_LABELS[weather.condition]}, feels like <span className="t-h2 tabular">{weather.feelsLikeC}°C</span>
                </span>
                <dl className={styles.weatherFacts}>
                  {weatherFacts(weather).map(([term, value]) => (
                    <div key={term}>
                      <dt>{term}</dt>
                      <dd>{value}</dd>
                    </div>
                  ))}
                </dl>
              </>
            ) : (
              <span className="t-small t-secondary">The forecast isn't available right now, so these ideas don't consider it.</span>
            )}
          </>
        ) : (
          <>
            <span className="t-strong">Dress for the weather</span>
            <span className="t-small t-secondary">Set your city to see the forecast here and get outfits that suit it.</span>
          </>
        )}
      </div>
      <Button
        variant={city ? 'ghost' : 'secondary'}
        onClick={() => {
          setPicked(null);
          setError(undefined);
          setOpen(true);
        }}
      >
        {city ? 'Change city' : 'Set city'}
      </Button>
      <Sheet
        open={open}
        onOpenChange={setOpen}
        title="Your city"
        onSubmit={(e) => {
          e.preventDefault();
          if (!picked) return setError('Pick a city from the list');
          setWeatherCity.mutate(picked, { onSuccess: () => setOpen(false), onError: (err) => toast.show({ message: errorMessage(err), tone: 'error' }) });
        }}
        footer={
          <Button type="submit" variant="primary" fullWidth write loading={setWeatherCity.isPending}>
            Save city
          </Button>
        }
      >
        <CityField label="City" value={picked} onChange={(c) => { setPicked(c); setError(undefined); }} error={error} helper="Only you see this. It is used for the forecast." />
      </Sheet>
    </section>
  );
}
