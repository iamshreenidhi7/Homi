import { http, HttpResponse } from 'msw';
import type {
  City,
  ClothingCategory,
  ClothingType,
  ClothingItem,
  DayWeather,
  Occasion,
  OutfitExtra,
  OutfitOption,
  OutfitOptionsRequest,
  OutfitOptionsResponse,
  StylePriority,
  Trip,
  TripSummary,
  TripUpdate,
  TripWrite,
  WardrobeGap,
} from '@/api/contract';
import { addDays, daysBetween, weekdayCode } from '@/lib/format/dates';
import { CLOTHING_CATEGORY_LABELS, COLOUR_LABELS, OCCASION_LABELS } from '@/lib/format/labels';
import { db, nowIso, save, stripUser, today, uid, type ClothingRec, type TripRec } from '../db';
import { BASE, body, guard, noContent, notFound, problem, requireUser, saveWithPhoto, uploadedPhoto } from '../http';
import { suggestionsFor } from './misc';

/**
 * A small stand-in for the smart wardrobe (ADR 0032). The real rules live in the backend's `Stylist` and `TripPlanner`;
 * this gives screens believable data in every state.
 */
const CITIES: City[] = [
  { name: 'Pune', region: 'Maharashtra, India', latitude: 18.52, longitude: 73.86 },
  { name: 'Mumbai', region: 'Maharashtra, India', latitude: 19.07, longitude: 72.88 },
  { name: 'Manali', region: 'Himachal Pradesh, India', latitude: 32.26, longitude: 77.17 },
  { name: 'Bengaluru', region: 'Karnataka, India', latitude: 12.97, longitude: 77.59 },
];
const BAG_SPACE = { DAYPACK: 10, BACKPACK: 22, SUITCASE: 45 } as const;
const SPACE: Record<ClothingCategory, number> = { TOP: 2, BOTTOM: 3, DRESS: 3, KURTA_SET: 3, OUTERWEAR: 5, FOOTWEAR: 4, ACCESSORY: 1 };

function weatherFor(city: City, date: string): DayWeather {
  const isCold = city.latitude > 30;
  const isWet = Number(date.slice(8)) % 3 === 0;
  const maxC = isCold ? 9 : 29;
  return {
    date,
    condition: isWet ? 'RAIN' : 'CLEAR',
    minC: maxC - 11,
    maxC,
    feelsLikeC: maxC - 2,
    rainChance: daysBetween(today(), date) > 14 ? null : isWet ? 80 : 5,
    windKph: 9,
    source: daysBetween(today(), date) > 14 ? 'TYPICAL' : 'FORECAST',
  };
}

function understand(b: OutfitOptionsRequest): OutfitOptionsResponse['understood'] {
  const words = ` ${(b.text ?? '').toLowerCase()} `;
  const has = (...list: string[]) => list.some((w) => words.includes(w));
  const date = b.date ?? (has('tomorrow') ? addDays(today(), 1) : today());
  const occasion: Occasion =
    b.occasion ??
    (has('party') ? 'PARTY' : has('wedding', 'puja', 'diwali') ? 'ETHNIC_FESTIVE' : has('interview', 'formal') ? 'FORMAL' : has('gym') ? 'GYM' : has('office', 'college') ? 'COLLEGE_OFFICE' : ['SAT', 'SUN'].includes(weekdayCode(date)) ? 'CASUAL' : 'COLLEGE_OFFICE');
  const wishes: StylePriority[] = [...(has('comfy', 'comfortable') ? (['COMFORT'] as const) : []), ...(has('warm') ? (['WARMTH'] as const) : [])];
  const colour = (Object.keys(COLOUR_LABELS) as (keyof typeof COLOUR_LABELS)[]).find((c) => has(` ${COLOUR_LABELS[c].toLowerCase()} `));
  const occasionGuessed = !b.occasion && Boolean(b.text?.trim()) && !has('party', 'wedding', 'puja', 'diwali', 'interview', 'formal', 'gym', 'office', 'college');
  return { occasion, occasionGuessed, date, priorities: Array.from(new Set([...wishes, ...(b.priorities ?? [])])), colour: b.colour ?? colour ?? null };
}

