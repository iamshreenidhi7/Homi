import { isoDate, ownerWithHousehold } from '../support/api';
import { expect, test } from '../support/fixtures';
import { RecipeDetailPage } from '../pages';

// PRD §9.8 / API.md §7.2: one Undo on the linked-change toast reverses everything a rule did across modules.
// Tomorrow at 20:00, so the plan does not depend on the time of day. The other undoable actions (cook confirmation,
// Done shopping, pantry changes, Wear today) are covered by the backend integration tests.
test('Undo on a planned meal removes its cooking task and shopping items', async ({ page }) => {
  const { api } = await ownerWithHousehold(page.request);
  const staples = await Promise.all(['Salt', 'Cooking oil', 'Water'].map((n) => api.ingredient(n)));
  await api.put('/household/pantry-staples', { ingredientIds: staples.map((i) => i.id) });
  await api.addPantryStock('Basmati rice', 1000);
  await api.addPantryStock('Cumin seeds', 100);
  const recipe = (await api.get<{ items: { id: string; name: string }[] }>('/recipes?q=Jeera%20Rice')).items.find((r) => r.name === 'Jeera Rice');
  expect(recipe).toBeTruthy();

  await page.goto(`/kitchen/recipes/${recipe!.id}`);
  const detail = new RecipeDetailPage(page);
  await expect(detail.heading('Jeera Rice')).toBeVisible();
  await detail.cookThis('Jeera Rice', 'Tomorrow', '20:00');

  // The toast lists what HOMI changed and offers Undo.
  const toast = page.getByRole('status').filter({ hasText: 'Jeera Rice planned for tomorrow' });
  await expect(toast).toBeVisible();
  await toast.getByRole('button', { name: 'Undo' }).click();
  await detail.expectToast('Changes undone');

  const tasks = await api.get<{ title: string }[]>(`/tasks?date=${isoDate(1)}`);
  expect(tasks.map((t) => t.title)).not.toContain('Cook Jeera Rice');
  const shopping = await api.get<{ ingredient: { name: string } | null }[]>('/shopping-items');
  expect(shopping.map((s) => s.ingredient?.name)).not.toContain('Bay leaf');
});
