import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router-dom';
import { AppProviders, queryClient } from '@/app/providers/AppProviders';
import { RequireAuth } from '@/app/guards/guards';
import { tokenStore } from '@/lib/auth/tokenStore';
import { clearSessionState } from '@/lib/hooks/useSessionState';
import { cardFor, db, setSessionUserId } from '@/test/msw/db';
import { expectNoAxeViolations } from '@/test/ui';
import { MealPlanPage } from './pages/MealPlanPage';
import { RecipeDetailPage } from './pages/RecipeDetailPage';
import { RecipesPage } from './pages/RecipesPage';

// Read each time: the mock data is rebuilt before every test.
const household = () => db.households[0];
const me = () => db.users[0];

afterEach(() => {
  // Before the cache is cleared, or the page still on screen fills it again.
  cleanup();
  setSessionUserId(null);
  tokenStore.set(null);
  queryClient.clear();
  clearSessionState();
});

function open(path: string) {
  setSessionUserId(me().id);
  const router = createMemoryRouter(
    [
      { path: '/kitchen/recipes', element: <RequireAuth><RecipesPage /></RequireAuth> },
      { path: '/kitchen/recipes/:id', element: <RequireAuth><RecipeDetailPage /></RequireAuth> },
      { path: '/kitchen/meals', element: <RequireAuth><MealPlanPage /></RequireAuth> },
    ],
    { initialEntries: [path] },
  );
  render(
    <AppProviders>
      <RouterProvider router={router} />
    </AppProviders>,
  );
  return router;
}

const cards = () => db.recipes.map((r) => cardFor(r, me().id, household().id));
const shown = async (count: number) => waitFor(async () => expect(within(await screen.findByRole('list', { name: 'Recipes' })).getAllByRole('link')).toHaveLength(count));

describe('recipe list (FR-COOK-10, FR-COOK-12, FR-COOK-14)', () => {
  it('shows every recipe of every meal, whatever is in the pantry', async () => {
    household().diet = null;
    open('/kitchen/recipes');
    await shown(db.recipes.length);
    expect(screen.getByRole('radio', { name: 'All' })).toBeChecked();
    expect(screen.getByRole('switch', { name: 'Only from my pantry' })).not.toBeChecked();
    expect(cards().some((c) => c.missingEssential.length > 0)).toBe(true);
  });

  it('starts with the diet of the household, and "Clear filters" removes it', async () => {
    open('/kitchen/recipes');
    expect(await screen.findByRole('button', { name: 'Veg', pressed: true })).toBeInTheDocument();
    await shown(db.recipes.filter((r) => r.diet === 'VEGAN' || r.diet === 'VEGETARIAN').length);
    await userEvent.click(screen.getByRole('button', { name: 'Clear filters' }));
    await shown(db.recipes.length);
  });

  it('can show only what the pantry has the ingredients for', async () => {
    household().diet = null;
    open('/kitchen/recipes');
    await shown(db.recipes.length);
    const cookable = cards().filter((c) => c.missingEssential.length === 0).length;
    expect(cookable).toBeGreaterThan(0);
    await userEvent.click(screen.getByRole('switch', { name: 'Only from my pantry' }));
    await shown(cookable);
    expect(screen.getByText(`${cookable} recipes you can cook now`)).toBeInTheDocument();
  });

  it('filters by high protein and by cuisine', async () => {
    household().diet = null;
    open('/kitchen/recipes');
    await shown(db.recipes.length);
    await userEvent.click(screen.getByRole('button', { name: 'High protein' }));
    await shown(cards().filter((c) => c.nutrition?.benefits.includes('HIGH_PROTEIN')).length);
    await userEvent.click(screen.getByRole('button', { name: 'High protein' }));
    await userEvent.click(within(screen.getByRole('group', { name: 'Filter by cuisine' })).getByRole('button', { name: 'Italian' }));
    await shown(db.recipes.filter((r) => r.cuisine === 'ITALIAN').length);
  });

  it('shows calories, protein and benefits on every card', async () => {
    household().diet = null;
    open('/kitchen/recipes');
    await shown(db.recipes.length);
    const list = screen.getByRole('list', { name: 'Recipes' });
    expect(within(list).getAllByText(/^\d+ kcal$/)).toHaveLength(db.recipes.length);
    expect(within(list).getAllByText('High protein').length).toBeGreaterThan(0);
    await expectNoAxeViolations(document.body);
  });
});