function toOption(items: ClothingItem[], index: number, occasion: Occasion, weather: DayWeather | null): OutfitOption {
  const isWet = weather?.condition === 'RAIN' && !items.some((i) => i.rainReady);
  return {
    title: ['Best overall', 'A different look', 'Another option'][index] ?? 'Another option',
    items,
    score: 88 - index * 9 - (isWet ? 10 : 0),
    aspects: [
      { aspect: 'OCCASION', score: 100 },
      ...(weather ? [{ aspect: 'WEATHER' as const, score: isWet ? 45 : 90 }] : []),
    ],
    pros: [`Everything here suits ${OCCASION_LABELS[occasion].toLowerCase()}`, ...(weather && !isWet ? [`Comfortable at ${weather.feelsLikeC}°`] : [])],
    cons: isWet ? ["Rain is likely and nothing here is rain-ready"] : ['No statement piece, so it looks understated'],
    extras: [],
  };
}

const IDEAS: [ClothingType, string][] = [
  ['JACKET', 'A denim or bomber jacket'],
  ['BLAZER', 'A tailored blazer'],
  ['SWEATER_HOODIE', 'A soft sweater or hoodie'],
  ['EARRINGS', 'Small studs or hoops'],
  ['BRACELET', 'A slim bracelet'],
  ['RING', 'A simple band'],
  ['NECKLACE', 'A fine chain or pendant'],
  ['BAG', 'A sling or tote bag'],
  ['SCARF', 'A light printed scarf'],
  ['CAP', 'A baseball cap or sun hat'],
  ['OTHER_ACCESSORY', 'A watch or a belt'],
];
const LAYERS: ClothingType[] = ['JACKET', 'BLAZER', 'SWEATER_HOODIE'];

function extrasFor(userId: string, occasion: Occasion): OutfitExtra[] {
  return IDEAS.map(([clothingType, idea]) => {
    const items = db.clothes.filter((c) => c.userId === userId && c.clothingType === clothingType && c.occasions.includes(occasion)).map(stripUser);
    const isLayer = LAYERS.includes(clothingType);
    return {
      category: isLayer ? 'OUTERWEAR' : 'ACCESSORY',
      clothingType,
      fit: clothingType === 'JACKET' ? 'RECOMMENDED' : 'OPTIONAL',
      reason: isLayer ? 'An optional layer if it turns cooler' : 'A small finishing touch',
      items,
      idea: items.length ? null : idea,
    };
  });
}

const gapFor = (category: ClothingCategory, occasion: Occasion): WardrobeGap => ({
  category,
  title: `A ${CLOTHING_CATEGORY_LABELS[category].toLowerCase()} for ${OCCASION_LABELS[occasion].toLowerCase()}`,
  reason: 'Without one, HOMI cannot put a full outfit together.',
});
const RAIN_GAP: WardrobeGap = { category: 'OUTERWEAR', title: 'A rain jacket', reason: 'Rain is likely and nothing you own is rain-ready.' };

function gapsFor(userId: string, occasion: Occasion, missing: ClothingCategory[], isWet: boolean): WardrobeGap[] {
  const hasRainwear = db.clothes.some((c) => c.userId === userId && c.rainReady);
  return [...missing.map((c) => gapFor(c, occasion)), ...(isWet && !hasRainwear ? [RAIN_GAP] : [])];
}

const itemsOf = (userId: string, ids: string[]) => db.clothes.filter((c) => c.userId === userId && ids.includes(c.id)).map(stripUser);

