import { Cloud, CloudFog, CloudLightning, CloudRain, Snowflake, Sun, type LucideIcon } from 'lucide-react';
import type { DayWeather } from '@/api/contract';
import { WEATHER_LABELS } from '@/lib/format/labels';

export const WEATHER_ICONS: Record<DayWeather['condition'], LucideIcon> = { CLEAR: Sun, CLOUDY: Cloud, FOG: CloudFog, RAIN: CloudRain, SNOW: Snowflake, STORM: CloudLightning };

/** "Rain, 24° to 29°, feels like 31°, 80% chance of rain". */
export function weatherText(w: DayWeather): string {
  return [
    WEATHER_LABELS[w.condition],
    `${w.minC}° to ${w.maxC}°`,
    `feels like ${w.feelsLikeC}°`,
    w.rainChance !== null ? `${w.rainChance}% chance of rain` : null,
  ]
    .filter(Boolean)
    .join(', ');
}

/** The numbers beside the "feels like" temperature in the weather panel. */
export function weatherFacts(w: DayWeather): [term: string, value: string][] {
  return [
    ['Low and high', `${w.minC}° to ${w.maxC}°`],
    ...(w.rainChance !== null ? [['Chance of rain', `${w.rainChance}%`] as [string, string]] : []),
    ['Wind', `${w.windKph} km/h`],
  ];
}
