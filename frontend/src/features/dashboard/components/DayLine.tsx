import { Moon, Sun } from 'lucide-react';
import type { DayEntry } from '../dayEntries';
import { DAY_MINUTES, type SunDay } from '../sun';
import { timeToMinutes } from '@/lib/format/dates';
import styles from './dashboard.module.css';

const WIDTH = 360;
const HEIGHT = 104;
const PADDING = 14;
const STEP_MINUTES = 20;
const MARKER = 22;

/**
 * The day from midnight to midnight: the sun's path, where it is now, and a dot for each
 * timed task or chore. Decorative for screen readers; the card says the same in words.
 */
export function DayLine({ sun, minute, entries }: { sun: SunDay; minute: number; entries: DayEntry[] }) {
  const minutes = Array.from({ length: DAY_MINUTES / STEP_MINUTES + 1 }, (_, i) => i * STEP_MINUTES);
  const heights = minutes.map(sun.heightAt);
  const top = Math.max(...heights);
  const bottom = Math.min(...heights);
  const x = (m: number) => PADDING + (m / DAY_MINUTES) * (WIDTH - 2 * PADDING);
  const yOf = (height: number) => PADDING + ((top - height) / (top - bottom)) * (HEIGHT - 2 * PADDING);
  const y = (m: number) => yOf(sun.heightAt(m));
  const horizon = Math.min(HEIGHT, Math.max(0, yOf(0)));
  const path = minutes.map((m, i) => `${i ? 'L' : 'M'}${x(m).toFixed(1)} ${y(m).toFixed(1)}`).join(' ');
  const Marker = sun.heightAt(minute) >= 0 ? Sun : Moon;

  return (
    <svg className={styles.dayLine} viewBox={`0 0 ${WIDTH} ${HEIGHT}`} aria-hidden>
      <rect className={styles.night} x={0} y={horizon} width={WIDTH} height={HEIGHT - horizon} />
      <line className={styles.horizon} x1={0} x2={WIDTH} y1={horizon} y2={horizon} />
      <path className={styles.sunPath} d={path} />
      {entries.map((e) => {
        if (!e.time) return null;
        const at = timeToMinutes(e.time);
        return <circle key={e.id} className={e.done ? styles.dotDone : styles.dotOpen} cx={x(at)} cy={y(at)} r={4} />;
      })}
      <circle className={styles.nowDisc} cx={x(minute)} cy={y(minute)} r={MARKER / 2} />
      <Marker className={styles.nowIcon} x={x(minute) - 7} y={y(minute) - 7} size={14} strokeWidth={2} />
    </svg>
  );
}