function toTrip(t: TripRec): Trip {
  const plans = t.occasions.map((occasion) => suggestionsFor(t.userId, occasion, null, 0, t.leftOut));
  const days: Trip['days'] = t.occasions.map((occasion, i) => {
    const date = addDays(t.startsOn, i);
    const weather = weatherFor(t.city, date);
    const options = plans[i].suggestions;
    const fixed = t.packed ? (t.packed[date] ?? []) : t.chosen?.[date];
    const items = fixed ? itemsOf(t.userId, fixed) : options.length ? options[i % options.length].items : [];
    return { date, occasion, weather, outfit: items.length ? toOption(items, 0, occasion, weather) : null, chosen: Boolean(t.chosen?.[date]) };
  });
  const clothes = new Map<string, Trip['clothes'][number]>();
  days.forEach((d, i) =>
    d.outfit?.items.forEach((item) => {
      const known = clothes.get(item.id) ?? { key: item.id, item, wornDates: [], wornInTransit: i === 0 };
      known.wornDates.push(d.date);
      clothes.set(item.id, known);
    }),
  );
  const isWet = days.some((d) => d.weather?.condition === 'RAIN');
  const packed = Array.from(clothes.values()).filter((c) => !c.wornInTransit);
  const gaps = t.occasions.flatMap((o, i) => gapsFor(t.userId, o, plans[i].missingCategories, isWet));
  return {
    id: t.id,
    city: t.city,
    startsOn: t.startsOn,
    endsOn: t.endsOn,
    bag: t.bag,
    days,
    clothes: Array.from(clothes.values()),
    essentials: [
      { key: 'UNDERWEAR', label: 'Underwear', quantity: days.length + 1, reason: 'One for each day and a spare' },
      { key: 'TOILETRIES', label: 'Toiletries', quantity: 1, reason: 'For every trip' },
      { key: 'CHARGER', label: 'Phone charger', quantity: 1, reason: 'For every trip' },
      ...(isWet ? [{ key: 'UMBRELLA', label: 'Umbrella', quantity: 1, reason: 'Rain is likely' }] : []),
    ],
    packedKeys: t.packedKeys,
    packed: Boolean(t.packed),
    leftOut: itemsOf(t.userId, t.leftOut ?? []),
    spaceUsed: packed.reduce((sum, c) => sum + SPACE[c.item.category], 0),
    capacity: BAG_SPACE[t.bag],
    tips: ['Wear your bulkiest shoes and layer on the way.'],
    gaps: gaps.filter((g, i) => gaps.findIndex((x) => x.title === g.title) === i).slice(0, 4),
  };
}

const toSummary = ({ id, city, startsOn, endsOn, bag, packed }: TripRec): TripSummary => ({ id, city, startsOn, endsOn, bag, packed: Boolean(packed) });

/** Longer trips start and end with a casual travel day. */
function spread(days: number, purposes: Occasion[]): Occasion[] {
  return Array.from({ length: days }, (_, i) => (days > 2 && (i === 0 || i === days - 1) ? 'CASUAL' : purposes[(days > 2 ? i - 1 : i) % purposes.length]));
}

