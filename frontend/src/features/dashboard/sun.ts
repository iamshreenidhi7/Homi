import type { LocalDate } from '@/api/contract';
import { daysBetween, nowTime, timeToMinutes, todayISO } from '@/lib/format/dates';

/** The sun's day at one place, in minutes since local midnight. */
export interface SunDay {
  /** Null where the sun does not rise or set that day (near the poles). */
  sunrise: number | null;
  sunset: number | null;
  /** Height of the sun: 1 overhead, 0 on the horizon, below 0 at night. */
  heightAt: (minute: number) => number;
}

export const DAY_MINUTES = 24 * 60;
const RADIANS = Math.PI / 180;
/** The sun's centre at sunrise, with refraction and the size of its disc. */
const SUNRISE_ZENITH = 90.833;
const MINUTES_PER_DEGREE = 4;

const wrap = (minute: number) => ((minute % DAY_MINUTES) + DAY_MINUTES) % DAY_MINUTES;

/** A plain day, light from 6 to 6, for when the place is not known. It has no sunrise or sunset to tell. */
export const PLAIN_DAY: SunDay = { sunrise: null, sunset: null, heightAt: (minute) => -Math.cos((2 * Math.PI * minute) / DAY_MINUTES) };

/** Minutes the zone is ahead of UTC at `now`. */
export function utcOffsetMinutes(timeZone: string, now: Date): number {
  return daysBetween(todayISO('UTC', now), todayISO(timeZone, now)) * DAY_MINUTES + timeToMinutes(nowTime(timeZone, now)) - timeToMinutes(nowTime('UTC', now));
}

/** NOAA's general solar position equations: within a minute or two, which is enough for a clock. */
export function sunDay(place: { latitude: number; longitude: number }, date: LocalDate, utcOffset: number): SunDay {
  const dayOfYear = daysBetween(`${date.slice(0, 4)}-01-01`, date);
  const g = ((2 * Math.PI) / 365) * (dayOfYear + 0.5);
  const equationOfTime = 229.18 * (0.000075 + 0.001868 * Math.cos(g) - 0.032077 * Math.sin(g) - 0.014615 * Math.cos(2 * g) - 0.040849 * Math.sin(2 * g));
  const declination =
    0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g) - 0.006758 * Math.cos(2 * g) + 0.000907 * Math.sin(2 * g) - 0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g);
  const latitude = place.latitude * RADIANS;
  const noon = DAY_MINUTES / 2 - MINUTES_PER_DEGREE * place.longitude - equationOfTime + utcOffset;
  const base = Math.sin(latitude) * Math.sin(declination);
  const swing = Math.cos(latitude) * Math.cos(declination);
  const cosHalfDay = (Math.cos(SUNRISE_ZENITH * RADIANS) - base) / swing;
  const rises = Math.abs(cosHalfDay) <= 1;
  const halfDay = rises ? (Math.acos(cosHalfDay) / RADIANS) * MINUTES_PER_DEGREE : 0;
  return {
    sunrise: rises ? Math.round(wrap(noon - halfDay)) : null,
    sunset: rises ? Math.round(wrap(noon + halfDay)) : null,
    heightAt: (minute) => base + swing * Math.cos(((minute - noon) / MINUTES_PER_DEGREE) * RADIANS),
  };
}
