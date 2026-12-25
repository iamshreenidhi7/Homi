import { describe, expect, it } from 'vitest';
import { INGREDIENT_PHOTOS, RECIPE_PHOTOS } from './photoManifest';
import { foodSlug, ingredientPhoto, recipePhoto } from './photos';

describe('food photos (ADR 0033)', () => {
  it('has a file for every photo in the manifest', () => {
    const files = new Set(Object.keys(import.meta.glob('/public/food/**/*.webp')));
    const missing = [...INGREDIENT_PHOTOS.map((s) => `ingredients/${s}`), ...RECIPE_PHOTOS.map((s) => `recipes/${s}`)].filter((p) => !files.has(`/public/food/${p}.webp`));
    expect(missing).toEqual([]);
    expect(INGREDIENT_PHOTOS.length).toBeGreaterThan(150);
    expect(RECIPE_PHOTOS.length).toBeGreaterThan(40);
  });

  it('has a photo of every recipe in the library, and a credit for each photo', async () => {
    const seed = import.meta.glob<string>('../../../../backend/src/main/resources/db/seed/R__seed_recipes.sql', { query: '?raw', import: 'default' });
    const [load] = Object.values(seed);
    // ('dal_tadka', 'Dal Tadka', 'Everyday yellow lentils …
    const names = [...(await load()).matchAll(/^\('[a-z0-9_]+', '((?:[^']|'')+)', '/gm)].map((m) => m[1].replaceAll("''", "'"));
    expect(names.length).toBeGreaterThanOrEqual(150);
    // One each: a similar name must not borrow another dish's photo.
    const photos = names.map(recipePhoto);
    expect(names.filter((_, i) => !photos[i] || photos.indexOf(photos[i]) !== i)).toEqual([]);

    const page = import.meta.glob<string>('/public/food/credits.html', { query: '?raw', import: 'default' });
    const credits = await Object.values(page)[0]();
    const dishes = credits.slice(credits.indexOf('<h2>Dishes</h2>'));
    const credited = new Set([...dishes.matchAll(/<strong>(.*?)<\/strong>/g)].map((m) => recipePhoto(m[1])));
    expect(RECIPE_PHOTOS.filter((s) => !credited.has(`/food/recipes/${s}.webp`))).toEqual([]);
  });

  it('finds a dish under a shorter or longer name', () => {
    expect(recipePhoto('Paneer fried rice')).toBe('/food/recipes/veg_fried_rice.webp');
    expect(recipePhoto('Pasta arrabbiata')).toBe('/food/recipes/penne_arrabbiata.webp');
  });

  it('finds an ingredient by name, plural or another common name', () => {
    expect(ingredientPhoto('Tomato')).toBe('/food/ingredients/tomato.webp');
    expect(ingredientPhoto('Tomatoes')).toBe('/food/ingredients/tomato.webp');
    expect(ingredientPhoto('Strawberries')).toBe('/food/ingredients/strawberry.webp');
    expect(ingredientPhoto('Eggplant')).toBe('/food/ingredients/brinjal.webp');
    expect(ingredientPhoto('Dish soap')).toBeNull();
    expect(ingredientPhoto('constructor')).toBeNull();
  });

  it('finds a dish by its name or by the dish inside a longer title', () => {
    expect(recipePhoto('Chicken biryani')).toBe('/food/recipes/chicken_biryani.webp');
    expect(recipePhoto("Mum's chicken biryani")).toBe('/food/recipes/chicken_biryani.webp');
    expect(recipePhoto('Lemongrass curry')).toBeNull();
  });

  it('makes the same slug whatever the accents and punctuation', () => {
    expect(foodSlug('Jalapeño (fresh)')).toBe('jalapeno');
    expect(foodSlug('Hot & sour soup')).toBe('hot_and_sour_soup');
  });
});
