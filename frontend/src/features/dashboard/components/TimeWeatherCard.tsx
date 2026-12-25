import { useState } from 'react';
import { MapPin, Sunrise, Sunset } from 'lucide-react';
import type { DayWeather } from '@/api/contract';
import { Button, Card, InlineError, SkeletonBlock } from '@/design-system';
import { useTimezone, useToday } from '@/app/hooks/useToday';
import { useChoreOccurrences } from '@/features/homecare';
import { useDayTasks } from '@/features/tasks';
import { useOutfitOptions, WEATHER_ICONS, WeatherCitySheet } from '@/features/wardrobe';
import { minutesToTime, nowTime, timeToMinutes } from '@/lib/format/dates';
import { WEATHER_LABELS } from '@/lib/format/labels';
import { formatDuration, formatTime } from '@/lib/format/time';
import { toEntries } from '../dayEntries';
import { PLAIN_DAY, sunDay, utcOffsetMinutes } from '../sun';
import { useNow } from '../useNow';
import { weatherTip } from '../weatherTip';
import { DayLine } from './DayLine';
import styles from './dashboard.module.css';

/** The time, today's forecast and the sun's path over the user's city, with today's tasks placed along it. */
export function TimeWeatherCard() {
  const today = useToday();
  const tz = useTimezone();
  const now = useNow();
  const time = nowTime(tz, now);
  const minute = timeToMinutes(time);
  // The outfit answer carries the city and its forecast (API.md §8.8), and the outfit card asks for the same one.
  const forecast = useOutfitOptions({ date: today });
  const tasks = useDayTasks(today);
  const chores = useChoreOccurrences({ from: today, to: today, assignee: ['me'] });
  const [choosingCity, setChoosingCity] = useState(false);

  const city = forecast.data?.city ?? null;
  const weather = forecast.data?.weather ?? null;
  const entries = toEntries(tasks.data ?? [], chores.data ?? []).filter((e) => e.dueDate === today && e.time);
  const next = entries.find((e) => !e.done && e.time && timeToMinutes(e.time) >= minute);
  const sun = city ? sunDay(city, today, utcOffsetMinutes(tz, now)) : PLAIN_DAY;
  const [clock, half] = formatTime(time).split(' ');

  return (
    <Card as="section" aria-labelledby="now-h">
      <div className={styles.card}>
        <h2 id="now-h" className="visually-hidden">
          Time and weather
        </h2>
        <div className={styles.nowTop}>
          <time className={styles.clock} dateTime={time}>
            {clock} <span className={styles.half}>{half}</span>
          </time>
          {weather ? <Forecast weather={weather} /> : null}
        </div>

        {forecast.isPending ? (
          <SkeletonBlock height={104} />
        ) : forecast.error && !forecast.data ? (
          <InlineError message="Couldn't load the weather." onRetry={() => void forecast.refetch()} />
        ) : (
          <>
            <div>
              <DayLine sun={sun} minute={minute} entries={entries} />
              {sun.sunrise !== null && sun.sunset !== null ? (
                <div className={styles.sunTimes}>
                  <span>
                    <Sunrise size={16} strokeWidth={1.75} aria-hidden />
                    <span className="visually-hidden">Sunrise</span> {formatTime(minutesToTime(sun.sunrise))}
                  </span>
                  <span>
                    <Sunset size={16} strokeWidth={1.75} aria-hidden />
                    <span className="visually-hidden">Sunset</span> {formatTime(minutesToTime(sun.sunset))}
                  </span>
                </div>
              ) : null}
            </div>
            {weather ? (
              <WeatherLine weather={weather} />
            ) : (
              <p className={styles.nowLine}>{city ? "The forecast isn't available right now." : 'Set your city to see the weather, sunrise and sunset here.'}</p>
            )}
          </>
        )}

        {next?.time ? (
          <p className={styles.nowLine}>
            Next: <span className="t-strong">{next.title}</span> {timeToMinutes(next.time) === minute ? 'now' : `in ${formatDuration(timeToMinutes(next.time) - minute)}`}
          </p>
        ) : null}

        {forecast.data ? (
          <div>
            <Button variant={city ? 'ghost' : 'secondary'} size="sm" icon={MapPin} onClick={() => setChoosingCity(true)} aria-label={city ? `${city.name}, change city` : undefined}>
              {city ? city.name : 'Set city'}
            </Button>
          </div>
        ) : null}
      </div>
      <WeatherCitySheet open={choosingCity} onOpenChange={setChoosingCity} />
    </Card>
  );
}

function Forecast({ weather }: { weather: DayWeather }) {
  const Icon = WEATHER_ICONS[weather.condition];
  return (
    <div className={styles.forecast}>
      <Icon size={32} strokeWidth={1.5} aria-hidden />
      <span className={styles.forecastText}>
        <span className="t-strong">{WEATHER_LABELS[weather.condition]}</span>
        <span className="t-small t-secondary tabular">
          {weather.minC}° to {weather.maxC}°
        </span>
      </span>
    </div>
  );
}

function WeatherLine({ weather }: { weather: DayWeather }) {
  const tip = weatherTip(weather);
  return (
    <p className={styles.nowLine}>
      Feels like {weather.feelsLikeC}°{weather.rainChance !== null ? `, ${weather.rainChance}% chance of rain` : ''}.{tip ? ` ${tip}` : ''}
    </p>
  );
}
