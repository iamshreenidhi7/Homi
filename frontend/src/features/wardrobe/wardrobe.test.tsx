import { afterEach, beforeAll, describe, expect, it } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { createMemoryRouter, RouterProvider } from 'react-router-dom';
import { AppProviders, queryClient } from '@/app/providers/AppProviders';
import { RequireAuth } from '@/app/guards/guards';
import { tokenStore } from '@/lib/auth/tokenStore';
import type { Occasion } from '@/api/contract';
import { addDays } from '@/lib/format/dates';
import { clearSessionState } from '@/lib/hooks/useSessionState';
import { db, setSessionUserId, today, type ClothingRec } from '@/test/msw/db';
import { server } from '@/test/msw/server';
import { expectNoAxeViolations } from '@/test/ui';
import { OutfitsPage } from './pages/OutfitsPage';
import { TripPage } from './pages/TripPage';
import { TripsPage } from './pages/TripsPage';
import { WardrobePage } from './pages/WardrobePage';

const PUNE = { name: 'Pune', region: 'Maharashtra, India', latitude: 18.52, longitude: 73.86 };

beforeAll(() => {
  // jsdom has no object URLs.
  URL.createObjectURL = () => 'blob:preview';
  URL.revokeObjectURL = () => undefined;
});
afterEach(() => {
  setSessionUserId(null);
  tokenStore.set(null);
  queryClient.clear();
  clearSessionState();
});

function open(path: string) {
  setSessionUserId(db.users[0].id);
  const routes = [
    { path: '/wardrobe', element: <WardrobePage /> },
    { path: '/wardrobe/outfits', element: <OutfitsPage /> },
    { path: '/wardrobe/travel', element: <TripsPage /> },
    { path: '/wardrobe/travel/:id', element: <TripPage /> },
  ].map((r) => ({ ...r, element: <RequireAuth>{r.element}</RequireAuth> }));
  render(
    <AppProviders>
      <RouterProvider router={createMemoryRouter(routes, { initialEntries: [path] })} />
    </AppProviders>,
  );
}

const photo = (name: string) => new File(['photo'], name, { type: 'image/png' });

/** jsdom cannot send a real multipart body, so the upload answers from here; e2e J7 uploads a real photo. */
function acceptUploads(fail?: (n: number) => boolean) {
  let calls = 0;
  server.use(
    http.post('/api/v1/wardrobe/items/from-photo', () => {
      calls += 1;
      if (fail?.(calls)) return HttpResponse.json({ code: 'RATE_LIMITED', status: 429 }, { status: 429 });
      const rec: ClothingRec = { ...db.clothes[0], id: `new-${calls}`, name: null, garmentType: 'Linen shirt', needsReview: true, tagSource: 'PHOTO', pattern: 'STRIPED' };
      db.clothes.push(rec);
      return HttpResponse.json({ ...rec, warnings: [] }, { status: 201 });
    }),
  );
  return () => calls;
}

