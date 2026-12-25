import { http, HttpResponse } from 'msw';
import type {
  Briefing,
  ClothingCategory, ClothingType,
  ClothingWrite,
  DeviceSchedule,
  Occasion,
  OutfitSuggestion,
  OutfitSuggestionsResponse,
  Season,
  Weekday,
  WhatsNextItem,
} from '@/api/contract';
import { addDays, formatShortDate, timeToMinutes, weekdayCode } from '@/lib/format/dates';
import { formatTime } from '@/lib/format/time';
import { OCCASION_LABELS } from '@/lib/format/labels';
import {
  cardFor,
  db,
  isTaskOverdue,
  nowIso,
  nowMinutes,
  occurrencesFor,
  pantryStatus,
  recordBatch,
  save,
  stripUser,
  tagsFor,
  toDevice,
  toOutfit,
  toPantryItem,
  today,
  uid,
  undoBatch,
  userRef,
  type ClothingRec,
  type DeviceRec,
  type OutfitRec,
  type ScheduleRec,
} from '../db';
import { typesOf } from '@/features/wardrobe/components/clothingTypes';
import { BASE, body, guard, noContent, notFound, paginate, problem, requireMember, requireUser, saveWithPhoto, snapshot, uploadedPhoto } from '../http';

// ---------- Wardrobe helpers ----------
const OUTFIT_SHAPES: ClothingCategory[][] = [
  ['TOP', 'BOTTOM', 'FOOTWEAR'],
  ['DRESS', 'FOOTWEAR'],
  ['KURTA_SET', 'FOOTWEAR'],
  ['TOP', 'BOTTOM', 'OUTERWEAR', 'FOOTWEAR'],
  ['TOP', 'BOTTOM'],
  ['DRESS'],
  ['KURTA_SET'],
];
const NEUTRALS = new Set(['BLACK', 'WHITE', 'GREY', 'NAVY', 'BEIGE', 'BROWN']);

function currentSeason(): Season {
  const month = Number(today().slice(5, 7));
  if (month >= 3 && month <= 5) return 'SUMMER';
  if (month >= 6 && month <= 9) return 'MONSOON';
  return 'WINTER';
}

export function suggestionsFor(userId: string, occasion: Occasion, season: Season | null, shuffle: number, leftOut: string[] = []): OutfitSuggestionsResponse {
  const cutoff = addDays(today(), -3);
  const fits = (c: ClothingRec) =>
    c.occasions.includes(occasion) &&
    (!season || season === 'ALL' || c.seasons.includes(season) || c.seasons.includes('ALL')) &&
    (!c.lastWornOn || c.lastWornOn < cutoff);
  const mine = db.clothes.filter((c) => c.userId === userId && fits(c) && !leftOut.includes(c.id));
  const byCat = (cat: ClothingCategory) => mine.filter((c) => c.category === cat);
  const combos: { items: ClothingRec[]; score: number }[] = [];
  OUTFIT_SHAPES.forEach((shape) => {
    const required = shape.filter((c) => c !== 'OUTERWEAR' && c !== 'FOOTWEAR');
    if (required.some((cat) => byCat(cat).length === 0)) return;
    const pools = shape.map((cat) => byCat(cat)).filter((p) => p.length > 0);
    if (pools.length < Math.min(2, shape.length)) return;
    const walk = (i: number, picked: ClothingRec[]) => {
      if (combos.length > 60) return;
      if (i === pools.length) {
        const nonNeutral = picked.filter((p) => !NEUTRALS.has(p.colour));
        const colourScore = nonNeutral.length <= 1 ? 30 : new Set(nonNeutral.map((p) => p.colour)).size === nonNeutral.length ? 10 : 0;
        const freshness = picked.filter((p) => !p.lastWornOn).length * 5;
        combos.push({ items: picked, score: Math.min(100, 50 + colourScore + freshness + picked.length * 3) });
        return;
      }
      pools[i].forEach((c) => walk(i + 1, [...picked, c]));
    };
    walk(0, []);
  });
  combos.sort((a, b) => b.score - a.score);
  const start = combos.length ? (shuffle * 3) % combos.length : 0;
  const pick = [...combos.slice(start), ...combos.slice(0, start)].slice(0, 3);
  const suggestions: OutfitSuggestion[] = pick.map((c) => {
    const neutrals = c.items.filter((i) => NEUTRALS.has(i.colour)).length;
    return {
      items: c.items.map(stripUser),
      occasion,
      score: c.score,
      reason: neutrals >= c.items.length - 1 ? `Neutral colours that suit ${OCCASION_LABELS[occasion].toLowerCase()}` : `Balanced colours for ${OCCASION_LABELS[occasion].toLowerCase()}`,
    };
  });
  const allMine = db.clothes.filter((c) => c.userId === userId && c.occasions.includes(occasion));
  const missingCategories = (['TOP', 'BOTTOM', 'FOOTWEAR'] as ClothingCategory[]).filter((cat) => !allMine.some((c) => c.category === cat || (cat !== 'FOOTWEAR' && (c.category === 'DRESS' || c.category === 'KURTA_SET'))));
  return { suggestions, missingCategories: suggestions.length ? [] : missingCategories, weather: null };
}

