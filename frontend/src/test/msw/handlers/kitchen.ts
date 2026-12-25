import { http, HttpResponse } from 'msw';
import type { ActionResult, DeductionPreview, LinkedChange, MealPlan, PantryItem, RecipeExtra, RecipeIdea, RecipeIdeas, RecipeIdeasRequest, RecipeWrite, RestockLine, SpiceLevel, StorageLocation, Unit } from '@/api/contract';
import { addDays } from '@/lib/format/dates';
import { formatQuantity } from '@/lib/format/quantity';
import { formatTime } from '@/lib/format/time';
import {
  addToShopping,
  applyDelta,
  availabilityFor,
  cardFor,
  convert,
  customised,
  db,
  ingredient,
  logPantry,
  maybeRestock,
  nowIso,
  recipeDetail,
  recordBatch,
  save,
  toPantryItem,
  toShoppingItem,
  today,
  totalOf,
  uid,
  userRef,
  type IngredientRec,
  type MealPlanRec,
  type PantryRec,
  type RecipeRec,
  type TaskRec,
} from '../db';
import { SAMPLE_IDEAS } from '../sampleIdeas';
import { BASE, body, guard, HttpError, noContent, notFound, paginate, problem, requireMember, saveWithPhoto, snapshot, uploadedPhoto } from '../http';

function toMealPlan(m: MealPlanRec): MealPlan {
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  const { householdId, createdById, ...rest } = m;
  return { ...rest, createdBy: userRef(createdById) ?? { id: null, name: null, colourIndex: null, formerMember: true } };
}

/** A custom recipe the caller may change (its creator or the Owner), or the error the API gives. */
function editableRecipe(request: Request, id: unknown) {
  const { user, hh } = requireMember(request);
  const r = db.recipes.find((x) => x.id === id && (x.householdId === null || x.householdId === hh.id));
  if (!r) throw new HttpError(notFound());
  if (r.householdId === null) throw new HttpError(problem(403, 'SYSTEM_RECIPE_READ_ONLY'));
  if (r.createdBy !== user.id && user.role !== 'OWNER') throw new HttpError(problem(403, 'FORBIDDEN_ACTION'));
  return { r, detail: () => recipeDetail(r, user.id, hh.id) };
}

function result<T>(data: T, changes: LinkedChange[], undo: (() => void)[], userId: string, extra: Partial<ActionResult<T>> = {}): ActionResult<T> {
  if (!changes.length) return { data, linkedChanges: null, suggestions: [], warnings: [], ...extra };
  const batch = recordBatch(userId, undo);
  return { data, linkedChanges: { actionBatchId: batch.id, undoExpiresAt: batch.expiresAt, changes }, suggestions: [], warnings: [], ...extra };
}

function visibleIngredients(householdId: string): IngredientRec[] {
  return db.ingredients.filter((i) => i.householdId === null || i.householdId === householdId);
}

