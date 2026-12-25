import { describe, expect, it } from 'vitest';
import type { DayWeather, MealPlan, RecipeCard } from '@/api/contract';
import { lineup, type DayEntry } from './dayEntries';
import { pickRecipe, plannedMeal } from './recipeOfTheDay';
import { sunDay, utcOffsetMinutes } from './sun';
import { weatherTip } from './weatherTip';

const entry = (id: string, time: string | null, done = false) => ({ id, title: id, time, done, overdue: false, dueDate: '2026-12-26' }) as DayEntry;
const recipe = (id: string, missingEssential: string[] = []) => ({ id, mealTypes: ['DINNER'], missingEssential }) as unknown as RecipeCard;
const PUNE = { latitude: 18.52, longitude: 73.86 };
const near = (actual: number | null, hour: number, minute: number) => expect(Math.abs((actual ?? 0) - (hour * 60 + minute))).toBeLessThanOrEqual(4);

describe('sun', () => {
  it('finds sunrise and sunset in local time', () => {
    const sun = sunDay(PUNE, '2026-12-26', 330);
    near(sun.sunrise, 7, 4);
    near(sun.sunset, 18, 5);
    expect(sun.heightAt(12 * 60)).toBeGreaterThan(0);
    expect(sun.heightAt(0)).toBeLessThan(0);
  });

  it('has no sunrise in the polar night', () => {
    expect(sunDay({ latitude: 78, longitude: 15 }, '2026-12-26', 60).sunrise).toBeNull();
  });

  it('knows how far a zone is from UTC, also across midnight', () => {
    expect(utcOffsetMinutes('Asia/Kolkata', new Date('2026-12-26T20:00:00Z'))).toBe(330);
    expect(utcOffsetMinutes('America/New_York', new Date('2026-12-26T02:00:00Z'))).toBe(-300);
  });
});

describe('lineup', () => {
  it('drops finished entries first and keeps time order', () => {
    const day = [entry('a', '08:00', true), entry('b', '09:00'), entry('c', '10:00', true), entry('d', '11:00'), entry('e', null)];
    expect(lineup(day, 4).map((e) => e.id)).toEqual(['a', 'b', 'd', 'e']);
    expect(lineup(day, 3).map((e) => e.id)).toEqual(['b', 'd', 'e']);
  });
});

describe('recipe for the day', () => {
  it('stays the same all day, changes the next, and only offers what can be cooked', () => {
    const recipes = [recipe('missing', ['Paneer']), recipe('a'), recipe('b')];
    const first = pickRecipe(recipes, '2026-12-26');
    expect(pickRecipe(recipes, '2026-12-26')).toBe(first);
    expect(pickRecipe(recipes, '2026-12-27')).not.toBe(first);
    expect([first?.id, pickRecipe(recipes, '2026-12-27')?.id].sort()).toEqual(['a', 'b']);
  });

  it('falls back to the best match', () => {
    expect(pickRecipe([recipe('x', ['Rice']), recipe('y', ['Rice'])], '2026-12-26')?.id).toBe('x');
    expect(pickRecipe([], '2026-12-26')).toBeNull();
  });

  it('takes the next meal still planned', () => {
    const plan = (id: string, plannedTime: string, status: string, recipeId: string | null = 'r') => ({ id, plannedTime, status, recipeId }) as MealPlan;
    expect(plannedMeal([plan('late', '20:00', 'PLANNED'), plan('cooked', '08:00', 'COOKED'), plan('lunch', '13:00', 'PLANNED'), plan('gone', '09:00', 'PLANNED', null)])?.id).toBe('lunch');
  });
});

describe('weather tip', () => {
  const day: DayWeather = { date: '2026-12-26', condition: 'CLEAR', minC: 15, maxC: 27, feelsLikeC: 25, rainChance: 5, windKph: 9, source: 'FORECAST' };
  it('speaks up only when there is something to prepare for', () => {
    expect(weatherTip(day)).toBeNull();
    expect(weatherTip({ ...day, rainChance: 60 })).toBe('Take an umbrella.');
    expect(weatherTip({ ...day, feelsLikeC: 4 })).toBe('Wear a warm layer.');
  });
});