describe('making a recipe your own (FR-COOK-13)', () => {
  const paneerRice = '/kitchen/recipes/rec-paneer-fried-rice';

  it('changes servings, spice level and extras, and follows them in ingredients and nutrition', async () => {
    const router = open(paneerRice);
    const customise = within(await screen.findByRole('region', { name: 'Make it yours' }));
    expect(screen.getByRole('region', { name: 'Nutrition per serving' })).toHaveTextContent('Calories');
    const calories = () => Number(within(screen.getByRole('region', { name: 'Nutrition per serving' })).getByText(/^\d+ kcal$/).textContent?.replace(' kcal', ''));
    const before = calories();

    await userEvent.click(customise.getByRole('button', { name: /^Increase/ }));
    expect(await screen.findByRole('region', { name: 'Ingredients for 3 servings' })).toBeInTheDocument();
    await userEvent.click(customise.getByRole('button', { name: 'Extra hot' }));
    await userEvent.click(customise.getByRole('button', { name: 'Paneer · 50 g' }));
    await userEvent.click(customise.getByRole('button', { name: 'Spinach · 40 g' }));

    await waitFor(() => expect(calories()).toBeGreaterThan(before));
    const ingredients = within(screen.getByRole('list', { name: 'Ingredients' }));
    // 200 g for 2 servings: 300 g for 3, and 3 × 50 g extra.
    await waitFor(() => expect(ingredients.getByText('Paneer').closest('li')).toHaveTextContent('450 g'));
    expect(ingredients.getByText('Spinach').closest('li')).toHaveTextContent('120 g');
    expect(router.state.location.search).toBe('?servings=3&spice=EXTRA_HOT&extras=PANEER%2CSPINACH');
    await expectNoAxeViolations(document.body);

    await userEvent.click(customise.getByRole('button', { name: 'Reset' }));
    expect(await screen.findByRole('region', { name: 'Ingredients for 2 servings' })).toBeInTheDocument();
    expect(router.state.location.search).toBe('');
  });

  it('offers only extras that fit the diet of the household', async () => {
    open(paneerRice);
    const customise = within(await screen.findByRole('region', { name: 'Make it yours' }));
    await waitFor(() => expect(customise.queryByRole('button', { name: /^Chicken/ })).not.toBeInTheDocument());
    expect(customise.getByRole('button', { name: 'Paneer · 50 g' })).toBeInTheDocument();
  });

  it('does not promise an extra the recipe no longer offers', async () => {
    open(`${paneerRice}?extras=TOFU,SPINACH`);
    await userEvent.click(await screen.findByRole('button', { name: 'Cook this' }));
    const sheet = await screen.findByRole('dialog');
    expect(sheet).toHaveTextContent('With spinach');
    expect(sheet).not.toHaveTextContent('tofu');
  });

  it('allows six extras at most', async () => {
    household().diet = null;
    open(paneerRice);
    const customise = within(await screen.findByRole('region', { name: 'Make it yours' }));
    for (const name of [/^Paneer/, /^Eggs/, /^Chicken/, /^Spinach/, /^Mushroom/, /^Carrot/]) await userEvent.click(customise.getByRole('button', { name }));
    await userEvent.click(customise.getByRole('button', { name: /^Green peas/ }));
    expect(await screen.findByText('You can add up to 6 extras')).toBeInTheDocument();
    expect(customise.getByRole('button', { name: /^Green peas/ })).toHaveAttribute('aria-pressed', 'false');
  });

  it('plans the meal as chosen, and the meal plan opens it that way', async () => {
    const router = open(`${paneerRice}?servings=4&spice=HOT&extras=SPINACH,NOPE`);
    await userEvent.click(await screen.findByRole('button', { name: 'Cook this' }));
    const sheet = within(await screen.findByRole('dialog'));
    expect(sheet.getByText('Your version: Hot · With spinach')).toBeInTheDocument();
    expect(sheet.getByText('4 servings')).toBeInTheDocument();
    await userEvent.click(sheet.getByRole('button', { name: 'Tomorrow' }));
    await userEvent.click(sheet.getByRole('button', { name: 'Plan meal' }));
    await waitFor(() => expect(db.mealPlans.at(-1)).toMatchObject({ recipeId: 'rec-paneer-fried-rice', servings: 4, spiceLevel: 'HOT', extras: ['SPINACH'] }));

    await router.navigate('/kitchen/meals');
    await screen.findAllByRole('button', { name: 'Options for Paneer fried rice' });
    expect(screen.getByText('4 servings')).toBeInTheDocument();
    const links = screen.getAllByRole('link', { name: /Paneer fried rice/ }).map((a) => a.getAttribute('href'));
    expect(links).toContain(`${paneerRice}?servings=4&spice=HOT&extras=SPINACH`);
    expect(screen.getAllByText('With spinach').length).toBeGreaterThan(0);
  });
});
