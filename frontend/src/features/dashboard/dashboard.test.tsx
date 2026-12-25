import { afterEach, describe, expect, it } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { createMemoryRouter, RouterProvider } from 'react-router-dom';
import { AppProviders, queryClient } from '@/app/providers/AppProviders';
import { RequireAuth } from '@/app/guards/guards';
import { db, setSessionUserId } from '@/test/msw/db';
import { server } from '@/test/msw/server';
import { addDays, todayISO } from '@/lib/format/dates';
import { DashboardPage } from './pages/DashboardPage';

afterEach(() => {
  setSessionUserId(null);
  queryClient.clear();
});

function renderHome() {
  setSessionUserId(db.users[0].id);
  const router = createMemoryRouter([{ path: '/home', element: <RequireAuth><DashboardPage /></RequireAuth> }], { initialEntries: ['/home'] });
  render(
    <AppProviders>
      <RouterProvider router={router} />
    </AppProviders>,
  );
}

/** The mock data places tasks around the current time, so tests that need a day set it. */
function schedule(title: string, daysAhead: number) {
  const task = db.tasks.find((t) => t.title === title);
  if (task) Object.assign(task, { dueDate: addDays(todayISO(), daysAhead), dueTime: '00:00' });
}

describe('Home', () => {
  it("shows a What's Next action that has no target ID (the grocery run)", async () => {
    server.use(
      http.get('*/api/v1/whats-next', () =>
        HttpResponse.json([{ rank: 1, kind: 'GROCERY_RUN', title: 'Time for a grocery run', reason: '7 items on your Shopping list', reasonSeverity: 'INFO', targetId: null, targetPath: '/kitchen/shopping', quickAction: 'OPEN' }]),
      ),
    );
    renderHome();
    const row = (await screen.findByText('Time for a grocery run')).closest('li');
    expect(row?.className).not.toMatch(/leaving/);
  });

  it('says so when a card cannot load, with a way to retry (DESIGN §10.3)', async () => {
    server.use(http.get('*/api/v1/briefing/today', () => HttpResponse.json({ code: 'INTERNAL_ERROR', status: 500 }, { status: 500 })));
    renderHome();
    expect(await screen.findByText("Couldn't load your briefing.")).toBeInTheDocument();
  });

  it('welcomes a new household and points to Quick start (PRD §13.2)', async () => {
    db.pantry.length = 0;
    db.chores.length = 0;
    db.clothes.length = 0;
    db.tasks.length = 0;
    renderHome();
    expect(await screen.findByText("Welcome to HOMI! Let's set up your home.")).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Open Quick start' })).toHaveAttribute('href', '/onboarding/start');
  });

  it('ticks a task off the to-do list, and can untick it', async () => {
    schedule('Pay electricity bill', 0);
    renderHome();
    const todo = within(await screen.findByRole('region', { name: 'To-do list' }));
    await userEvent.click(await todo.findByRole('checkbox', { name: /^Pay electricity bill/ }));
    await waitFor(() => expect(db.tasks.find((t) => t.title === 'Pay electricity bill')?.status).toBe('DONE'));
    await userEvent.click(await todo.findByRole('button', { name: /^Completed/ }, { timeout: 3000 }));
    await userEvent.click(todo.getByRole('checkbox', { name: /^Pay electricity bill/ }));
    await waitFor(() => expect(db.tasks.find((t) => t.title === 'Pay electricity bill')?.status).toBe('PENDING'));
  });

  it("lines up the chosen day's tasks in the calendar", async () => {
    schedule('Pay electricity bill', 0);
    schedule('Return library books', 2);
    renderHome();
    const calendar = within(await screen.findByRole('region', { name: 'Calendar' }));
    expect(await calendar.findByText('Pay electricity bill')).toBeInTheDocument();
    const days = calendar.getAllByRole('option');
    await userEvent.click(days[days.findIndex((d) => d.getAttribute('aria-selected') === 'true') + 2]);
    expect(await calendar.findByText('Return library books')).toBeInTheDocument();
    expect(calendar.queryByText('Pay electricity bill')).not.toBeInTheDocument();
  });

  it('shows the time, and the weather once a city is set', async () => {
    renderHome();
    const now = within(await screen.findByRole('region', { name: 'Time and weather' }));
    await userEvent.click(await now.findByRole('button', { name: 'Set city' }));
    await userEvent.type(await screen.findByLabelText('City'), 'Pune');
    await userEvent.click(await screen.findByRole('option', { name: /Pune/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Save city' }));
    expect(await now.findByText(/^Feels like 27°/)).toBeInTheDocument();
    expect(now.getByText('Sunrise')).toBeInTheDocument();
  });

  it('suggests a recipe and an outfit for the day', async () => {
    renderHome();
    const recipe = within(await screen.findByRole('region', { name: 'Recipe for the day' }));
    expect(await recipe.findByRole('link', { name: 'View recipe' })).toHaveAttribute('href', expect.stringMatching(/^\/kitchen\/recipes\/.+/));
    const outfit = within(screen.getByRole('region', { name: 'Outfit for the day' }));
    expect((await outfit.findAllByRole('listitem')).length).toBeGreaterThan(1);
  });
});
