import type { DayWeather } from '@/api/contract';

const LIKELY_RAIN = 50;
const HOT_C = 35;
const COLD_C = 10;
const WINDY_KPH = 40;

/** One practical sentence about today's weather, or null when there is nothing to prepare for. */
export function weatherTip(w: DayWeather): string | null {
  if (w.condition === 'STORM') return 'Storms are expected, so plan to be indoors.';
  if (w.condition === 'SNOW') return 'Wear shoes with grip.';
  if (w.condition === 'RAIN' || (w.rainChance ?? 0) >= LIKELY_RAIN) return 'Take an umbrella.';
  if (w.feelsLikeC >= HOT_C) return 'Carry water.';
  if (w.feelsLikeC <= COLD_C) return 'Wear a warm layer.';
  if (w.windKph >= WINDY_KPH) return 'It will be windy.';
  if (w.condition === 'FOG') return 'Allow extra time to travel.';
  return null;
}