// ---------- Device helpers ----------
const WEEKDAYS: Weekday[] = ['MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT', 'SUN'];
function nextRunAt(s: Pick<DeviceSchedule, 'timeOfDay' | 'weekdays' | 'active'>): string | null {
  if (!s.active || !s.weekdays.length) return null;
  const nowMin = nowMinutes();
  const sMin = timeToMinutes(s.timeOfDay);
  for (let i = 0; i < 8; i += 1) {
    const date = addDays(today(), i);
    if (!s.weekdays.includes(weekdayCode(date) as Weekday)) continue;
    if (i === 0 && sMin <= nowMin) continue;
    return new Date(`${date}T${s.timeOfDay}:00+05:30`).toISOString();
  }
  return null;
}
function toSchedule(s: ScheduleRec): DeviceSchedule {
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  const { deviceId, ...rest } = s;
  return { ...rest, nextRunAt: nextRunAt(s) };
}
function sortDevices(a: DeviceRec, b: DeviceRec) {
  return a.room.localeCompare(b.room) || a.name.localeCompare(b.name);
}

// ---------- What's Next (mock of FR-INT-03) ----------
function whatsNext(userId: string, householdId: string): WhatsNextItem[] {
  const t = today();
  const now = nowMinutes();
  const items: Omit<WhatsNextItem, 'rank'>[] = [];
  db.tasks
    .filter((task) => task.userId === userId && task.status === 'PENDING' && task.dueDate && task.dueDate <= t)
    .sort((a, b) => ((a.dueDate ?? '') + (a.dueTime ?? '99')).localeCompare((b.dueDate ?? '') + (b.dueTime ?? '99')))
    .forEach((task) => {
      const overdue = isTaskOverdue(task);
      const pendingStep = task.steps.find((s) => s.status === 'PENDING');
      const soon = task.dueTime ? timeToMinutes(task.dueTime) - now : null;
      items.push({
        kind: pendingStep ? 'STEP' : 'TASK',
        title: pendingStep ? `${pendingStep.title} · ${task.title}` : task.title,
        reason: overdue
          ? (task.dueDate ?? t) < t
            ? 'Overdue since ' + (task.dueDate === addDays(t, -1) ? 'yesterday' : formatShortDate(task.dueDate ?? t))
            : `Overdue since ${formatTime(task.dueTime)}`
          : soon !== null && soon <= 120
            ? `Due in ${soon < 60 ? `${soon} min` : `${Math.round(soon / 60)} hr`}`
            : task.dueTime
              ? `Due at ${formatTime(task.dueTime)}`
              : 'Due today',
        reasonSeverity: overdue ? 'DANGER' : soon !== null && soon <= 120 ? 'ATTENTION' : 'INFO',
        targetId: task.id,
        targetPath: `/day/task/${task.id}`,
        quickAction: pendingStep ? 'OPEN' : 'COMPLETE_TASK',
      });
    });
  occurrencesFor(householdId, addDays(t, -3), t, userId)
    .filter((o) => o.status !== 'DONE' && (o.assignee === null || o.assignee.id === userId))
    .forEach((o) => {
      const overdue = o.status === 'MISSED' || o.dueDate < t;
      items.push({
        kind: 'CHORE',
        title: o.title,
        reason: overdue ? 'Missed ' + (o.dueDate === addDays(t, -1) ? 'yesterday' : formatShortDate(o.dueDate)) : o.dueTime ? `Due at ${formatTime(o.dueTime)}` : 'Due today',
        reasonSeverity: overdue ? 'DANGER' : 'INFO',
        targetId: o.id,
        targetPath: `/homecare?highlight=${o.id}`,
        quickAction: 'COMPLETE_CHORE',
      });
    });
  db.pantry
    .filter((p) => p.householdId === householdId && pantryStatus(p).includes('EXPIRING_SOON'))
    .map(toPantryItem)
    .forEach((p) => {
      const exp = p.batches.find((b) => b.expiryDate)?.expiryDate;
      items.push({
        kind: 'EXPIRING_ITEM',
        title: `Use up ${p.ingredient.name.toLowerCase()}`,
        reason: exp === t ? 'Expires today' : exp === addDays(t, 1) ? 'Expires tomorrow' : 'Expires soon',
        reasonSeverity: 'ATTENTION',
        targetId: p.id,
        targetPath: `/kitchen/recipes?usesIngredientId=${p.ingredient.id}`,
        quickAction: 'OPEN',
      });
    });
  const toBuy = db.shopping.filter((s) => s.householdId === householdId && !s.bought).length;
  if (toBuy >= 5) {
    items.push({ kind: 'GROCERY_RUN', title: 'Go grocery shopping', reason: `${toBuy} items on the list`, reasonSeverity: 'INFO', targetId: 'shopping', targetPath: '/kitchen/shopping', quickAction: 'OPEN' });
  }
  const weight = { DANGER: 0, ATTENTION: 1, INFO: 2 } as const;
  return items
    .sort((a, b) => weight[a.reasonSeverity] - weight[b.reasonSeverity])
    .slice(0, 3)
    .map((it, i) => ({ ...it, rank: i + 1 }));
}