export const smartWardrobeHandlers = [
  http.post(`${BASE}/wardrobe/items/from-photo`, guard(async ({ request }) => {
    const user = requireUser(request);
    const form = await request.clone().formData();
    const category = form.get('category') as ClothingCategory;
    const photoUrl = await uploadedPhoto(request);
    const rec: ClothingRec = {
      id: uid('cloth'),
      userId: user.id,
      name: null,
      category,
      clothingType: form.get('clothingType') as ClothingType | null,
      garmentType: null,
      colour: 'NAVY',
      pattern: 'SOLID',
      occasions: ['CASUAL', 'COLLEGE_OFFICE'],
      seasons: ['ALL'],
      warmth: category === 'OUTERWEAR' ? 'WARM' : 'MEDIUM',
      rainReady: false,
      tagSource: 'PHOTO',
      needsReview: true,
      photoUrl,
      thumbnailUrl: photoUrl,
      lastWornOn: null,
      createdAt: nowIso(),
    };
    db.clothes.push(rec);
    saveWithPhoto();
    return HttpResponse.json({ ...stripUser(rec), warnings: [] }, { status: 201 });
  })),
  http.post(`${BASE}/outfits/options`, guard(async ({ request }) => {
    const user = requireUser(request);
    const b = await body<OutfitOptionsRequest>(request);
    const understood = understand(b);
    const city = db.weatherCities[user.id] ?? null;
    const weather = city ? weatherFor(city, understood.date) : null;
    const found = suggestionsFor(user.id, understood.occasion, null, b.shuffle ?? 0);
    const answer: OutfitOptionsResponse = {
      understood,
      city,
      weather,
      options: found.suggestions.map((s, i) => ({ ...toOption(s.items, i, understood.occasion, weather), extras: extrasFor(user.id, understood.occasion) })),
      missingCategories: found.missingCategories,
      gaps: gapsFor(user.id, understood.occasion, found.missingCategories, weather?.condition === 'RAIN'),
      warnings: [],
    };
    return HttpResponse.json(answer);
  })),
  http.get(`${BASE}/wardrobe/weather-city`, guard(({ request }) => HttpResponse.json({ city: db.weatherCities[requireUser(request).id] ?? null }))),
  http.put(`${BASE}/wardrobe/weather-city`, guard(async ({ request }) => {
    const user = requireUser(request);
    const city = await body<City>(request);
    db.weatherCities[user.id] = city;
    save();
    return HttpResponse.json({ city });
  })),
  http.delete(`${BASE}/wardrobe/weather-city`, guard(({ request }) => {
    delete db.weatherCities[requireUser(request).id];
    save();
    return noContent();
  })),
  http.post(`${BASE}/wardrobe/cities/search`, guard(async ({ request }) => {
    requireUser(request);
    const { name } = await body<{ name: string }>(request);
    return HttpResponse.json(CITIES.filter((c) => c.name.toLowerCase().startsWith(name.trim().toLowerCase())));
  })),
  http.get(`${BASE}/wardrobe/trips`, guard(({ request }) => {
    const user = requireUser(request);
    return HttpResponse.json(db.trips.filter((t) => t.userId === user.id).map(toSummary));
  })),
  http.post(`${BASE}/wardrobe/trips`, guard(async ({ request }) => {
    const user = requireUser(request);
    const b = await body<TripWrite>(request);
    const days = daysBetween(b.startsOn, b.endsOn) + 1;
    if (days < 1 || days > 21 || b.startsOn < today() || !b.purposes?.length) return problem(400, 'VALIDATION_FAILED');
    const rec: TripRec = { id: uid('trip'), userId: user.id, city: { ...b.city, region: b.city.region ?? null }, startsOn: b.startsOn, endsOn: b.endsOn, bag: b.bag, occasions: spread(days, b.purposes), packedKeys: [] };
    db.trips.push(rec);
    save();
    return HttpResponse.json(toTrip(rec), { status: 201 });
  })),
  http.get(`${BASE}/wardrobe/trips/:id`, guard(({ request, params }) => {
    const user = requireUser(request);
    const t = db.trips.find((x) => x.id === params.id && x.userId === user.id);
    return t ? HttpResponse.json(toTrip(t)) : notFound();
  })),
  http.patch(`${BASE}/wardrobe/trips/:id`, guard(async ({ request, params }) => {
    const user = requireUser(request);
    const t = db.trips.find((x) => x.id === params.id && x.userId === user.id);
    if (!t) return notFound();
    const b = await body<TripUpdate>(request);
    if (b.dayOccasions && b.dayOccasions.length !== t.occasions.length) return problem(400, 'VALIDATION_FAILED');
    if (b.packed === false) t.packed = null;
    if (t.packed && (b.bag || b.dayOccasions || b.dayOutfit || b.leftOutIds)) return problem(409, 'INVALID_STATE');
    if (b.bag) t.bag = b.bag;
    const chosen = { ...t.chosen };
    if (b.dayOccasions) {
      const before = t.occasions;
      b.dayOccasions.forEach((o, i) => (o === before[i] ? undefined : delete chosen[addDays(t.startsOn, i)]));
      t.occasions = b.dayOccasions;
    }
    if (b.leftOutIds) {
      const leftOut = b.leftOutIds;
      t.leftOut = leftOut;
      Object.keys(chosen).forEach((date) => {
        chosen[date] = chosen[date].filter((id) => !leftOut.includes(id));
        if (!chosen[date].length) delete chosen[date];
      });
    }
    if (b.dayOutfit) {
      const { date, clothingItemIds } = b.dayOutfit;
      if (clothingItemIds.length) chosen[date] = clothingItemIds;
      else delete chosen[date];
      t.leftOut = t.leftOut?.filter((id) => !clothingItemIds.includes(id));
    }
    t.chosen = chosen;
    if (b.packedKeys) t.packedKeys = b.packedKeys;
    if (b.packed && !t.packed) t.packed = Object.fromEntries(toTrip(t).days.map((d) => [d.date, d.outfit?.items.map((i) => i.id) ?? []]));
    save();
    return HttpResponse.json(toTrip(t));
  })),
  http.delete(`${BASE}/wardrobe/trips/:id`, guard(({ request, params }) => {
    const user = requireUser(request);
    const t = db.trips.find((x) => x.id === params.id && x.userId === user.id);
    if (!t) return notFound();
    db.trips = db.trips.filter((x) => x.id !== t.id);
    save();
    return noContent();
  })),
];