describe('adding clothes (S25, ADR 0032)', () => {
  it('asks only for photos and the category, then shows the tags', async () => {
    const calls = acceptUploads();
    open('/wardrobe');
    await userEvent.click((await screen.findAllByRole('button', { name: 'Add clothing' }))[0]);
    const sheet = within(await screen.findByRole('dialog'));
    expect(sheet.queryByRole('radiogroup', { name: 'Colour' })).not.toBeInTheDocument();

    await userEvent.click(sheet.getByRole('button', { name: 'Add item' }));
    expect(sheet.getByText('Add at least one photo')).toBeInTheDocument();
    expect(sheet.getByText('Pick a category')).toBeInTheDocument();
    expect(calls()).toBe(0);

    await userEvent.upload(sheet.getByTestId('clothes-photos'), [photo('a.png'), photo('b.png')]);
    await userEvent.click(within(sheet.getByRole('group', { name: 'Category' })).getByRole('button', { name: 'Top' }));
    await userEvent.click(sheet.getByRole('button', { name: 'Add 2 items' }));
    expect(sheet.getByText('Pick what kind it is')).toBeInTheDocument();
    expect(calls()).toBe(0);
    await userEvent.click(within(sheet.getByRole('group', { name: 'Tops' })).getByRole('button', { name: 'Shirt or other top' }));
    await expectNoAxeViolations();
    await userEvent.click(sheet.getByRole('button', { name: 'Add 2 items' }));

    expect(await sheet.findByRole('heading', { name: '2 items added' })).toBeInTheDocument();
    expect(calls()).toBe(2);
    expect(sheet.getAllByText('Linen shirt')).toHaveLength(2);
    expect(sheet.getAllByText(/White · Striped/)).toHaveLength(2);
  });

  it('keeps a photo that failed so it can be sent again', async () => {
    acceptUploads((n) => n === 2);
    open('/wardrobe');
    await userEvent.click((await screen.findAllByRole('button', { name: 'Add clothing' }))[0]);
    const sheet = within(await screen.findByRole('dialog'));
    await userEvent.upload(sheet.getByTestId('clothes-photos'), [photo('a.png'), photo('b.png')]);
    await userEvent.click(within(sheet.getByRole('group', { name: 'Category' })).getByRole('button', { name: 'Top' }));
    await userEvent.click(sheet.getByRole('button', { name: 'Kurta' }));
    await userEvent.click(sheet.getByRole('button', { name: 'Add 2 items' }));
    await userEvent.click(await sheet.findByRole('button', { name: 'Add item' }));
    expect(await sheet.findByRole('heading', { name: '2 items added' })).toBeInTheDocument();
  });

  it('offers jewellery and other accessories, and no kind for a kurta set', async () => {
    open('/wardrobe');
    await userEvent.click((await screen.findAllByRole('button', { name: 'Add clothing' }))[0]);
    const sheet = within(await screen.findByRole('dialog'));
    await userEvent.click(sheet.getByRole('button', { name: 'Accessory' }));
    const jewellery = within(sheet.getByRole('group', { name: 'Jewellery' }));
    ['Earrings', 'Bracelet', 'Ring', 'Necklace', 'Other jewellery'].forEach((name) => expect(jewellery.getByRole('button', { name })).toBeInTheDocument());
    const others = within(sheet.getByRole('group', { name: 'Other accessories' }));
    ['Bag', 'Scarf', 'Cap', 'Gloves'].forEach((name) => expect(others.getByRole('button', { name })).toBeInTheDocument());
    await userEvent.click(sheet.getByRole('button', { name: 'Kurta or kurti set' }));
    expect(sheet.queryByRole('group', { name: 'Jewellery' })).not.toBeInTheDocument();
    expect(sheet.queryByText(/What kind of/)).not.toBeInTheDocument();
  });

  it('filters by kind within a category', async () => {
    open('/wardrobe');
    const filters = within(await screen.findByRole('group', { name: 'Filter clothes' }));
    await userEvent.click(filters.getByRole('button', { name: 'Top' }));
    await userEvent.click(within(screen.getByRole('group', { name: 'Filter by kind' })).getByRole('button', { name: 'Kurta' }));
    await waitFor(() => expect(within(screen.getByRole('list', { name: 'Clothes' })).getAllByRole('listitem')).toHaveLength(1));
    expect(screen.getByRole('button', { name: /Olive kurta/ })).toBeInTheDocument();
    await userEvent.click(filters.getByRole('button', { name: 'Top' }));
    expect(screen.queryByRole('group', { name: 'Filter by kind' })).not.toBeInTheDocument();
  });

  it('marks guessed tags until the user confirms them', async () => {
    db.clothes[0].needsReview = true;
    open('/wardrobe');
    await userEvent.click(await screen.findByRole('button', { name: /White oxford shirt.*Check tags/ }));
    const sheet = within(await screen.findByRole('dialog'));
    await userEvent.click(sheet.getByRole('button', { name: 'Tags are right' }));
    await waitFor(() => expect(db.clothes[0].needsReview).toBe(false));
    await waitFor(() => expect(screen.queryByText('Check tags')).not.toBeInTheDocument());
  });
});

