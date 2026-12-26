import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http } from 'msw';
import { createMemoryRouter, RouterProvider } from 'react-router-dom';
import { AppProviders, queryClient } from '@/app/providers/AppProviders';
import { PublicOnly, RequireAuth } from '@/app/guards/guards';
import { LoginPage } from '@/features/auth/pages/LoginPage';
import { SettingsPage } from '@/features/settings/pages/SettingsPage';
import { tokenStore } from '@/lib/auth/tokenStore';
import { db, setSessionUserId, type UserRec } from '@/test/msw/db';
import { BASE, problem } from '@/test/msw/http';
import { server } from '@/test/msw/server';
import { leaveTo } from './api/leaveTo';
import { LinkAlexaPage } from './pages/LinkAlexaPage';

vi.mock('./api/leaveTo', () => ({ leaveTo: vi.fn() }));

const AMAZON = 'https://pitangui.amazon.com/api/skill/link/TEST';
const LINK = `/link-alexa?client_id=homi&response_type=code&state=a%26b&redirect_uri=${encodeURIComponent(AMAZON)}`;

let user: UserRec;

beforeEach(() => {
  const member = db.users.find((u) => u.role === 'MEMBER');
  if (!member) throw new Error('No member in the mock data');
  user = member;
  setSessionUserId(user.id);
});

afterEach(() => {
  vi.mocked(leaveTo).mockClear();
  db.alexaLinks = {};
  setSessionUserId(null);
  tokenStore.set(null);
  queryClient.clear();
});

function open(path: string) {
  const router = createMemoryRouter(
    [
      { path: '/link-alexa', element: <RequireAuth><LinkAlexaPage /></RequireAuth> },
      { path: '/settings', element: <RequireAuth><SettingsPage /></RequireAuth> },
      { path: '/login', element: <PublicOnly><LoginPage /></PublicOnly> },
    ],
    { initialEntries: [path] },
  );
  render(
    <AppProviders>
      <RouterProvider router={router} />
    </AppProviders>,
  );
}

describe('linking Alexa (ADR 0035)', () => {
  it('says who is linking and returns to Amazon with the code', async () => {
    open(LINK);
    expect(await screen.findByText(`You're signed in as ${user.email}`)).toBeInTheDocument();
    expect(leaveTo).not.toHaveBeenCalled();
    await userEvent.click(screen.getByRole('button', { name: 'Link Alexa' }));
    await vi.waitFor(() => expect(leaveTo).toHaveBeenCalledWith(`${AMAZON}?state=a%26b&code=mock-code`));
  });

  it('asks to log in first and then comes back with the same request', async () => {
    setSessionUserId(null);
    open(LINK);
    await userEvent.type(await screen.findByLabelText('Email'), user.email);
    await userEvent.type(screen.getByLabelText('Password'), user.password);
    await userEvent.click(screen.getByRole('button', { name: 'Log in' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Link Alexa' }));
    await vi.waitFor(() => expect(leaveTo).toHaveBeenCalledWith(`${AMAZON}?state=a%26b&code=mock-code`));
  });

  it('never leaves the app when the server refuses the request', async () => {
    open(LINK.replace('pitangui.amazon.com', 'evil.example.com'));
    await userEvent.click(await screen.findByRole('button', { name: 'Link Alexa' }));
    expect(await screen.findByText(/^This link request isn't valid/)).toBeInTheDocument();
    expect(leaveTo).not.toHaveBeenCalled();
  });

  it('explains where to start when opened without a request', async () => {
    open('/link-alexa');
    expect(await screen.findByRole('heading', { name: 'Start in the Alexa app' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Link Alexa' })).not.toBeInTheDocument();
  });
});

describe('Alexa in Settings (ADR 0035)', () => {
  const section = async () => within(await screen.findByRole('region', { name: 'Alexa' }));

  it('shows the link and removes it after confirming', async () => {
    db.alexaLinks[user.id] = '2026-12-10T08:00:00Z';
    open('/settings');
    const alexa = await section();
    expect(await alexa.findByText('Linked since 10 Dec 2026')).toBeInTheDocument();
    await userEvent.click(alexa.getByRole('button', { name: 'Unlink' }));
    await userEvent.click(within(await screen.findByRole('alertdialog')).getByRole('button', { name: 'Unlink' }));
    expect(await alexa.findByText(/^Not linked\./)).toBeInTheDocument();
    expect(db.alexaLinks).toEqual({});
  });

  it('offers a retry when the status cannot be loaded', async () => {
    server.use(http.get(`${BASE}/voice/alexa`, () => problem(500, 'INTERNAL_ERROR')));
    open('/settings');
    expect(await (await section()).findByText("Couldn't load your Alexa link.")).toBeInTheDocument();
  });
});
