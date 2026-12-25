import { isoDate, ownerWithHousehold } from '../support/api';
import { expect, expectAccessible, test } from '../support/fixtures';

// PRD FR-COOK-09: cancelling a planned meal asks first, then removes its cooking task and unbought shopping items.
test('Cancelling a planned meal asks first, then clears its task and shopping items', async ({ page }) => {
  const { api } = await ownerWithHousehold(page.request);
  const { items } = await api.get<{ items: { id: string; name: string }[] }>('/recipes?size=1');
  const recipe = items[0]!;
  const { data: meal } = await api.post<{ data: { cookingTaskId: string } }>(`/recipes/${recipe.id}/cook`, { plannedDate: isoDate(1), plannedTime: '20:00', servings: 2 });
  expect(meal.cookingTaskId).toBeTruthy();
  expect((await api.get<unknown[]>('/shopping-items')).length).toBeGreaterThan(0);

  await page.goto('/kitchen/meals');
  await page.getByRole('button', { name: `Options for ${recipe.name}` }).click();
  // A dropdown on desktop, a sheet of buttons on phones.
  await page.getByRole('menuitem', { name: 'Cancel meal' }).or(page.getByRole('button', { name: 'Cancel meal' })).click();
  const dialog = page.getByRole('alertdialog', { name: `Cancel ${recipe.name}?` });
  await expectAccessible(page, 'Cancel meal dialog');
  await dialog.getByRole('button', { name: 'Cancel meal' }).click();

  await expect(page.getByText('No meals planned this week.')).toBeVisible();
  expect(await api.get<unknown[]>('/shopping-items')).toEqual([]);
  const tasks = await api.get<{ items?: { id: string }[] } | { id: string }[]>(`/tasks?date=${isoDate(1)}`);
  expect(JSON.stringify(tasks)).not.toContain(meal.cookingTaskId);
});