describe('outfit options (S26, US-64)', () => {
  it('answers a typed request with several options, pros and cons', async () => {
    open('/wardrobe/outfits');
    await userEvent.type(await screen.findByLabelText('What are you dressing for?'), 'office tomorrow, comfy');
    await userEvent.click(screen.getByRole('button', { name: 'Get outfits' }));

    await waitFor(() => expect(screen.getByRole('button', { name: 'Comfortable' })).toHaveAttribute('aria-pressed', 'true'));
    expect(screen.getByRole('radio', { name: 'College or office' })).toBeChecked();
    expect(screen.getByLabelText('Day')).toHaveValue(addDays(today(), 1));
    expect(screen.getAllByRole('list', { name: 'Pros' }).length).toBeGreaterThan(1);
    expect(screen.getAllByRole('list', { name: 'Cons' }).length).toBeGreaterThan(1);
    // Wearing is logged for today only.
    expect(screen.queryByRole('button', { name: 'Wear today' })).not.toBeInTheDocument();
  });

  it('shows no outfits until the user asks for some, then grades them on the occasion and the weather', async () => {
    db.weatherCities[db.users[0].id] = PUNE;
    open('/wardrobe/outfits');
    expect(await screen.findByText("What's the occasion?")).toBeInTheDocument();
    expect(screen.getByText('Pune, today')).toBeInTheDocument();
    expect(screen.queryByRole('list', { name: 'Outfit ideas' })).not.toBeInTheDocument();
    expect(screen.queryByRole('radio', { name: 'Party' })).not.toBeInTheDocument();

    await userEvent.type(screen.getByLabelText('What are you dressing for?'), 'college');
    await userEvent.click(screen.getByRole('button', { name: 'Get outfits' }));
    const card = within(within(await screen.findByRole('list', { name: 'Outfit ideas' })).getAllByRole('listitem')[0]);
    expect(card.getAllByRole('progressbar').map((bar) => bar.getAttribute('aria-label'))).toEqual(['Occasion', 'Weather']);

    // Clearing the box puts the outfits away again.
    await userEvent.clear(screen.getByLabelText('What are you dressing for?'));
    await userEvent.click(screen.getByRole('button', { name: 'Get outfits' }));
    expect(await screen.findByText("What's the occasion?")).toBeInTheDocument();
  });

  it('keeps the rest of what was understood when one control changes', async () => {
    open('/wardrobe/outfits');
    await userEvent.type(await screen.findByLabelText('What are you dressing for?'), 'office tomorrow, comfy');
    await userEvent.click(screen.getByRole('button', { name: 'Get outfits' }));
    await waitFor(() => expect(screen.getByRole('button', { name: 'Comfortable' })).toHaveAttribute('aria-pressed', 'true'));
    await userEvent.click(screen.getByRole('radio', { name: 'Casual' }));
    await waitFor(() => expect(screen.getByRole('radio', { name: 'Casual' })).toBeChecked());
    expect(screen.getByRole('button', { name: 'Comfortable' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByLabelText('Day')).toHaveValue(addDays(today(), 1));
  });

  it('shows the forecast once a city is set', async () => {
    open('/wardrobe/outfits');
    await userEvent.click(await screen.findByRole('button', { name: 'Set city' }));
    const sheet = within(await screen.findByRole('dialog'));
    await userEvent.type(sheet.getByRole('combobox', { name: 'City' }), 'Pun');
    await userEvent.click(await sheet.findByRole('option', { name: /Pune/ }));
    await userEvent.click(sheet.getByRole('button', { name: 'Save city' }));
    expect(await screen.findByText('Pune, today')).toBeInTheDocument();
    const panel = within(screen.getByRole('region', { name: 'Weather' }));
    expect(panel.getByText('27°C')).toBeInTheDocument();
    expect(panel.getByText('18° to 29°')).toBeInTheDocument();
    expect(panel.getByText('Chance of rain')).toBeInTheDocument();
  });

  it('says so when it cannot tell the occasion', async () => {
    open('/wardrobe/outfits');
    await userEvent.type(await screen.findByLabelText('What are you dressing for?'), 'something nice');
    await userEvent.click(screen.getByRole('button', { name: 'Get outfits' }));
    expect(await screen.findByText(/couldn't tell the occasion/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('radio', { name: 'Party' }));
    await waitFor(() => expect(screen.queryByText(/couldn't tell the occasion/)).not.toBeInTheDocument());
  });

  it('adds layers and accessories to an outfit, within the limits', async () => {
    const extra = (name: string, category: ClothingRec['category'], clothingType: ClothingRec['clothingType']) =>
      db.clothes.push({ ...db.clothes[0], id: name, name, category, clothingType, occasions: ['COLLEGE_OFFICE'], lastWornOn: today() });
    extra('Silver studs', 'ACCESSORY', 'EARRINGS');
    extra('Gold hoops', 'ACCESSORY', 'EARRINGS');
    extra('Tan tote', 'ACCESSORY', 'BAG');
    extra('Thin band', 'ACCESSORY', 'RING');
    extra('Fine chain', 'ACCESSORY', 'NECKLACE');
    extra('Navy blazer', 'OUTERWEAR', 'BLAZER');
    open('/wardrobe/outfits');
    await userEvent.type(await screen.findByLabelText('What are you dressing for?'), 'office today');
    await userEvent.click(screen.getByRole('button', { name: 'Get outfits' }));
    await screen.findAllByRole('button', { name: 'Navy blazer' });
    const card = within(within(screen.getByRole('list', { name: 'Outfit ideas' })).getByRole('heading', { name: 'Best overall' }).closest('li') as HTMLElement);
    const chip = (name: string) => card.getByRole('button', { name });
    const watch = card.queryByRole('button', { name: 'Black watch' });
    if (watch?.getAttribute('aria-pressed') === 'true') await userEvent.click(watch);

    expect(card.getByText('Idea: A denim or bomber jacket')).toBeInTheDocument();
    await userEvent.click(chip('Navy blazer'));
    await userEvent.click(chip('Silver studs'));
    await userEvent.click(chip('Gold hoops'));
    expect(chip('Silver studs')).toHaveAttribute('aria-pressed', 'false');
    await userEvent.click(chip('Tan tote'));
    await userEvent.click(chip('Thin band'));
    await userEvent.click(chip('Fine chain'));
    expect(card.getByText(/up to 3 accessories/)).toBeInTheDocument();
    expect(chip('Fine chain')).toHaveAttribute('aria-pressed', 'false');
    await expectNoAxeViolations();

    await userEvent.click(card.getByRole('button', { name: 'Save' }));
    await waitFor(() => expect(db.outfits.some((o) => ['Navy blazer', 'Gold hoops', 'Tan tote', 'Thin band'].every((id) => o.itemIds.includes(id)))).toBe(true));
  }, 15_000);

  it('says what to upload when no outfit is possible', async () => {
    db.clothes = db.clothes.filter((c) => c.category === 'BOTTOM');
    open('/wardrobe/outfits');
    await userEvent.type(await screen.findByLabelText('What are you dressing for?'), 'office');
    await userEvent.click(screen.getByRole('button', { name: 'Get outfits' }));
    expect(await screen.findByText(/No complete outfit for/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: /^Upload: A top/ }));
    const sheet = within(await screen.findByRole('dialog'));
    expect(within(sheet.getByRole('group', { name: 'Category' })).getByRole('button', { name: 'Top' })).toHaveAttribute('aria-pressed', 'true');
  });
});

describe('travel (S34, S35)', () => {
  it('plans a trip and ticks off the packing list', async () => {
    open('/wardrobe/travel');
    await userEvent.click((await screen.findAllByRole('button', { name: 'Plan a trip' }))[0]);
    const sheet = within(await screen.findByRole('dialog'));
    await userEvent.click(sheet.getByRole('button', { name: 'Plan my bag' }));
    expect(sheet.getByText('Pick a city from the list')).toBeInTheDocument();
    await userEvent.type(sheet.getByRole('combobox', { name: 'Where to?' }), 'Pune');
    await userEvent.click(await sheet.findByRole('option', { name: /Pune/ }));
    await userEvent.click(sheet.getByRole('button', { name: 'Plan my bag' }));

    expect(await screen.findByRole('heading', { name: 'Trip to Pune' })).toBeInTheDocument();
    expect(screen.getAllByRole('combobox', { name: /^Plan for/ })).toHaveLength(3);
    await expectNoAxeViolations();
    await userEvent.click(screen.getByRole('checkbox', { name: 'Pack Toiletries' }));
    await userEvent.click(screen.getByRole('checkbox', { name: 'Pack Phone charger' }));
    expect(screen.getByText(/^2 of \d+ packed$/)).toBeInTheDocument();
    await waitFor(() => expect(db.trips[0].packedKeys).toEqual(['TOILETRIES', 'CHARGER']));
  });

  const planned = (occasions: Occasion[]) =>
    db.trips.push({ id: 'trip-1', userId: db.users[0].id, city: PUNE, startsOn: addDays(today(), 1), endsOn: addDays(today(), occasions.length), bag: 'SUITCASE', occasions, packedKeys: [] });

  it('swaps a piece the user does not want to carry on one day', async () => {
    planned(['CASUAL']);
    db.clothes.push({ ...db.clothes[0], id: 'hoodie', name: 'Grey hoodie', category: 'TOP', clothingType: 'HOODIE' });
    db.clothes.push({ ...db.clothes[0], id: 'dress', name: 'Linen dress', category: 'DRESS', clothingType: null });
    open('/wardrobe/travel/trip-1');
    await userEvent.click(await screen.findByRole('button', { name: /^Change pieces for/ }));
    const sheet = within(await screen.findByRole('dialog'));
    const outfit = within(sheet.getByRole('group', { name: 'In this outfit' }));
    await userEvent.click(sheet.getByRole('button', { name: 'Top' }));
    await userEvent.click(await sheet.findByRole('button', { name: 'Grey hoodie' }));
    expect(sheet.getByRole('button', { name: 'Grey hoodie' })).toHaveAttribute('aria-pressed', 'true');
    // A dress takes the place of the top and the bottom.
    await userEvent.click(sheet.getByRole('button', { name: 'Dress' }));
    await userEvent.click(await sheet.findByRole('button', { name: 'Linen dress' }));
    expect(outfit.queryByRole('button', { name: 'Remove Grey hoodie' })).not.toBeInTheDocument();
    await expectNoAxeViolations();
    await userEvent.click(sheet.getByRole('button', { name: 'Use these pieces' }));

    expect(await screen.findByText('Your pick')).toBeInTheDocument();
    // Leaving one piece out keeps the rest of the pick.
    await userEvent.click(screen.getByRole('button', { name: 'Leave out White sneakers' }));
    expect(await screen.findByText('No shoes for this day.')).toBeInTheDocument();
    expect(screen.getByText('Your pick')).toBeInTheDocument();
    expect(Object.values(db.trips[0].chosen ?? {})[0]).toContain('dress');
    await userEvent.click(screen.getByRole('button', { name: /^Change pieces for/ }));
    await userEvent.click(await screen.findByRole('button', { name: "Use HOMI's suggestion" }));
    await waitFor(() => expect(screen.queryByText('Your pick')).not.toBeInTheDocument());
  }, 15_000);

  it('leaves a piece at home and brings it back', async () => {
    planned(['CASUAL', 'CASUAL']);
    open('/wardrobe/travel/trip-1');
    const list = await screen.findByRole('list', { name: 'Clothes to pack' });
    const leave = within(list).getAllByRole('button', { name: /^Leave out / })[0];
    const name = (leave.getAttribute('aria-label') ?? '').replace('Leave out ', '');
    await userEvent.click(leave);
    const home = within(await screen.findByRole('group', { name: 'Staying home' }));
    expect(screen.queryByRole('button', { name: `Leave out ${name}` })).not.toBeInTheDocument();
    await userEvent.click(home.getByRole('button', { name }));
    await waitFor(() => expect(screen.queryByRole('group', { name: 'Staying home' })).not.toBeInTheDocument());
    expect(db.trips[0].leftOut).toEqual([]);
  });

  it('finalises the suitcase, and unpacks it again', async () => {
    planned(['CASUAL', 'CASUAL']);
    open('/wardrobe/travel/trip-1');
    await userEvent.click(await screen.findByRole('button', { name: 'Mark suitcase as packed' }));
    const dialog = within(await screen.findByRole('alertdialog'));
    expect(dialog.getByText(/ticked yet/)).toBeInTheDocument();
    await userEvent.click(dialog.getByRole('button', { name: 'Everything is packed' }));

    expect(await screen.findByText(/Your suitcase is packed/)).toBeInTheDocument();
    const [, done, all] = (screen.getByText(/^\d+ of \d+ packed$/).textContent ?? '').match(/(\d+) of (\d+)/) ?? [];
    expect(done).toBe(all);
    expect(screen.queryByRole('button', { name: /^Change pieces|^Leave / })).not.toBeInTheDocument();
    expect(screen.getAllByRole('combobox', { name: /^Plan for/ })[0]).toBeDisabled();
    await expectNoAxeViolations();

    await userEvent.click(screen.getByRole('button', { name: 'Unpack to make changes' }));
    expect(await screen.findByRole('button', { name: 'Mark suitcase as packed' })).toBeInTheDocument();
    expect(db.trips[0].packed).toBeNull();
  });

  it("changes a day's occasion and deletes the trip", async () => {
    db.trips.push({ id: 'trip-1', userId: db.users[0].id, city: PUNE, startsOn: addDays(today(), 1), endsOn: addDays(today(), 2), bag: 'BACKPACK', occasions: ['CASUAL', 'CASUAL'], packedKeys: [] });
    open('/wardrobe/travel/trip-1');
    const plans = await screen.findAllByRole('combobox', { name: /^Plan for/ });
    await userEvent.selectOptions(plans[1], 'FORMAL');
    await waitFor(() => expect(db.trips[0].occasions).toEqual(['CASUAL', 'FORMAL']));

    await userEvent.click(screen.getByRole('button', { name: 'More actions for this trip' }));
    await userEvent.click(await screen.findByRole('menuitem', { name: 'Delete trip' }));
    await userEvent.click(await screen.findByRole('button', { name: 'Delete trip' }));
    expect(await screen.findByText('Pack light for your next trip.', {}, { timeout: 5_000 })).toBeInTheDocument();
    expect(db.trips).toHaveLength(0);
  });
});
