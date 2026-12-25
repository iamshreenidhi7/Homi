import { isoDate, ownerWithHousehold } from '../support/api';
import { expect, expectAccessible, test } from '../support/fixtures';
import { HomePage } from '../pages';

// PRD §7 J6 (FR-INT-*): Home shows today's work, expiring food and What's Next. The 7:30 AM push itself is sent
// by the backend scheduler and is checked there, not in the browser.
test("J6 Morning routine: Home summarises today and What's Next leads", async ({ page }) => {
  const { api } = await ownerWithHousehold(page.request);
  // What's Next ranks overdue work first, then food that expires today (FR-INT-03).
  await api.createTask({ title: 'Pay electricity bill', priority: 'HIGH', dueDate: isoDate(-1) });
  await api.createTask({ title: 'Call the plumber', dueDate: isoDate(0) });
  await api.addPantryStock('Milk', 500, 0);

  const home = await new HomePage(page).open();
  await home.expectGreeting('Asha');

  const next = page.getByRole('region', { name: "What's next" });
  await expect(next).toBeVisible();
  const items = next.getByRole('listitem');
  await expect(items.first()).toContainText('Pay electricity bill');
  await expect(items.first()).toContainText('Was due yesterday');
  await expect(next).toContainText('Milk expires today');
  expect(await items.count()).toBeLessThanOrEqual(3);

  // The morning briefing card: today's work and what expires.
  const briefing = page.getByRole('region', { name: /^Good morning, Asha$/ });
  await expect(briefing.getByRole('link', { name: /^Today: 1 task$/ })).toBeVisible();
  await expect(briefing.getByRole('link', { name: /^Milk expires today$/ })).toBeVisible();
  await expect(page.getByRole('region', { name: 'To-do list' })).toContainText('Call the plumber');
  await expectAccessible(page, 'S6 Home');
});