export const kitchenHandlers = [
  // ---- Ingredients ----
  http.get(`${BASE}/ingredients`, guard(({ request }) => {
    const { hh } = requireMember(request);
    const url = new URL(request.url);
    const q = (url.searchParams.get('q') ?? '').trim().toLowerCase();
    const limit = Number(url.searchParams.get('limit') ?? 6);
    if (!q) return HttpResponse.json([]);
    const matches = visibleIngredients(hh.id)
      .map((i) => {
        const names = [i.name, ...i.aliases].map((n) => n.toLowerCase());
        const prefix = names.some((n) => n.startsWith(q));
        const contains = names.some((n) => n.includes(q));
        return { i, rank: prefix ? 0 : contains ? 1 : 2 };
      })
      .filter((x) => x.rank < 2)
      .sort((a, b) => a.rank - b.rank || a.i.name.localeCompare(b.i.name))
      .slice(0, limit)
      // eslint-disable-next-line @typescript-eslint/no-unused-vars
      .map(({ i: { householdId, ...rest } }) => rest);
    return HttpResponse.json(matches);
  })),
  http.post(`${BASE}/ingredients`, guard(async ({ request }) => {
    const { hh } = requireMember(request);
    const b = await body<{ name: string; category: IngredientRec['category']; canonicalUnit: Unit; defaultThreshold?: number }>(request);
    const existing = visibleIngredients(hh.id).find((i) => i.name.toLowerCase() === b.name.trim().toLowerCase());
    // eslint-disable-next-line @typescript-eslint/no-unused-vars
    if (existing) return problem(409, 'DUPLICATE', 'Exists', { current: (({ householdId, ...r }) => r)(existing) });
    const rec: IngredientRec = { id: uid('ing'), name: b.name.trim(), aliases: [], category: b.category ?? 'OTHER', canonicalUnit: b.canonicalUnit ?? 'PCS', defaultThreshold: b.defaultThreshold ?? null, isCustom: true, householdId: hh.id };
    db.ingredients.push(rec);
    save();
    // eslint-disable-next-line @typescript-eslint/no-unused-vars
    const { householdId, ...out } = rec;
    return HttpResponse.json(out, { status: 201 });
  })),

  // ---- Pantry ----
  http.get(`${BASE}/pantry-items`, guard(({ request }) => {
    const { hh } = requireMember(request);
    const url = new URL(request.url);
    const statuses = url.searchParams.getAll('status');
    const locations = url.searchParams.getAll('location');
    const categories = url.searchParams.getAll('category');
    const q = (url.searchParams.get('q') ?? '').toLowerCase();
    let list = db.pantry.filter((p) => p.householdId === hh.id).map(toPantryItem);
    if (statuses.length) list = list.filter((p) => p.status.some((s) => statuses.includes(s)));
    if (locations.length) list = list.filter((p) => p.storageLocation && locations.includes(p.storageLocation));
    if (categories.length) list = list.filter((p) => categories.includes(p.ingredient.category));
    if (q) list = list.filter((p) => p.ingredient.name.toLowerCase().includes(q));
    list.sort((a, b) => a.ingredient.name.localeCompare(b.ingredient.name));
    return HttpResponse.json(paginate(list, url));
  })),
  http.post(`${BASE}/pantry-items`, guard(async ({ request }) => {
    const { user, hh } = requireMember(request);
    const b = await body<{ ingredientId: string; quantity: { amount: number; unit: Unit }; expiryDate?: string | null; lowStockThreshold?: number; storageLocation?: StorageLocation | null }>(request);
    const ing = ingredient(b.ingredientId);
    if (!ing) return problem(400, 'VALIDATION_FAILED', 'Unknown', { fieldErrors: [{ field: 'ingredientId', code: 'INVALID_VALUE', message: 'Unknown' }] });
    if (!b.quantity || !(b.quantity.amount > 0)) return problem(400, 'VALIDATION_FAILED', 'Invalid', { fieldErrors: [{ field: 'quantity.amount', code: 'OUT_OF_RANGE', message: 'Must be above 0' }] });
    let p = db.pantry.find((x) => x.householdId === hh.id && x.ingredientId === ing.id);
    const created = !p;
    if (!p) {
      p = { id: uid('pan'), householdId: hh.id, ingredientId: ing.id, unit: ing.canonicalUnit, threshold: b.lowStockThreshold ?? ing.defaultThreshold ?? 0, location: b.storageLocation ?? null, batches: [], updatedBy: user.id, updatedAt: nowIso() };
      db.pantry.push(p);
    }
    const amount = convert(b.quantity.amount, b.quantity.unit, p.unit);
    if (amount === null) return problem(400, 'UNIT_INCOMPATIBLE');
    const expiry = b.expiryDate ?? null;
    const batch = p.batches.find((x) => x.expiryDate === expiry && x.quantity > 0) ?? p.batches.find((x) => x.quantity === 0);
    if (batch) {
      batch.quantity = Math.round((batch.quantity + amount) * 1000) / 1000;
      batch.expiryDate = expiry;
    } else p.batches.push({ id: uid('bat'), quantity: amount, expiryDate: expiry, kept: false });
    if (b.lowStockThreshold !== undefined) p.threshold = b.lowStockThreshold;
    if (b.storageLocation !== undefined) p.location = b.storageLocation;
    p.updatedBy = user.id;
    p.updatedAt = nowIso();
    logPantry(p, amount, 'MANUAL', user.id);
    save();
    return HttpResponse.json(toPantryItem(p), { status: created ? 201 : 200 });
  })),
  http.get(`${BASE}/pantry-items/:id`, guard(({ request, params }) => {
    const { hh } = requireMember(request);
    const p = db.pantry.find((x) => x.id === params.id && x.householdId === hh.id);
    return p ? HttpResponse.json(toPantryItem(p)) : notFound();
  })),
  http.patch(`${BASE}/pantry-items/:id`, guard(async ({ request, params }) => {
    const { user, hh } = requireMember(request);
    const p = db.pantry.find((x) => x.id === params.id && x.householdId === hh.id);
    if (!p) return notFound();
    const b = await body<{ lowStockThreshold?: number; storageLocation?: StorageLocation | null }>(request);
    if (b.lowStockThreshold !== undefined) p.threshold = b.lowStockThreshold;
    if (b.storageLocation !== undefined) p.location = b.storageLocation;
    p.updatedBy = user.id;
    p.updatedAt = nowIso();
    save();
    return HttpResponse.json(toPantryItem(p));
  })),
  http.delete(`${BASE}/pantry-items/:id`, guard(({ request, params }) => {
    const { hh } = requireMember(request);
    const p = db.pantry.find((x) => x.id === params.id && x.householdId === hh.id);
    if (!p) return notFound();
    db.pantry = db.pantry.filter((x) => x.id !== p.id);
    save();
    return noContent();
  })),
  http.post(`${BASE}/pantry-items/:id/adjust`, guard(async ({ request, params }) => {
    const { user, hh } = requireMember(request);
    const p = db.pantry.find((x) => x.id === params.id && x.householdId === hh.id);
    if (!p) return notFound();
    const b = await body<{ delta?: number; setToZero?: boolean }>(request);
    const before = totalOf(p);
    const restore = snapshot(['pantry']);
    const delta = b.setToZero ? -before : b.delta ?? 0;
    if (!delta) return problem(400, 'VALIDATION_FAILED', 'Delta required', { fieldErrors: [{ field: 'delta', code: 'REQUIRED', message: 'Required' }] });
    const applied = applyDelta(p, delta, user.id, 'MANUAL');
    const changes: LinkedChange[] = [];
    const undo: (() => void)[] = [restore];
    maybeRestock(p, before, changes, undo);
    const warnings = applied !== delta ? [{ code: 'UNIT_NEEDS_CHECK' as const, message: `You only had ${formatQuantity(before, p.unit)}. Pantry set to 0.` }] : [];
    save();
    return HttpResponse.json(result(toPantryItem(p), changes, undo, user.id, { warnings }));
  })),
  http.post(`${BASE}/pantry-batches/:id/discard`, guard(({ request, params }) => {
    const { user, hh } = requireMember(request);
    const p = db.pantry.find((x) => x.householdId === hh.id && x.batches.some((b) => b.id === params.id));
    if (!p) return notFound();
    const before = totalOf(p);
    const restore = snapshot(['pantry']);
    const batch = p.batches.find((b) => b.id === params.id);
    if (batch) {
      logPantry(p, -batch.quantity, 'DISCARDED', user.id);
      batch.quantity = 0;
    }
    p.batches = p.batches.filter((b) => b.quantity > 0);
    if (!p.batches.length) p.batches = [{ id: uid('bat'), quantity: 0, expiryDate: null, kept: false }];
    const changes: LinkedChange[] = [];
    const undo = [restore];
    maybeRestock(p, before, changes, undo);
    save();
    return HttpResponse.json(result(toPantryItem(p), changes, undo, user.id));
  })),
  http.post(`${BASE}/pantry-batches/:id/keep`, guard(({ request, params }) => {
    const { hh } = requireMember(request);
    const p = db.pantry.find((x) => x.householdId === hh.id && x.batches.some((b) => b.id === params.id));
    if (!p) return notFound();
    p.batches.forEach((b) => {
      if (b.id === params.id) b.kept = true;
    });
    save();
    return HttpResponse.json(toPantryItem(p));
  })),
  http.get(`${BASE}/pantry-items/:id/log`, guard(({ request, params }) => {
    const { hh } = requireMember(request);
    const p = db.pantry.find((x) => x.id === params.id && x.householdId === hh.id);
    if (!p) return notFound();
    const url = new URL(request.url);
    // eslint-disable-next-line @typescript-eslint/no-unused-vars
    const entries = db.pantryLog.filter((l) => l.pantryId === p.id).map(({ pantryId, userId, ...rest }) => ({ ...rest, user: userRef(userId) }));
    return HttpResponse.json(paginate(entries, url));
  })),

  // ---- Recipes ----
  http.get(`${BASE}/recipes`, guard(({ request }) => {
    const { user, hh } = requireMember(request);
    const url = new URL(request.url);
    const p = url.searchParams;
    const cuisines = p.getAll('cuisine');
    const difficulties = p.getAll('difficulty');
    const q = (p.get('q') ?? '').toLowerCase();
    const maxPrep = p.get('maxPrepMinutes');
    const uses = p.get('usesIngredientId');
    let recipes = db.recipes.filter((r) => r.householdId === null || r.householdId === hh.id);
    if (p.get('mealType')) recipes = recipes.filter((r) => r.mealTypes.includes(p.get('mealType') as RecipeRec['mealTypes'][number]));
    if (p.get('diet')) {
      const diet = p.get('diet');
      const allowed: Record<string, string[]> = { VEGAN: ['VEGAN'], VEGETARIAN: ['VEGAN', 'VEGETARIAN'], EGGETARIAN: ['VEGAN', 'VEGETARIAN', 'EGGETARIAN'], NON_VEGETARIAN: ['VEGAN', 'VEGETARIAN', 'EGGETARIAN', 'NON_VEGETARIAN'] };
      recipes = recipes.filter((r) => (allowed[diet ?? ''] ?? []).includes(r.diet));
    }
    if (cuisines.length) recipes = recipes.filter((r) => cuisines.includes(r.cuisine));
    if (difficulties.length) recipes = recipes.filter((r) => difficulties.includes(r.difficulty));
    if (maxPrep) recipes = recipes.filter((r) => r.prepMinutes <= Number(maxPrep));
    if (q) recipes = recipes.filter((r) => r.name.toLowerCase().includes(q));
    if (uses) recipes = recipes.filter((r) => r.ingredients.some((i) => i.ingredientId === uses));
    let cards = recipes.map((r) => cardFor(r, user.id, hh.id));
    if (p.get('favouritesOnly') === 'true') cards = cards.filter((c) => c.isFavourite);
    if (p.get('availableOnly') === 'true') cards = cards.filter((c) => c.missingEssential.length === 0);
    if (p.get('highProtein') === 'true') cards = cards.filter((c) => c.nutrition?.benefits.includes('HIGH_PROTEIN'));
    // FR-COOK-05 ranking (mock): no missing essentials first, expiring items boosted, then score.
    cards.sort(
      (a, b) =>
        Number(a.missingEssential.length > 0) - Number(b.missingEssential.length > 0) ||
        Number(b.usesExpiringItems) - Number(a.usesExpiringItems) ||
        b.matchScore - a.matchScore ||
        a.prepMinutes - b.prepMinutes,
    );
    return HttpResponse.json(paginate(cards, url));
  })),
  http.get(`${BASE}/recipes/:id`, guard(({ request, params }) => {
    const { user, hh } = requireMember(request);
    const r = db.recipes.find((x) => x.id === params.id && (x.householdId === null || x.householdId === hh.id));
    if (!r) return notFound();
    const p = new URL(request.url).searchParams;
    const choices = { servings: Number(p.get('servings') ?? r.servings), spiceLevel: (p.get('spiceLevel') ?? 'REGULAR') as SpiceLevel, extras: p.getAll('extras') as RecipeExtra[] };
    return HttpResponse.json(recipeDetail(r, user.id, hh.id, choices));
  })),
  http.post(`${BASE}/recipes`, guard(async ({ request }) => {
    const { user, hh } = requireMember(request);
    const b = await body<RecipeWrite>(request);
    const r: RecipeRec = { id: uid('rec'), householdId: hh.id, createdBy: user.id, version: 1, description: b.description ?? null, ...b, ingredients: b.ingredients };
    db.recipes.push(r);
    save();
    return HttpResponse.json(recipeDetail(r, user.id, hh.id), { status: 201 });
  })),
  // Stands in for the AI provider (ADR 0032): fixed ideas, matched with the household's pantry.
  http.post(`${BASE}/recipes/ideas`, guard(async ({ request }) => {
    const { hh } = requireMember(request);
    const b = await body<RecipeIdeasRequest>(request);
    const seen = new Set([...(b.exclude ?? []), ...db.recipes.filter((r) => r.householdId === hh.id).map((r) => r.name)].map((n) => n.toLowerCase()));
    const fits = (i: (typeof SAMPLE_IDEAS)[number]) => !seen.has(i.name.toLowerCase()) && (!b.mealType || i.mealTypes.includes(b.mealType));
    const ideas: RecipeIdea[] = SAMPLE_IDEAS.filter(fits).slice(0, 3).map((i) => {
      const known = i.ingredients.map((line) => ({ line, ing: db.ingredients.find((x) => (!x.householdId || x.householdId === hh.id) && x.name.toLowerCase() === line.name.toLowerCase()) }));
      const states = availabilityFor({ servings: i.servings, ingredients: known.flatMap(({ line, ing }) => (ing ? [{ ...line, ingredientId: ing.id }] : [])) }, hh.id, i.servings);
      return {
        ...i,
        ingredients: known.map(({ line, ing }) => {
          const match = states.find((s) => s.ingredient.id === ing?.id);
          return { ...line, ingredient: match?.ingredient ?? null, state: match?.state ?? 'MISSING' };
        }),
      };
    });
    if (!ideas.length) return problem(503, 'SERVICE_UNAVAILABLE');
    return HttpResponse.json({ ideas } satisfies RecipeIdeas);
  })),
  http.patch(`${BASE}/recipes/:id`, guard(async ({ request, params }) => {
    const { r, detail } = editableRecipe(request, params.id);
    const b = await body<Partial<RecipeWrite>>(request);
    if (b.version !== undefined && b.version !== r.version) return problem(409, 'STALE_VERSION', 'Stale', { current: detail() });
    Object.assign(r, { ...b, version: r.version + 1 });
    save();
    return HttpResponse.json(detail());
  })),
  http.put(`${BASE}/recipes/:id/photo`, guard(async ({ request, params }) => {
    const { r, detail } = editableRecipe(request, params.id);
    r.imageUrl = await uploadedPhoto(request);
    r.version += 1;
    saveWithPhoto();
    return HttpResponse.json({ ...detail(), warnings: [] });
  })),
  http.delete(`${BASE}/recipes/:id/photo`, guard(({ request, params }) => {
    const { r, detail } = editableRecipe(request, params.id);
    r.imageUrl = null;
    r.version += 1;
    save();
    return HttpResponse.json(detail());
  })),
  http.delete(`${BASE}/recipes/:id`, guard(({ request, params }) => {
    const { user, hh } = requireMember(request);
    const r = db.recipes.find((x) => x.id === params.id && x.householdId === hh.id);
    if (!r) return notFound();
    if (r.createdBy !== user.id && user.role !== 'OWNER') return problem(403, 'FORBIDDEN_ACTION');
    const planned = db.mealPlans.filter((m) => m.recipeId === r.id && m.status === 'PLANNED');
    const cancel = new URL(request.url).searchParams.get('cancelPlannedMeals') === 'true';
    if (planned.length && !cancel) return problem(409, 'IN_USE', `${planned.length} planned meals`, { current: { plannedMeals: planned.length } });
    planned.forEach((m) => (m.status = 'CANCELLED'));
    db.recipes = db.recipes.filter((x) => x.id !== r.id);
    save();
    return noContent();
  })),
  http.put(`${BASE}/recipes/:id/favourite`, guard(({ request, params }) => {
    const { user } = requireMember(request);
    const key = `${user.id}:${params.id}`;
    if (!db.favourites.includes(key)) db.favourites.push(key);
    save();
    return noContent();
  })),
  http.delete(`${BASE}/recipes/:id/favourite`, guard(({ request, params }) => {
    const { user } = requireMember(request);
    db.favourites = db.favourites.filter((f) => f !== `${user.id}:${params.id}`);
    save();
    return noContent();
  })),
  http.post(`${BASE}/recipes/:id/cook`, guard(async ({ request, params }) => {
    const { user, hh } = requireMember(request);
    if (!request.headers.get('Idempotency-Key')) return problem(400, 'IDEMPOTENCY_KEY_REQUIRED');
    const r = db.recipes.find((x) => x.id === params.id && (x.householdId === null || x.householdId === hh.id));
    if (!r) return notFound();
    const b = await body<{ plannedDate: string; plannedTime: string; servings: number; spiceLevel?: SpiceLevel; extras?: RecipeExtra[] }>(request);
    const { spiceLevel = 'REGULAR', extras = [] } = b;
    const restore = snapshot(['mealPlans', 'shopping', 'tasks']);
    const mp: MealPlanRec = { id: uid('mp'), householdId: hh.id, recipeId: r.id, recipeName: r.name, plannedDate: b.plannedDate, plannedTime: b.plannedTime, servings: b.servings, spiceLevel, extras, status: 'PLANNED', cookingTaskId: null, createdById: user.id, cookedAt: null };
    db.mealPlans.push(mp);
    const changes: LinkedChange[] = [];
    if (hh.rules.R2) {
      const missing = availabilityFor(customised(r, { servings: b.servings, spiceLevel, extras }), hh.id, b.servings).filter((a) => a.state === 'MISSING' || a.state === 'NOT_ENOUGH');
      missing.forEach((a) => {
        const amount = a.state === 'NOT_ENOUGH' && a.have ? Math.max(0, a.needed.amount - a.have.amount) : a.needed.amount;
        addToShopping(hh.id, a.ingredient.id, { amount: Math.round(amount * 100) / 100, unit: a.needed.unit }, { source: 'RECIPE', mealPlanId: mp.id, recipeName: r.name, isAutomatic: true }, null);
      });
      if (missing.length) {
        changes.push({ module: 'SHOPPING', kind: 'CREATED', summary: `Added ${missing.length} ${missing.length === 1 ? 'item' : 'items'} to Shopping list`, targetId: mp.id, targetPath: '/kitchen/shopping' });
      }
    }
    if (hh.rules.R3) {
      const task: TaskRec = {
        id: uid('task'),
        userId: user.id,
        title: `Cook ${r.name.charAt(0).toLowerCase()}${r.name.slice(1)}`,
        notes: null,
        dueDate: b.plannedDate,
        dueTime: b.plannedTime,
        priority: 'MEDIUM',
        reminderOffsetMinutes: 30,
        recurrence: { type: 'NONE' },
        status: 'PENDING',
        completedAt: null,
        source: 'RULE',
        mealPlanId: mp.id,
        steps: [],
        version: 1,
      };
      db.tasks.push(task);
      mp.cookingTaskId = task.id;
      const [h, m] = b.plannedTime.split(':').map(Number);
      const remind = `${String(Math.floor((h * 60 + m - 30 + 1440) / 60) % 24).padStart(2, '0')}:${String((h * 60 + m - 30 + 1440) % 60).padStart(2, '0')}`;
      const dayLabel = b.plannedDate === today() ? '' : b.plannedDate === addDays(today(), 1) ? ' tomorrow' : ` on ${b.plannedDate}`;
      changes.push({ module: 'TASKS', kind: 'CREATED', summary: `Scheduled cooking at ${formatTime(b.plannedTime)}${dayLabel} in My Day`, targetId: task.id, targetPath: `/day/task/${task.id}` });
      changes.push({ module: 'TASKS', kind: 'CREATED', summary: `Reminder set for ${formatTime(remind)}`, targetId: task.id, targetPath: `/day/task/${task.id}` });
    }
    changes.unshift({ module: 'RECIPES', kind: 'CREATED', summary: `Planned ${r.name.toLowerCase()} in Meal plan`, targetId: mp.id, targetPath: '/kitchen/meals' });
    save();
    return HttpResponse.json(result(toMealPlan(mp), changes, [restore], user.id), { status: 201 });
  })),
  http.get(`${BASE}/meal-plans`, guard(({ request }) => {
    const { hh } = requireMember(request);
    const url = new URL(request.url);
    const from = url.searchParams.get('from') ?? today();
    const to = url.searchParams.get('to') ?? addDays(from, 6);
    const statuses = url.searchParams.getAll('status');
    let list = db.mealPlans.filter((m) => m.householdId === hh.id && m.plannedDate >= from && m.plannedDate <= to);
    if (statuses.length) list = list.filter((m) => statuses.includes(m.status));
    list.sort((a, b) => (a.plannedDate + (a.plannedTime ?? '')).localeCompare(b.plannedDate + (b.plannedTime ?? '')));
    return HttpResponse.json(list.map(toMealPlan));
  })),
  http.post(`${BASE}/meal-plans/:id/cancel`, guard(({ request, params }) => {
    const { user, hh } = requireMember(request);
    const mp = db.mealPlans.find((m) => m.id === params.id && m.householdId === hh.id);
    if (!mp) return notFound();
    if (mp.status !== 'PLANNED') return problem(409, 'INVALID_STATE');
    mp.status = 'CANCELLED';
    db.tasks = db.tasks.filter((t) => t.id !== mp.cookingTaskId);
    db.shopping = db.shopping
      .map((s) => (s.bought ? s : { ...s, sources: s.sources.filter((src) => src.mealPlanId !== mp.id) }))
      .filter((s) => s.bought || s.sources.length > 0);
    save();
    // Like the API, cancelling has no linked changes and so no Undo.
    return HttpResponse.json(result(toMealPlan(mp), [], [], user.id));
  })),
  http.get(`${BASE}/meal-plans/:id/deduction-preview`, guard(({ request, params }) => {
    const { hh } = requireMember(request);
    const mp = db.mealPlans.find((m) => m.id === params.id && m.householdId === hh.id);
    const r = mp?.recipeId ? db.recipes.find((x) => x.id === mp.recipeId) : undefined;
    if (!mp || !r) return notFound();
    const lines = availabilityFor(customised(r, mp), hh.id, mp.servings)
      .filter((a) => a.state !== 'MISSING')
      .map((a) => {
        const p = db.pantry.find((x) => x.householdId === hh.id && x.ingredientId === a.ingredient.id);
        const have = p ? { amount: totalOf(p), unit: p.unit } : null;
        const deductInPantryUnit = p ? convert(a.needed.amount, a.needed.unit, p.unit) : null;
        return {
          pantryItemId: p?.id ?? null,
          ingredient: a.ingredient,
          deduct: a.needed,
          currentlyHave: have,
          remainingAfter: have && deductInPantryUnit !== null ? { amount: Math.max(0, Math.round((have.amount - deductInPantryUnit) * 100) / 100), unit: have.unit } : null,
          state: a.state,
        };
      });
    const preview: DeductionPreview = { mealPlanId: mp.id, lines };
    return HttpResponse.json(preview);
  })),
  http.post(`${BASE}/meal-plans/:id/cook-confirmation`, guard(async ({ request, params }) => {
    const { user, hh } = requireMember(request);
    const mp = db.mealPlans.find((m) => m.id === params.id && m.householdId === hh.id);
    if (!mp) return notFound();
    if (mp.status !== 'PLANNED') return problem(409, 'INVALID_STATE');
    const b = await body<{ deductions: { ingredientId: string; quantity: { amount: number; unit: Unit } }[] }>(request);
    const restore = snapshot(['mealPlans', 'pantry', 'shopping', 'tasks']);
    const changes: LinkedChange[] = [];
    const undo = [restore];
    let deducted = 0;
    b.deductions.forEach((d) => {
      const p = db.pantry.find((x) => x.householdId === hh.id && x.ingredientId === d.ingredientId);
      if (!p || d.quantity.amount <= 0) return;
      const amount = convert(d.quantity.amount, d.quantity.unit, p.unit);
      if (amount === null) return;
      const before = totalOf(p);
      applyDelta(p, -amount, user.id, 'COOKED');
      deducted += 1;
      maybeRestock(p, before, changes, []);
    });
    if (deducted) changes.unshift({ module: 'PANTRY', kind: 'UPDATED', summary: `Updated ${deducted} ${deducted === 1 ? 'item' : 'items'} in Pantry`, targetId: mp.id, targetPath: '/kitchen/pantry' });
    mp.status = 'COOKED';
    mp.cookedAt = nowIso();
    const task = db.tasks.find((t) => t.id === mp.cookingTaskId);
    if (task && task.status !== 'DONE') {
      task.status = 'DONE';
      task.completedAt = nowIso();
    }
    save();
    return HttpResponse.json(result(toMealPlan(mp), changes, undo, user.id));
  })),

  // ---- Shopping ----
  http.get(`${BASE}/shopping-items`, guard(({ request }) => {
    const { hh } = requireMember(request);
    const list = db.shopping
      .filter((s) => s.householdId === hh.id)
      .map(toShoppingItem)
      .sort((a, b) => Number(a.bought) - Number(b.bought) || a.category.localeCompare(b.category) || (a.ingredient?.name ?? a.customName ?? '').localeCompare(b.ingredient?.name ?? b.customName ?? ''));
    return HttpResponse.json(list);
  })),
  http.post(`${BASE}/shopping-items`, guard(async ({ request }) => {
    const { user, hh } = requireMember(request);
    const b = await body<{ ingredientId?: string; customName?: string; quantity?: { amount: number; unit: Unit } | null }>(request);
    if (b.ingredientId) {
      const { rec, created } = addToShopping(hh.id, b.ingredientId, b.quantity ?? null, { source: 'MANUAL', mealPlanId: null, recipeName: null, isAutomatic: false }, user.id);
      save();
      return HttpResponse.json(toShoppingItem(rec), { status: created ? 201 : 200 });
    }
    if (!b.customName?.trim()) return problem(400, 'VALIDATION_FAILED', 'Invalid', { fieldErrors: [{ field: 'customName', code: 'REQUIRED', message: 'Required' }] });
    const rec = { id: uid('shop'), householdId: hh.id, ingredientId: null, customName: b.customName.trim(), quantity: b.quantity ?? null, bought: false, sources: [{ source: 'MANUAL' as const, mealPlanId: null, recipeName: null, isAutomatic: false }], addedBy: user.id, createdAt: nowIso() };
    db.shopping.push(rec);
    save();
    return HttpResponse.json(toShoppingItem(rec), { status: 201 });
  })),
  http.patch(`${BASE}/shopping-items/:id`, guard(async ({ request, params }) => {
    const { hh } = requireMember(request);
    const s = db.shopping.find((x) => x.id === params.id && x.householdId === hh.id);
    if (!s) return notFound();
    const b = await body<{ bought?: boolean; quantity?: { amount: number; unit: Unit } | null }>(request);
    if (b.bought !== undefined) s.bought = b.bought;
    if (b.quantity !== undefined) s.quantity = b.quantity;
    save();
    return HttpResponse.json(toShoppingItem(s));
  })),
  http.delete(`${BASE}/shopping-items/:id`, guard(({ request, params }) => {
    const { hh } = requireMember(request);
    db.shopping = db.shopping.filter((x) => !(x.id === params.id && x.householdId === hh.id));
    save();
    return noContent();
  })),
  http.post(`${BASE}/shopping/complete`, guard(async ({ request }) => {
    const { user, hh } = requireMember(request);
    if (!request.headers.get('Idempotency-Key')) return problem(400, 'IDEMPOTENCY_KEY_REQUIRED');
    const b = await body<{ items: RestockLine[] }>(request);
    const restore = snapshot(['pantry', 'shopping']);
    const updated: PantryItem[] = [];
    b.items.forEach((it) => {
      const s = db.shopping.find((x) => x.id === it.shoppingItemId && x.householdId === hh.id);
      if (!s) return;
      db.shopping = db.shopping.filter((x) => x.id !== s.id);
      if (!it.quantity || (!s.ingredientId && !it.addToPantry)) return;
      const name = (s.customName ?? '').trim();
      let ing = s.ingredientId ? ingredient(s.ingredientId) : visibleIngredients(hh.id).find((i) => i.name.toLowerCase() === name.toLowerCase());
      if (!ing) {
        ing = { id: uid('ing'), name, aliases: [], category: it.category ?? 'OTHER', canonicalUnit: it.quantity.unit, defaultThreshold: null, isCustom: true, householdId: hh.id };
        db.ingredients.push(ing);
      }
      let p: PantryRec | undefined = db.pantry.find((x) => x.householdId === hh.id && x.ingredientId === ing.id);
      if (!p) {
        p = { id: uid('pan'), householdId: hh.id, ingredientId: ing.id, unit: ing.canonicalUnit, threshold: ing.defaultThreshold ?? 0, location: null, batches: [], updatedBy: user.id, updatedAt: nowIso() };
        db.pantry.push(p);
      }
      const amount = convert(it.quantity.amount, it.quantity.unit, p.unit) ?? it.quantity.amount;
      const batch = p.batches.find((x) => x.expiryDate === (it.expiryDate ?? null)) ?? p.batches.find((x) => x.quantity === 0);
      if (batch) {
        batch.quantity = Math.round((batch.quantity + amount) * 1000) / 1000;
        batch.expiryDate = it.expiryDate ?? null;
      } else p.batches.push({ id: uid('bat'), quantity: amount, expiryDate: it.expiryDate ?? null, kept: false });
      p.updatedBy = user.id;
      p.updatedAt = nowIso();
      logPantry(p, amount, 'SHOPPING', user.id);
      updated.push(toPantryItem(p));
    });
    const changes: LinkedChange[] = [];
    if (updated.length) changes.push({ module: 'PANTRY', kind: 'UPDATED', summary: `Added ${updated.length} ${updated.length === 1 ? 'item' : 'items'} to Pantry`, targetId: updated[0].id, targetPath: '/kitchen/pantry' });
    save();
    return HttpResponse.json(result(updated, changes, [restore], user.id));
  })),
  http.get(`${BASE}/shopping/export`, guard(({ request }) => {
    const { hh } = requireMember(request);
    const items = db.shopping.filter((s) => s.householdId === hh.id && !s.bought).map(toShoppingItem);
    const groups = new Map<string, string[]>();
    items.forEach((i) => {
      const name = i.ingredient?.name ?? i.customName ?? '';
      const line = i.quantity ? `${name} – ${formatQuantity(i.quantity.amount, i.quantity.unit)}` : name;
      groups.set(i.category, [...(groups.get(i.category) ?? []), line]);
    });
    const text = Array.from(groups.entries())
      .map(([cat, lines]) => `${cat.charAt(0)}${cat.slice(1).toLowerCase().replace(/_/g, ' ')}\n${lines.map((l) => `- ${l}`).join('\n')}`)
      .join('\n\n');
    return new HttpResponse(`Shopping list\n\n${text}\n`, { headers: { 'Content-Type': 'text/plain; charset=utf-8' } });
  })),
];
