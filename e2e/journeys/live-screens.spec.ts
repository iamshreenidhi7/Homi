import { expect, test } from '../support/fixtures';
import { ownerWithHousehold } from '../support/api';
import { expectAccessible } from '../support/fixtures';
import type { Page } from '@playwright/test';

/**
 * Moves inside the single-page app the way a link does. A full `page.goto` reloads the app and calls
 * POST /auth/refresh, which is limited per IP (API.md §12.1); people do not reload for every screen.
 */
async function navigate(page: Page, path: string): Promise<void> {
  await page.evaluate((to) => {
    window.history.pushState({}, '', to);
    window.dispatchEvent(new PopStateEvent('popstate'));
  }, path);
  await page.waitForURL((url) => url.pathname === path);
}

/** Waits until no skeleton or spinner is showing. Some screens poll (What's Next), so the network never idles. */
async function settle(page: Page): Promise<void> {
  await page.waitForFunction(() => document.querySelectorAll('[aria-busy="true"]').length === 0, undefined, { timeout: 15_000 });
  await page.waitForTimeout(500);
}

/**
 * Every app screen against the real API with real data (DESIGN.md §13.5, TEAM.md §3.1 integration). Fails on any
 * API call answered 4xx/5xx, any uncaught error or console error, and any screen that shows its error state.
 */
test('every screen loads from the real API without errors', async ({ page }, info) => {
  test.skip(info.project.name !== 'desktop', 'Same API calls at every width; the mobile layout is covered by the journeys.');
  // Sign-up may wait out the rate limit (API.md §12.1) when the whole suite runs in parallel.
  test.setTimeout(420_000);

  const { api } = await ownerWithHousehold(page.request, 'Asha Rao', 'Rao home');

  // Data for every module, so screens render rows and not only empty states.
  const task = await api.createTask({ title: 'Pay electricity bill', priority: 'HIGH' });
  const milk = await api.addPantryStock('Milk', 1000, 2);
  await api.addPantryStock('Rice', 2000);
  await api.post('/shopping-items', { customName: 'Dish soap' });
  await api.addClothing({ name: 'Blue kurta', category: 'TOP', colour: 'BLUE', occasions: ['COLLEGE_OFFICE', 'CASUAL'] });
  await api.addClothing({ name: 'Black jeans', category: 'BOTTOM', colour: 'BLACK', occasions: ['COLLEGE_OFFICE', 'CASUAL'] });
  await api.addClothing({ name: 'White sneakers', category: 'FOOTWEAR', colour: 'WHITE', occasions: ['COLLEGE_OFFICE', 'CASUAL'] });
  const device = await api.post<{ id: string }>('/devices', { name: 'Hall light', type: 'LIGHT', room: 'Hall' });
  const recipes = await api.get<{ items: { id: string }[] }>('/recipes?size=1');
  expect(recipes.items.length, 'the recipe catalogue is seeded').toBeGreaterThan(0);

  const screens: [string, string][] = [
    ['S6 Home', '/home'],
    ['S8 My Day', '/day'],
    ['S10 Task detail', `/day/task/${task.id}`],
    ['S11 HomeCare', '/homecare'],
    ['S13 Chore history', '/homecare/history'],
    ['S14 Pantry', '/kitchen/pantry'],
    ['S16 Recipes', '/kitchen/recipes'],
    ['S17 Recipe detail', `/kitchen/recipes/${recipes.items[0]!.id}`],
    ['S20 Meal plan', '/kitchen/meals'],
    ['S20a Find a recipe', '/kitchen/recipes/find'],
    ['S21 Custom recipe form', '/kitchen/recipes/new'],
    ['S22 Shopping list', '/kitchen/shopping'],
    ['S24 Wardrobe', '/wardrobe'],
    ['S26 Outfit options', '/wardrobe/outfits'],
    ['S27 Saved outfits', '/wardrobe/saved'],
    ['S34 Travel', '/wardrobe/travel'],
    ['S28 Smart Home', '/devices'],
    ['S29 Device detail', `/devices/${device.id}`],
    ['S30 Notifications', '/notifications'],
    ['S31 Household', '/household'],
    ['S32 Settings', '/settings'],
  ];

  let screen = 'start';
  const problems: string[] = [];
  page.on('response', (res) => {
    const url = new URL(res.url());
    if (!url.pathname.startsWith('/api/v1/') || res.status() < 400) return;
    // The first page load tries the refresh cookie before sign-in state is known.
    if (res.status() === 401 && url.pathname === '/api/v1/auth/refresh') return;
    // AI recipe ideas are optional: without a key the API answers 503 and the page shows saved recipes (ADR 0032).
    if (res.status() === 503 && url.pathname === '/api/v1/recipes/ideas') return;
    problems.push(`${screen}: ${res.request().method()} ${url.pathname}${url.search} → ${res.status()}`);
  });
  page.on('pageerror', (e) => problems.push(`${screen}: uncaught ${e.message}`));
  page.on('console', (m) => {
    if (m.type() === 'error' && !m.text().startsWith('Failed to load resource')) problems.push(`${screen}: console ${m.text().slice(0, 200)}`);
  });

  await page.goto('/home');
  for (const [name, path] of screens) {
    screen = name;
    await navigate(page, path);
    await expect(page.locator('h1').first(), `${name} heading`).toBeVisible({ timeout: 15_000 });
    await settle(page);
    if (await page.getByText(/couldn.t load|something went wrong/i).first().isVisible()) problems.push(`${name}: shows its error state`);
    await expectAccessible(page, name);
  }

  // Open the pantry item that is about to expire: S15 in edit mode reads the item and its log.
  screen = 'S15 Pantry item';
  await navigate(page, '/kitchen/pantry');
  await settle(page);
  await page.getByRole('button', { name: /milk/i }).or(page.getByRole('link', { name: /milk/i })).first().click();
  await expect(page.getByRole('dialog')).toBeVisible();
  await settle(page);
  expect(milk.id).toBeTruthy();

  expect(problems, problems.join('\n')).toEqual([]);
});