export const miscHandlers = [
  // ---- Wardrobe ----
  http.get(`${BASE}/wardrobe/items`, guard(({ request }) => {
    const user = requireUser(request);
    const url = new URL(request.url);
    const cats = url.searchParams.getAll('category');
    const types = url.searchParams.getAll('clothingType') as ClothingType[];
    const colours = url.searchParams.getAll('colour');
    const occs = url.searchParams.getAll('occasion');
    const list = db.clothes
      .filter((c) => c.userId === user.id)
      .filter((c) => {
        // Types narrow only their own category, as in the API.
        const narrowed = types.filter((t) => typesOf(c.category).includes(t));
        if (narrowed.length) return c.clothingType !== null && narrowed.includes(c.clothingType);
        return cats.length ? cats.includes(c.category) : !types.length;
      })
      .filter((c) => !colours.length || colours.includes(c.colour))
      .filter((c) => !occs.length || c.occasions.some((o) => occs.includes(o)))
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
      .map(stripUser);
    return HttpResponse.json(paginate(list, url));
  })),
  http.post(`${BASE}/wardrobe/items`, guard(async ({ request }) => {
    const user = requireUser(request);
    const b = await body<ClothingWrite>(request);
    if (!b.occasions?.length || !b.seasons?.length) {
      return problem(400, 'VALIDATION_FAILED', 'Invalid', {
        fieldErrors: [
          ...(!b.occasions?.length ? [{ field: 'occasions', code: 'REQUIRED', message: 'Pick at least one' }] : []),
          ...(!b.seasons?.length ? [{ field: 'seasons', code: 'REQUIRED', message: 'Pick at least one' }] : []),
        ],
      });
    }
    const rec: ClothingRec = { id: uid('cloth'), userId: user.id, name: b.name?.trim() || null, category: b.category, clothingType: b.clothingType ?? null, colour: b.colour, occasions: b.occasions, seasons: b.seasons, ...tagsFor(b), warmth: b.warmth ?? tagsFor(b).warmth, rainReady: b.rainReady ?? false, photoUrl: null, thumbnailUrl: null, lastWornOn: null, createdAt: nowIso() };
    db.clothes.push(rec);
    save();
    return HttpResponse.json(stripUser(rec), { status: 201 });
  })),
  http.patch(`${BASE}/wardrobe/items/:id`, guard(async ({ request, params }) => {
    const user = requireUser(request);
    const c = db.clothes.find((x) => x.id === params.id && x.userId === user.id);
    if (!c) return notFound();
    const b = await body<Partial<ClothingWrite>>(request);
    if (b.category && b.category !== c.category) c.clothingType = null;
    Object.assign(c, b, { needsReview: false }, b.name !== undefined ? { name: b.name?.trim() || null } : {});
    save();
    return HttpResponse.json(stripUser(c));
  })),
  http.delete(`${BASE}/wardrobe/items/:id`, guard(({ request, params }) => {
    const user = requireUser(request);
    const c = db.clothes.find((x) => x.id === params.id && x.userId === user.id);
    if (!c) return notFound();
    db.clothes = db.clothes.filter((x) => x.id !== c.id);
    db.outfits = db.outfits.filter((o) => !o.itemIds.includes(c.id));
    save();
    return noContent();
  })),
  http.put(`${BASE}/wardrobe/items/:id/photo`, guard(async ({ request, params }) => {
    const user = requireUser(request);
    const c = db.clothes.find((x) => x.id === params.id && x.userId === user.id);
    if (!c) return notFound();
    c.photoUrl = await uploadedPhoto(request);
    c.thumbnailUrl = c.photoUrl;
    saveWithPhoto();
    return HttpResponse.json(stripUser(c));
  })),
  http.delete(`${BASE}/wardrobe/items/:id/photo`, guard(({ request, params }) => {
    const user = requireUser(request);
    const c = db.clothes.find((x) => x.id === params.id && x.userId === user.id);
    if (!c) return notFound();
    c.photoUrl = null;
    c.thumbnailUrl = null;
    save();
    return HttpResponse.json(stripUser(c));
  })),
  http.get(`${BASE}/outfits/suggestions`, guard(({ request }) => {
    const user = requireUser(request);
    const url = new URL(request.url);
    const occasion = url.searchParams.get('occasion') as Occasion | null;
    if (!occasion) return problem(400, 'VALIDATION_FAILED', 'Occasion required', { fieldErrors: [{ field: 'occasion', code: 'REQUIRED', message: 'Required' }] });
    const season = (url.searchParams.get('season') as Season | null) ?? null;
    const shuffle = Number(url.searchParams.get('shuffle') ?? 0);
    return HttpResponse.json(suggestionsFor(user.id, occasion, season, shuffle));
  })),
  http.post(`${BASE}/outfits/wear`, guard(async ({ request }) => {
    const user = requireUser(request);
    const b = await body<{ clothingItemIds: string[]; occasion: Occasion }>(request);
    const items = b.clothingItemIds.map((id) => db.clothes.find((c) => c.id === id && c.userId === user.id));
    if (items.some((i) => !i) || items.length < 1 || items.length > 7) return problem(400, 'VALIDATION_FAILED');
    const restore = snapshot(['clothes', 'outfits']);
    const t = today();
    items.forEach((i) => {
      if (i) i.lastWornOn = t;
    });
    const key = [...b.clothingItemIds].sort().join(',');
    let outfit = db.outfits.find((o) => o.userId === user.id && [...o.itemIds].sort().join(',') === key);
    if (!outfit) {
      outfit = { id: uid('outfit'), userId: user.id, itemIds: b.clothingItemIds, occasion: b.occasion, saved: false, lastWornOn: t, createdAt: nowIso() };
      db.outfits.push(outfit);
    } else outfit.lastWornOn = t;
    save();
    const batch = recordBatch(user.id, [restore]);
    return HttpResponse.json({
      data: toOutfit(outfit),
      linkedChanges: { actionBatchId: batch.id, undoExpiresAt: batch.expiresAt, changes: [{ module: 'WARDROBE', kind: 'UPDATED', summary: `Marked ${items.length} items as worn today`, targetId: outfit.id, targetPath: '/wardrobe' }] },
      suggestions: [],
      warnings: [],
    });
  })),
  http.get(`${BASE}/outfits/saved`, guard(({ request }) => {
    const user = requireUser(request);
    const list = db.outfits.filter((o) => o.userId === user.id && o.saved).sort((a, b) => b.createdAt.localeCompare(a.createdAt)).map(toOutfit);
    return HttpResponse.json(paginate(list, new URL(request.url)));
  })),
  http.post(`${BASE}/outfits/saved`, guard(async ({ request }) => {
    const user = requireUser(request);
    const b = await body<{ clothingItemIds: string[]; occasion: Occasion }>(request);
    const key = [...b.clothingItemIds].sort().join(',');
    let outfit: OutfitRec | undefined = db.outfits.find((o) => o.userId === user.id && [...o.itemIds].sort().join(',') === key);
    if (outfit) outfit.saved = true;
    else {
      outfit = { id: uid('outfit'), userId: user.id, itemIds: b.clothingItemIds, occasion: b.occasion, saved: true, lastWornOn: null, createdAt: nowIso() };
      db.outfits.push(outfit);
    }
    save();
    return HttpResponse.json(toOutfit(outfit), { status: 201 });
  })),
  http.delete(`${BASE}/outfits/saved/:id`, guard(({ request, params }) => {
    const user = requireUser(request);
    const o = db.outfits.find((x) => x.id === params.id && x.userId === user.id);
    if (!o) return notFound();
    o.saved = false;
    save();
    return noContent();
  })),

  // ---- Devices (simulated, D1) ----
  http.get(`${BASE}/devices`, guard(({ request }) => {
    const { hh } = requireMember(request);
    return HttpResponse.json(db.devices.filter((d) => d.householdId === hh.id).sort(sortDevices).map(toDevice));
  })),
  http.post(`${BASE}/devices`, guard(async ({ request }) => {
    const { hh } = requireMember(request);
    const b = await body<{ name: string; type: DeviceRec['type']; room: string }>(request);
    const name = b.name?.trim();
    const room = b.room?.trim();
    if (!name || !room) return problem(400, 'VALIDATION_FAILED');
    if (db.devices.some((d) => d.householdId === hh.id && d.name.toLowerCase() === name.toLowerCase() && d.room.toLowerCase() === room.toLowerCase())) {
      return problem(409, 'DUPLICATE', 'Exists', { fieldErrors: [{ field: 'name', code: 'DUPLICATE', message: 'Exists' }] });
    }
    const d: DeviceRec = { id: uid('dev'), householdId: hh.id, name, type: b.type, room, isOn: false, lastChangedAt: null, lastChangedById: null, simulated: true };
    db.devices.push(d);
    save();
    return HttpResponse.json(toDevice(d), { status: 201 });
  })),
  http.patch(`${BASE}/devices/:id`, guard(async ({ request, params }) => {
    const { hh } = requireMember(request);
    const d = db.devices.find((x) => x.id === params.id && x.householdId === hh.id);
    if (!d) return notFound();
    const b = await body<{ name?: string; room?: string }>(request);
    if (b.name) d.name = b.name.trim();
    if (b.room) d.room = b.room.trim();
    save();
    return HttpResponse.json(toDevice(d));
  })),
  http.delete(`${BASE}/devices/:id`, guard(({ request, params }) => {
    const { hh } = requireMember(request);
    const d = db.devices.find((x) => x.id === params.id && x.householdId === hh.id);
    if (!d) return notFound();
    db.devices = db.devices.filter((x) => x.id !== d.id);
    db.schedules = db.schedules.filter((s) => s.deviceId !== d.id);
    save();
    return noContent();
  })),
  http.post(`${BASE}/devices/:id/state`, guard(async ({ request, params }) => {
    const { user, hh } = requireMember(request);
    const d = db.devices.find((x) => x.id === params.id && x.householdId === hh.id);
    if (!d) return notFound();
    const b = await body<{ isOn: boolean }>(request);
    d.isOn = b.isOn;
    d.lastChangedAt = nowIso();
    d.lastChangedById = user.id;
    db.deviceLog.unshift({ deviceId: d.id, isOn: b.isOn, source: 'USER', userId: user.id, createdAt: d.lastChangedAt });
    save();
    return HttpResponse.json(toDevice(d));
  })),
  http.get(`${BASE}/devices/:id/schedules`, guard(({ request, params }) => {
    const { hh } = requireMember(request);
    const d = db.devices.find((x) => x.id === params.id && x.householdId === hh.id);
    if (!d) return notFound();
    return HttpResponse.json(db.schedules.filter((s) => s.deviceId === d.id).sort((a, b) => a.timeOfDay.localeCompare(b.timeOfDay)).map(toSchedule));
  })),
  http.post(`${BASE}/devices/:id/schedules`, guard(async ({ request, params }) => {
    const { hh } = requireMember(request);
    const d = db.devices.find((x) => x.id === params.id && x.householdId === hh.id);
    if (!d) return notFound();
    if (db.schedules.filter((s) => s.deviceId === d.id).length >= 10) return problem(409, 'INVALID_STATE', 'A device can have up to 10 schedules.');
    const b = await body<{ turnOn: boolean; timeOfDay: string; weekdays: Weekday[]; active: boolean }>(request);
    if (!b.weekdays?.length) return problem(400, 'VALIDATION_FAILED', 'Pick a day', { fieldErrors: [{ field: 'weekdays', code: 'REQUIRED', message: 'Required' }] });
    const s: ScheduleRec = { id: uid('sch'), deviceId: d.id, turnOn: b.turnOn, timeOfDay: b.timeOfDay, weekdays: WEEKDAYS.filter((w) => b.weekdays.includes(w)), active: b.active ?? true, nextRunAt: null };
    db.schedules.push(s);
    save();
    return HttpResponse.json(toSchedule(s), { status: 201 });
  })),
  http.patch(`${BASE}/device-schedules/:id`, guard(async ({ request, params }) => {
    requireMember(request);
    const s = db.schedules.find((x) => x.id === params.id);
    if (!s) return notFound();
    const b = await body<Partial<{ turnOn: boolean; timeOfDay: string; weekdays: Weekday[]; active: boolean }>>(request);
    Object.assign(s, b);
    if (b.weekdays) s.weekdays = WEEKDAYS.filter((w) => b.weekdays?.includes(w));
    save();
    return HttpResponse.json(toSchedule(s));
  })),
  http.delete(`${BASE}/device-schedules/:id`, guard(({ request, params }) => {
    requireMember(request);
    db.schedules = db.schedules.filter((x) => x.id !== params.id);
    save();
    return noContent();
  })),
  http.get(`${BASE}/devices/:id/log`, guard(({ request, params }) => {
    const { hh } = requireMember(request);
    const d = db.devices.find((x) => x.id === params.id && x.householdId === hh.id);
    if (!d) return notFound();
    const list = db.deviceLog
      .filter((l) => l.deviceId === d.id)
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
      .map((l) => ({ isOn: l.isOn, source: l.source, user: userRef(l.userId), createdAt: l.createdAt }));
    return HttpResponse.json(paginate(list, new URL(request.url)));
  })),

  // ---- Intelligence ----
  http.get(`${BASE}/whats-next`, guard(({ request }) => {
    const { user, hh } = requireMember(request);
    return HttpResponse.json(whatsNext(user.id, hh.id));
  })),
  http.get(`${BASE}/briefing/today`, guard(({ request }) => {
    const { user, hh } = requireMember(request);
    if (nowMinutes() < timeToMinutes(user.briefingTime)) return new HttpResponse(null, { status: 204 });
    const t = today();
    const tasks = db.tasks.filter((x) => x.userId === user.id && x.dueDate === t && x.status === 'PENDING');
    const chores = occurrencesFor(hh.id, t, t, user.id).filter((o) => o.status === 'PENDING' && (!o.assignee || o.assignee.id === user.id));
    const pantry = db.pantry.filter((p) => p.householdId === hh.id);
    const expiring = pantry
      .filter((p) => pantryStatus(p).includes('EXPIRING_SOON'))
      .map(toPantryItem)
      .map((p) => ({ pantryItemId: p.id, name: p.ingredient.name, expiryDate: p.batches.find((b) => b.expiryDate)?.expiryDate ?? t }));
    const recipes = db.recipes.filter((r) => r.householdId === null || r.householdId === hh.id).map((r) => cardFor(r, user.id, hh.id));
    recipes.sort((a, b) => Number(b.usesExpiringItems) - Number(a.usesExpiringItems) || b.matchScore - a.matchScore);
    const outfits = suggestionsFor(user.id, 'COLLEGE_OFFICE', currentSeason(), 0);
    const missedYesterday = occurrencesFor(hh.id, addDays(t, -1), addDays(t, -1), user.id).filter((o) => o.status === 'MISSED' || o.status === 'PENDING');
    const briefing: Briefing = {
      date: t,
      generatedAt: nowIso(),
      tasksToday: { count: tasks.length, items: tasks.slice(0, 3).map((x) => ({ id: x.id, title: x.title, dueTime: x.dueTime })) },
      choresToday: { count: chores.length, items: chores.slice(0, 3).map((o) => ({ id: o.id, title: o.title, dueTime: o.dueTime })) },
      expiringSoon: expiring,
      lowStockCount: pantry.filter((p) => pantryStatus(p).includes('LOW_STOCK')).length,
      mealSuggestion: recipes[0] ?? null,
      outfitSuggestion: outfits.suggestions[0] ?? null,
      missedYesterday,
    };
    return HttpResponse.json(briefing);
  })),
  http.post(`${BASE}/action-batches/:id/undo`, guard(({ request, params }) => {
    requireMember(request);
    const outcome = undoBatch(String(params.id));
    if (outcome === 'expired') return problem(409, 'UNDO_EXPIRED');
    if (outcome === 'missing') return notFound();
    save();
    return HttpResponse.json({ undoneChanges: [] });
  })),

  // ---- Notifications ----
  http.get(`${BASE}/notifications`, guard(({ request }) => {
    const user = requireUser(request);
    const url = new URL(request.url);
    const unreadOnly = url.searchParams.get('unreadOnly') === 'true';
    const list = db.notifications
      .filter((n) => n.userId === user.id && (!unreadOnly || !n.read))
      .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
      // eslint-disable-next-line @typescript-eslint/no-unused-vars
      .map(({ userId, ...rest }) => rest);
    return HttpResponse.json(paginate(list, url));
  })),
  http.get(`${BASE}/notifications/unread-count`, guard(({ request }) => {
    const user = requireUser(request);
    return HttpResponse.json({ count: db.notifications.filter((n) => n.userId === user.id && !n.read).length });
  })),
  http.post(`${BASE}/notifications/read-all`, guard(({ request }) => {
    const user = requireUser(request);
    db.notifications.forEach((n) => {
      if (n.userId === user.id) n.read = true;
    });
    save();
    return noContent();
  })),
  http.post(`${BASE}/notifications/:id/read`, guard(({ request, params }) => {
    const user = requireUser(request);
    const n = db.notifications.find((x) => x.id === params.id && x.userId === user.id);
    if (n) n.read = true;
    save();
    return noContent();
  })),
  http.post(`${BASE}/push-subscriptions`, guard(async ({ request }) => {
    const user = requireUser(request);
    const b = await body<{ fcmToken: string }>(request);
    const existed = db.pushTokens[b.fcmToken] === user.id;
    db.pushTokens[b.fcmToken] = user.id;
    save();
    return HttpResponse.json({ id: `push-${b.fcmToken.slice(0, 8)}` }, { status: existed ? 200 : 201 });
  })),
  http.post(`${BASE}/push-subscriptions/unregister`, guard(async ({ request }) => {
    requireUser(request);
    const b = await body<{ fcmToken: string }>(request);
    delete db.pushTokens[b.fcmToken];
    save();
    return noContent();
  })),
];
