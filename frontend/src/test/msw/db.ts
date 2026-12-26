/**
 * In-memory mock backend state for MSW. Mirrors the behaviour in API.md closely enough to build
 * and demo every screen before the Spring Boot API exists. Not production logic: the real rules
 * (ranking, rules R1–R11, What's Next) live on the server (AGENTS §4.2).
 */
import type {
  AvailabilityState,
  Chore,
  ChoreCategory,
  ChoreOccurrence,
  BagSize,
  City,
  ClothingItem,
  Device,
  DeviceLogEntry,
  DeviceSchedule,
  Diet,
  Cuisine,
  IngredientAvailability,
  IngredientRef,
  Ingredient,
  LinkedChange,
  LocalDate,
  MealPlan,
  NotificationType,
  Occasion,
  Outfit,
  PantryBatch,
  PantryItem,
  PantryLogEntry,
  PantryStatus,
  Priority,
  Recipe,
  RecipeCard,
  Recurrence,
  Role,
  RuleId,
  ShoppingItem,
  ShoppingSource,
  StorageLocation,
  Task,
  Unit,
  UserRef,
  AppNotification,
  Cuisine as CuisineT,
  Difficulty,
  MealType,
} from '@/api/contract';
import { addDays, daysBetween, minutesToTime, nowTime, timeToMinutes, todayISO, weekdayCode, dayOfMonth } from '@/lib/format/dates';
import { CHILLI_IDS, EXTRAS, nutritionFor, SPICE, type Choices } from './nutrition';
import * as seed from './seed';

const TZ = 'Asia/Kolkata';
const STORAGE_KEY = 'homi.mock.db.v6';

let counter = 0;
export const uid = (prefix: string) => `${prefix}-${Date.now().toString(36)}-${(counter++).toString(36)}`;
export const today = () => todayISO(TZ);
export const nowMinutes = () => timeToMinutes(nowTime(TZ));
export const nowIso = () => new Date().toISOString();

// ---------- Internal records ----------
export interface UserRec {
  id: string;
  name: string;
  email: string;
  password: string;
  /** Set while a password reset link is waiting to be used. */
  resetToken?: string;
  briefingTime: string;
  householdId: string | null;
  role: Role | null;
  colourIndex: number | null;
  joinedAt: string;
  failedLogins: number;
}
export interface HouseholdRec {
  id: string;
  name: string;
  timezone: string;
  diet: Diet | null;
  cuisines: Cuisine[];
  inviteCode: string;
  version: number;
  staples: string[];
  rules: Record<string, boolean>;
}
export interface IngredientRec extends Ingredient {
  householdId: string | null;
}
export interface BatchRec {
  id: string;
  quantity: number;
  expiryDate: string | null;
  kept: boolean;
}
export interface PantryRec {
  id: string;
  householdId: string;
  ingredientId: string;
  unit: Unit;
  threshold: number;
  location: StorageLocation | null;
  batches: BatchRec[];
  updatedBy: string | null;
  updatedAt: string;
}
export interface PantryLogRec extends Omit<PantryLogEntry, 'user'> {
  pantryId: string;
  userId: string | null;
}
export interface RecipeRec {
  id: string;
  householdId: string | null;
  name: string;
  cuisine: CuisineT;
  diet: Diet;
  mealTypes: MealType[];
  prepMinutes: number;
  difficulty: Difficulty;
  servings: number;
  description: string | null;
  ingredients: { ingredientId: string; quantity: number; unit: Unit; isEssential: boolean }[];
  steps: string[];
  imageUrl?: string | null;
  createdBy: string | null;
  version: number;
}
export interface MealPlanRec extends Omit<MealPlan, 'createdBy'> {
  householdId: string;
  createdById: string;
}
export interface ShoppingRec {
  id: string;
  householdId: string;
  ingredientId: string | null;
  customName: string | null;
  quantity: { amount: number; unit: Unit } | null;
  bought: boolean;
  sources: { source: ShoppingSource; mealPlanId: string | null; recipeName: string | null; isAutomatic: boolean }[];
  addedBy: string | null;
  createdAt: string;
}
export interface StepRec {
  id: string;
  title: string;
  status: 'PENDING' | 'DONE';
  completedAt: string | null;
}
export interface TaskRec {
  id: string;
  userId: string;
  title: string;
  notes: string | null;
  dueDate: string | null;
  dueTime: string | null;
  priority: Priority;
  reminderOffsetMinutes: number | null;
  recurrence: Recurrence;
  status: 'PENDING' | 'DONE' | 'SKIPPED';
  completedAt: string | null;
  source: 'MANUAL' | 'TEMPLATE' | 'RULE';
  mealPlanId: string | null;
  steps: StepRec[];
  version: number;
}
export interface ChoreRec {
  id: string;
  householdId: string;
  title: string;
  category: ChoreCategory;
  recurrence: Recurrence;
  startDate: string;
  dueTime: string | null;
  assigneeId: string | null;
  createdById: string;
  active: boolean;
  version: number;
}
export interface OccOverride {
  status: 'PENDING' | 'DONE' | 'MISSED';
  completedById: string | null;
  completedAt: string | null;
  dueDate?: string;
}
export interface ClothingRec extends ClothingItem {
  userId: string;
}
export interface TripRec {
  id: string;
  userId: string;
  city: City;
  startsOn: string;
  endsOn: string;
  bag: BagSize;
  occasions: Occasion[];
  packedKeys: string[];
}
export interface OutfitRec {
  id: string;
  userId: string;
  itemIds: string[];
  occasion: Occasion;
  saved: boolean;
  lastWornOn: string | null;
  createdAt: string;
}
export interface DeviceRec extends Omit<Device, 'lastChangedBy'> {
  householdId: string;
  lastChangedById: string | null;
}
export interface ScheduleRec extends DeviceSchedule {
  deviceId: string;
}
export interface DeviceLogRec extends Omit<DeviceLogEntry, 'user'> {
  deviceId: string;
  userId: string | null;
}
export interface NotificationRec extends AppNotification {
  userId: string;
}

export interface MockDb {
  users: UserRec[];
  households: HouseholdRec[];
  ingredients: IngredientRec[];
  pantry: PantryRec[];
  pantryLog: PantryLogRec[];
  recipes: RecipeRec[];
  favourites: string[];
  mealPlans: MealPlanRec[];
  shopping: ShoppingRec[];
  tasks: TaskRec[];
  chores: ChoreRec[];
  occ: Record<string, OccOverride>;
  clothes: ClothingRec[];
  outfits: OutfitRec[];
  /** Weather city by user id. */
  weatherCities: Record<string, City>;
  trips: TripRec[];
  devices: DeviceRec[];
  schedules: ScheduleRec[];
  deviceLog: DeviceLogRec[];
  notifications: NotificationRec[];
  notificationSettings: Record<string, Record<string, boolean>>;
  pushTokens: Record<string, string>;
  /** User ID → when they linked Alexa. */
  alexaLinks: Record<string, string>;
}

/** Tags the API adds when a garment is typed in by hand. */
export function tagsFor(c: Pick<ClothingItem, 'category' | 'seasons'>) {
  const warmth: ClothingItem['warmth'] = c.category === 'OUTERWEAR' ? 'WARM' : c.category === 'TOP' || c.category === 'DRESS' || c.category === 'KURTA_SET' ? 'LIGHT' : 'MEDIUM';
  return { garmentType: null, pattern: null, warmth, rainReady: false, tagSource: 'MANUAL' as const, needsReview: false };
}

// ---------- Build from seed ----------
function roundTo5(min: number) {
  return Math.round(min / 5) * 5;
}

function buildSeed(): MockDb {
  const t = today();
  const now = nowMinutes();
  const hh = 'hh-demo';
  const me = 'user-asha';
  const ravi = 'user-ravi';
  const meera = 'user-meera';
  const joined = (daysAgo: number) => new Date(Date.now() - daysAgo * 86_400_000).toISOString();
  const users: UserRec[] = [
    { id: me, name: 'Asha Rao', email: 'asha@example.com', password: seed.MOCK_PASSWORD, briefingTime: '07:30', householdId: hh, role: 'OWNER', colourIndex: 1, joinedAt: joined(60), failedLogins: 0 },
    { id: ravi, name: 'Ravi Rao', email: 'ravi@example.com', password: seed.MOCK_PASSWORD, briefingTime: '07:30', householdId: hh, role: 'MEMBER', colourIndex: 2, joinedAt: joined(58), failedLogins: 0 },
    { id: meera, name: 'Meera Iyer', email: 'meera@example.com', password: seed.MOCK_PASSWORD, briefingTime: '08:00', householdId: hh, role: 'MEMBER', colourIndex: 3, joinedAt: joined(4), failedLogins: 0 },
  ];
  const rules: Record<string, boolean> = {};
  seed.RULES.forEach((r) => (rules[r.ruleId] = r.ruleId !== 'R10'));
  const households: HouseholdRec[] = [
    { id: hh, name: 'Rao home', timezone: TZ, diet: 'VEGETARIAN', cuisines: ['INDIAN', 'INDO_CHINESE'], inviteCode: seed.MOCK_INVITE_CODE, version: 1, staples: [...seed.STAPLE_IDS], rules },
  ];
  const ingredients: IngredientRec[] = seed.INGREDIENTS.map((i) => ({
    id: i.id,
    name: i.name,
    aliases: i.aliases ?? [],
    category: i.category,
    canonicalUnit: i.unit,
    defaultThreshold: i.threshold,
    isCustom: false,
    householdId: null,
  }));
  const ingById = new Map(ingredients.map((i) => [i.id, i]));
  const pantry: PantryRec[] = seed.PANTRY.map((p, idx) => {
    const ingredient = ingById.get(`ing-${p.ing}`);
    if (!ingredient) throw new Error(`Unknown seed ingredient ${p.ing}`);
    return {
      id: `pan-${p.ing}`,
      householdId: hh,
      ingredientId: ingredient.id,
      unit: ingredient.canonicalUnit,
      threshold: ingredient.defaultThreshold ?? 0,
      location: p.location,
      batches: p.batches.map((b, bi) => ({ id: `bat-${p.ing}-${bi}`, quantity: b.qty, expiryDate: b.expiresInDays === null ? null : addDays(t, b.expiresInDays), kept: false })),
      updatedBy: idx % 3 === 0 ? ravi : me,
      updatedAt: joined(idx % 5),
    };
  });
  const recipes: RecipeRec[] = seed.RECIPES.map((r) => ({
    id: r.id,
    householdId: null,
    name: r.name,
    cuisine: r.cuisine,
    diet: r.diet,
    mealTypes: r.mealTypes,
    prepMinutes: r.prepMinutes,
    difficulty: r.difficulty,
    servings: r.servings,
    description: r.description,
    ingredients: r.ingredients.map((x) => {
      const i = ingById.get(`ing-${x.ing}`);
      if (!i) throw new Error(`Unknown recipe ingredient ${x.ing}`);
      return { ingredientId: i.id, quantity: x.qty, unit: i.canonicalUnit, isEssential: x.essential };
    }),
    steps: r.steps,
    createdBy: null,
    version: 1,
  }));

  const mpTonight: MealPlanRec = {
    id: 'mp-tonight',
    householdId: hh,
    recipeId: 'rec-paneer-fried-rice',
    recipeName: 'Paneer fried rice',
    plannedDate: t,
    plannedTime: '20:00',
    servings: 2,
    spiceLevel: 'REGULAR',
    extras: [],
    status: 'PLANNED',
    cookingTaskId: 'task-cook-tonight',
    createdById: me,
    cookedAt: null,
  };
  const mpTomorrow: MealPlanRec = {
    id: 'mp-tomorrow',
    householdId: hh,
    recipeId: 'rec-dal-tadka',
    recipeName: 'Dal tadka',
    plannedDate: addDays(t, 1),
    plannedTime: '13:00',
    servings: 3,
    spiceLevel: 'HOT',
    extras: ['SPINACH'],
    status: 'PLANNED',
    cookingTaskId: null,
    createdById: ravi,
    cookedAt: null,
  };

  const tasks: TaskRec[] = seed.TASKS.map((s, i) => {
    let dueDate = s.day === null ? null : addDays(t, s.day);
    let dueTime: string | null = null;
    if (s.offsetMin !== undefined && s.offsetMin !== null) {
      let m = roundTo5(now + s.offsetMin);
      if (m < 0) {
        m += 24 * 60;
        dueDate = addDays(dueDate ?? t, -1);
      }
      if (m >= 24 * 60) {
        m -= 24 * 60;
        dueDate = addDays(dueDate ?? t, 1);
      }
      dueTime = minutesToTime(m);
    }
    return {
      id: `task-${i}`,
      userId: me,
      title: s.title,
      notes: s.notes ?? null,
      dueDate,
      dueTime,
      priority: s.priority,
      reminderOffsetMinutes: dueTime ? 15 : null,
      recurrence: s.recurrence ?? { type: 'NONE' },
      status: s.done ? 'DONE' : 'PENDING',
      completedAt: s.done ? nowIso() : null,
      source: s.source ?? 'MANUAL',
      mealPlanId: null,
      steps: (s.steps ?? []).map((st, si) => ({ id: `step-${i}-${si}`, title: st.title, status: st.done ? 'DONE' : 'PENDING', completedAt: st.done ? nowIso() : null })),
      version: 1,
    };
  });
  tasks.push({
    id: 'task-cook-tonight',
    userId: me,
    title: 'Cook paneer fried rice',
    notes: null,
    dueDate: t,
    dueTime: '20:00',
    priority: 'MEDIUM',
    reminderOffsetMinutes: 30,
    recurrence: { type: 'NONE' },
    status: 'PENDING',
    completedAt: null,
    source: 'RULE',
    mealPlanId: 'mp-tonight',
    steps: [],
    version: 1,
  });

  const memberId = (a: seed.SeedChore['assignee']) => (a === 'me' ? me : a === 'ravi' ? ravi : a === 'meera' ? meera : null);
  const chores: ChoreRec[] = seed.CHORES.map((c) => ({
    id: c.id,
    householdId: hh,
    title: c.title,
    category: c.category,
    recurrence: c.recurrence,
    startDate: addDays(t, -40),
    dueTime: c.dueTime,
    assigneeId: memberId(c.assignee),
    createdById: c.assignee === 'ravi' ? ravi : me,
    active: true,
    version: 1,
  }));
  // History: most past occurrences done, a couple missed.
  const occ: Record<string, OccOverride> = {};
  for (let d = -30; d < 0; d++) {
    const date = addDays(t, d);
    chores.forEach((c, ci) => {
      if (!recursOn(c.recurrence, c.startDate, date)) return;
      const missed = (ci + d) % 9 === 0 || (c.id === 'chore-counter' && d === -1);
      occ[`${c.id}_${date}`] = {
        status: missed ? 'MISSED' : 'DONE',
        completedById: missed ? null : c.assigneeId ?? me,
        completedAt: missed ? null : new Date(Date.now() + d * 86_400_000).toISOString(),
      };
    });
  }

  const shopping: ShoppingRec[] = [
    { id: 'shop-tomato', householdId: hh, ingredientId: 'ing-tomato', customName: null, quantity: { amount: 4, unit: 'PCS' }, bought: false, sources: [{ source: 'LOW_STOCK', mealPlanId: null, recipeName: null, isAutomatic: true }], addedBy: null, createdAt: joined(1) },
    { id: 'shop-eggs', householdId: hh, ingredientId: 'ing-eggs', customName: null, quantity: { amount: 12, unit: 'PCS' }, bought: false, sources: [{ source: 'LOW_STOCK', mealPlanId: null, recipeName: null, isAutomatic: true }], addedBy: null, createdAt: joined(1) },
    { id: 'shop-spring-onion', householdId: hh, ingredientId: 'ing-spring-onion', customName: null, quantity: { amount: 50, unit: 'G' }, bought: false, sources: [{ source: 'RECIPE', mealPlanId: 'mp-tonight', recipeName: 'Paneer fried rice', isAutomatic: true }], addedBy: null, createdAt: joined(0) },
    { id: 'shop-coriander', householdId: hh, ingredientId: 'ing-coriander', customName: null, quantity: { amount: 100, unit: 'G' }, bought: false, sources: [{ source: 'MANUAL', mealPlanId: null, recipeName: null, isAutomatic: false }], addedBy: ravi, createdAt: joined(0) },
    { id: 'shop-soap', householdId: hh, ingredientId: null, customName: 'Dish soap', quantity: null, bought: false, sources: [{ source: 'MANUAL', mealPlanId: null, recipeName: null, isAutomatic: false }], addedBy: meera, createdAt: joined(2) },
    { id: 'shop-lemon', householdId: hh, ingredientId: 'ing-lemon', customName: null, quantity: { amount: 4, unit: 'PCS' }, bought: true, sources: [{ source: 'MANUAL', mealPlanId: null, recipeName: null, isAutomatic: false }], addedBy: me, createdAt: joined(1) },
  ];

  const clothes: ClothingRec[] = seed.CLOTHES.map((c, i) => ({
    id: `cloth-${i}`,
    userId: me,
    name: c.name,
    category: c.category,
    colour: c.colour,
    occasions: c.occasions,
    seasons: c.seasons,
    clothingType: c.clothingType ?? null,
    ...tagsFor(c),
    photoUrl: null,
    thumbnailUrl: null,
    lastWornOn: c.wornDaysAgo !== undefined ? addDays(t, -c.wornDaysAgo) : null,
    createdAt: joined(20 - i),
  }));
  const outfits: OutfitRec[] = [
    { id: 'outfit-saved-1', userId: me, itemIds: ['cloth-0', 'cloth-4', 'cloth-7'], occasion: 'COLLEGE_OFFICE', saved: true, lastWornOn: addDays(t, -6), createdAt: joined(10) },
    { id: 'outfit-saved-2', userId: me, itemIds: ['cloth-3', 'cloth-5', 'cloth-8'], occasion: 'ETHNIC_FESTIVE', saved: true, lastWornOn: null, createdAt: joined(8) },
  ];

  const devices: DeviceRec[] = seed.DEVICES.map((d, i) => ({
    id: `dev-${i}`,
    householdId: hh,
    name: d.name,
    type: d.type,
    room: d.room,
    isOn: d.isOn,
    lastChangedAt: joined(0.1 * (i + 1)),
    lastChangedById: i % 2 ? ravi : me,
    simulated: true,
  }));
  const schedules: ScheduleRec[] = [
    { id: 'sch-0', deviceId: 'dev-0', turnOn: false, timeOfDay: '23:00', weekdays: ['MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT', 'SUN'], active: true, nextRunAt: null },
    { id: 'sch-1', deviceId: 'dev-6', turnOn: true, timeOfDay: '10:30', weekdays: ['SAT'], active: true, nextRunAt: null },
  ];
  const deviceLog: DeviceLogRec[] = devices.flatMap((d, i) => [
    { deviceId: d.id, isOn: d.isOn, source: 'USER' as const, userId: d.lastChangedById, createdAt: d.lastChangedAt ?? nowIso() },
    { deviceId: d.id, isOn: !d.isOn, source: (i % 2 ? 'SCHEDULE' : 'USER') as 'USER' | 'SCHEDULE', userId: i % 2 ? null : me, createdAt: joined(1 + i * 0.2) },
  ]);

  const notifications: NotificationRec[] = seed.NOTIFICATIONS.map((n, i) => ({
    id: `notif-${i}`,
    userId: me,
    type: n.type,
    title: n.title,
    body: n.body,
    targetPath: n.targetPath,
    read: n.read,
    createdAt: new Date(Date.now() - n.minutesAgo * 60_000).toISOString(),
  }));

  return {
    users,
    households,
    ingredients,
    pantry,
    pantryLog: pantry.flatMap((p) => p.batches.map((b, i) => ({ id: `log-${p.id}-${i}`, pantryId: p.id, changeAmount: b.quantity || 1, unit: p.unit, reason: 'MANUAL' as const, userId: p.updatedBy, createdAt: p.updatedAt }))),
    recipes,
    favourites: [`${me}:rec-dal-tadka`],
    mealPlans: [mpTonight, mpTomorrow],
    shopping,
    tasks,
    chores,
    occ,
    clothes,
    outfits,
    weatherCities: {},
    trips: [],
    devices,
    schedules,
    deviceLog,
    notifications,
    notificationSettings: {},
    pushTokens: {},
    alexaLinks: {},
  };
}

// ---------- Persistence (dev only; fictional data) ----------
function canPersist(): boolean {
  try {
    return typeof window !== 'undefined' && typeof window.localStorage !== 'undefined' && import.meta.env.MODE !== 'test';
  } catch {
    return false;
  }
}

function loadDb(): MockDb {
  if (canPersist()) {
    try {
      const raw = window.localStorage.getItem(STORAGE_KEY);
      // Saved by an older version of the mock: tables added since then start empty.
      if (raw) return { ...buildSeed(), ...(JSON.parse(raw) as Partial<MockDb>) };
    } catch {
      // Corrupt mock state: rebuild.
    }
  }
  return buildSeed();
}

export let db: MockDb = loadDb();

export function save(): void {
  if (!canPersist()) return;
  try {
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(db));
  } catch {
    // Storage full or blocked: keep in memory.
  }
}

export function resetDb(): void {
  db = buildSeed();
  save();
}

// ---------- Session (simulates the httpOnly refresh cookie) ----------
const SESSION_KEY = 'homi.mock.session';
let memorySession: string | null = null;

export function getSessionUserId(): string | null {
  if (canPersist()) return window.localStorage.getItem(SESSION_KEY);
  return memorySession;
}
export function setSessionUserId(id: string | null): void {
  memorySession = id;
  if (!canPersist()) return;
  if (id) window.localStorage.setItem(SESSION_KEY, id);
  else window.localStorage.removeItem(SESSION_KEY);
}
export function tokenFor(userId: string): string {
  return `mock.${userId}.${Date.now()}`;
}
export function userIdFromToken(token: string | null): string | null {
  if (!token?.startsWith('mock.')) return null;
  return token.split('.')[1] ?? null;
}

// ---------- Helpers ----------
export function userRef(id: string | null): UserRef | null {
  if (!id) return null;
  const u = db.users.find((x) => x.id === id);
  if (!u || !u.householdId) return { id: null, name: null, colourIndex: null, formerMember: true };
  return { id: u.id, name: u.name, colourIndex: u.colourIndex ?? 9, formerMember: false };
}
export function householdOf(userId: string): HouseholdRec | undefined {
  const u = db.users.find((x) => x.id === userId);
  return u?.householdId ? db.households.find((h) => h.id === u.householdId) : undefined;
}
export function ingredient(id: string): IngredientRec | undefined {
  return db.ingredients.find((i) => i.id === id);
}
export function ingredientRef(id: string): IngredientRef {
  const i = ingredient(id);
  if (!i) return { id, name: 'Unknown item', category: 'OTHER', canonicalUnit: 'PCS', isCustom: true };
  return { id: i.id, name: i.name, category: i.category, canonicalUnit: i.canonicalUnit, isCustom: i.isCustom };
}

// ---------- Recurrence ----------
export function recursOn(r: Recurrence, start: LocalDate, date: LocalDate): boolean {
  if (date < start) return false;
  switch (r.type) {
    case 'NONE':
      return date === start;
    case 'DAILY':
      return true;
    case 'WEEKLY':
      return (r.weekdays ?? []).includes(weekdayCode(date));
    case 'MONTHLY':
      return dayOfMonth(date) === (r.monthDay ?? dayOfMonth(start));
    case 'EVERY_N_DAYS':
      return daysBetween(start, date) % (r.intervalDays ?? 2) === 0;
    default:
      return false;
  }
}

/** Next due date after `from` for a recurring task. */
export function nextOccurrence(r: Recurrence, from: LocalDate): LocalDate | null {
  if (r.type === 'NONE') return null;
  for (let i = 1; i <= 400; i++) {
    const d = addDays(from, i);
    if (recursOn(r, from, d)) return d;
  }
  return null;
}

// ---------- Unit conversion (A8: same dimension only) ----------
const FACTORS: Partial<Record<Unit, { dim: string; f: number }>> = {
  G: { dim: 'w', f: 1 },
  KG: { dim: 'w', f: 1000 },
  ML: { dim: 'v', f: 1 },
  L: { dim: 'v', f: 1000 },
  TSP: { dim: 'v', f: 5 },
  TBSP: { dim: 'v', f: 15 },
  PCS: { dim: 'c', f: 1 },
  DOZEN: { dim: 'c', f: 12 },
};
export function convert(amount: number, from: Unit, to: Unit): number | null {
  if (from === to) return amount;
  const a = FACTORS[from];
  const b = FACTORS[to];
  if (!a || !b || a.dim !== b.dim) return null;
  return (amount * a.f) / b.f;
}

// ---------- Pantry ----------
export function totalOf(p: PantryRec): number {
  return Math.round(p.batches.reduce((s, b) => s + b.quantity, 0) * 1000) / 1000;
}
function batchStatus(b: BatchRec): PantryBatch['status'] {
  if (!b.expiryDate) return 'OK';
  const d = daysBetween(today(), b.expiryDate);
  if (d < 0) return b.kept ? 'EXPIRED_KEPT' : 'EXPIRED';
  if (d <= 2) return 'EXPIRING_SOON'; // PRD A5
  return 'OK';
}
export function pantryStatus(p: PantryRec): PantryStatus[] {
  const s = new Set<PantryStatus>();
  const total = totalOf(p);
  p.batches.forEach((b) => {
    if (b.quantity <= 0) return;
    const st = batchStatus(b);
    if (st === 'EXPIRED') s.add('EXPIRED');
    if (st === 'EXPIRING_SOON') s.add('EXPIRING_SOON');
  });
  if (total <= 0) s.add('OUT_OF_STOCK');
  else if (total < p.threshold) s.add('LOW_STOCK');
  return Array.from(s);
}
export function toPantryItem(p: PantryRec): PantryItem {
  const batches = [...p.batches]
    .filter((b) => b.quantity > 0 || p.batches.length === 1)
    .sort((a, b) => (a.expiryDate ?? '9999') .localeCompare(b.expiryDate ?? '9999'));
  const nearest = batches.find((b) => b.quantity > 0 && b.expiryDate)?.expiryDate ?? null;
  return {
    id: p.id,
    ingredient: ingredientRef(p.ingredientId),
    unit: p.unit,
    totalQuantity: totalOf(p),
    lowStockThreshold: p.threshold,
    storageLocation: p.location,
    status: pantryStatus(p),
    nearestExpiryDate: nearest,
    batches: batches.map((b) => ({ id: b.id, quantity: b.quantity, expiryDate: b.expiryDate, status: batchStatus(b) })),
    updatedBy: userRef(p.updatedBy),
    updatedAt: p.updatedAt,
  };
}
export function logPantry(p: PantryRec, change: number, reason: PantryLogEntry['reason'], userId: string | null) {
  db.pantryLog.unshift({ id: uid('log'), pantryId: p.id, changeAmount: change, unit: p.unit, reason, userId, createdAt: nowIso() });
}

/** Applies a delta; negatives consume earliest expiry first (FR-PAN-07). Returns the clamped amount actually applied. */
export function applyDelta(p: PantryRec, delta: number, userId: string | null, reason: PantryLogEntry['reason']): number {
  if (delta > 0) {
    const target = p.batches.find((b) => b.expiryDate === null) ?? p.batches[p.batches.length - 1];
    if (target) target.quantity = Math.round((target.quantity + delta) * 1000) / 1000;
    else p.batches.push({ id: uid('bat'), quantity: delta, expiryDate: null, kept: false });
    logPantry(p, delta, reason, userId);
  } else {
    let remaining = -delta;
    const ordered = [...p.batches].sort((a, b) => (a.expiryDate ?? '9999').localeCompare(b.expiryDate ?? '9999'));
    for (const b of ordered) {
      if (remaining <= 0) break;
      const take = Math.min(b.quantity, remaining);
      b.quantity = Math.round((b.quantity - take) * 1000) / 1000;
      remaining = Math.round((remaining - take) * 1000) / 1000;
    }
    const applied = -delta - remaining;
    if (applied > 0) logPantry(p, -applied, reason, userId);
    delta = -applied;
  }
  const nonEmpty = p.batches.filter((b) => b.quantity > 0);
  p.batches = nonEmpty.length ? nonEmpty : [{ id: p.batches[0]?.id ?? uid('bat'), quantity: 0, expiryDate: null, kept: false }];
  p.updatedBy = userId;
  p.updatedAt = nowIso();
  return delta;
}

// ---------- Shopping ----------
export function toShoppingItem(s: ShoppingRec): ShoppingItem {
  const ing = s.ingredientId ? ingredientRef(s.ingredientId) : null;
  return {
    id: s.id,
    ingredient: ing,
    customName: s.customName,
    quantity: s.quantity,
    category: ing?.category ?? 'OTHER',
    bought: s.bought,
    sources: s.sources,
    addedBy: userRef(s.addedBy),
    createdAt: s.createdAt,
  };
}

/** Adds or merges an item on the shopping list (FR-SHOP-03). Returns the record and whether it was new. */
export function addToShopping(
  householdId: string,
  ingredientId: string,
  quantity: { amount: number; unit: Unit } | null,
  source: { source: ShoppingSource; mealPlanId: string | null; recipeName: string | null; isAutomatic: boolean },
  addedBy: string | null,
): { rec: ShoppingRec; created: boolean } {
  const existing = db.shopping.find((s) => s.householdId === householdId && s.ingredientId === ingredientId && !s.bought);
  if (existing) {
    if (quantity && existing.quantity) {
      const conv = convert(quantity.amount, quantity.unit, existing.quantity.unit);
      if (conv !== null) existing.quantity.amount = Math.round((existing.quantity.amount + conv) * 1000) / 1000;
    } else if (quantity && !existing.quantity) existing.quantity = { ...quantity };
    if (!existing.sources.some((x) => x.source === source.source && x.mealPlanId === source.mealPlanId)) existing.sources.push(source);
    return { rec: existing, created: false };
  }
  const rec: ShoppingRec = { id: uid('shop'), householdId, ingredientId, customName: null, quantity, bought: false, sources: [source], addedBy, createdAt: nowIso() };
  db.shopping.push(rec);
  return { rec, created: true };
}

/** R1: an item that crossed below its threshold goes on the shopping list. */
/** R1: when an item runs low, or its last bit is used while it was already low. `before` is the stock before the change. */
export function maybeRestock(p: PantryRec, before: number, changes: LinkedChange[], undo: (() => void)[]) {
  const hh = db.households.find((h) => h.id === p.householdId);
  if (!hh?.rules.R1) return;
  const ranLow = totalOf(p) < p.threshold && before >= p.threshold;
  const ranOut = totalOf(p) <= 0 && before > 0;
  if (!ranLow && !ranOut) return;
  const ing = ingredient(p.ingredientId);
  const need = Math.max(p.threshold * 2 - totalOf(p), p.threshold || 1);
  const listBefore = JSON.stringify(db.shopping);
  const { rec, created } = addToShopping(p.householdId, p.ingredientId, { amount: need, unit: p.unit }, { source: 'LOW_STOCK', mealPlanId: null, recipeName: null, isAutomatic: true }, null);
  if (created || rec) {
    changes.push({ module: 'SHOPPING', kind: created ? 'CREATED' : 'UPDATED', summary: `Added ${ing?.name ?? 'item'} to Shopping list`, targetId: rec.id, targetPath: '/kitchen/shopping' });
    undo.push(() => {
      db.shopping = JSON.parse(listBefore) as ShoppingRec[];
    });
  }
}

// ---------- Recipes ----------
export function stockOf(householdId: string, ingredientId: string): { amount: number; unit: Unit; expiring: boolean } | null {
  const p = db.pantry.find((x) => x.householdId === householdId && x.ingredientId === ingredientId);
  if (!p) return null;
  const st = pantryStatus(p);
  return { amount: totalOf(p), unit: p.unit, expiring: st.includes('EXPIRING_SOON') || st.includes('EXPIRED') };
}

export function availabilityFor(r: Pick<RecipeRec, 'servings' | 'ingredients'>, householdId: string, servings: number): IngredientAvailability[] {
  const hh = db.households.find((h) => h.id === householdId);
  const scale = servings / r.servings;
  return r.ingredients.map((ri) => {
    const needed = { amount: Math.round(ri.quantity * scale * 100) / 100, unit: ri.unit };
    const stock = stockOf(householdId, ri.ingredientId);
    let state: AvailabilityState;
    let have: { amount: number; unit: Unit } | null = null;
    if (hh?.staples.includes(ri.ingredientId) && (!stock || stock.amount > 0)) {
      state = 'STAPLE';
      have = stock ? { amount: stock.amount, unit: stock.unit } : null;
    } else if (!stock || stock.amount <= 0) {
      state = 'MISSING';
    } else {
      const conv = convert(stock.amount, stock.unit, ri.unit);
      if (conv === null) {
        state = 'CHECK_QUANTITY';
        have = { amount: stock.amount, unit: stock.unit };
      } else {
        have = { amount: Math.round(conv * 100) / 100, unit: ri.unit };
        state = conv >= needed.amount ? 'AVAILABLE' : 'NOT_ENOUGH';
      }
    }
    return { ingredient: ingredientRef(ri.ingredientId), needed, have, state, isEssential: ri.isEssential };
  });
}

/** The recipe as it is cooked with these choices (FR-COOK-13): scaled, spiced and with the extras added. */
export function customised(r: RecipeRec, { servings, spiceLevel, extras }: Choices): RecipeRec {
  const round = (n: number) => Math.round(n * 100) / 100;
  const spice = SPICE[spiceLevel];
  const lines = r.ingredients.map((i) => ({ ...i, quantity: round((i.quantity * servings * (CHILLI_IDS.includes(i.ingredientId) ? spice.factor : 1)) / r.servings) }));
  const add = (ingredientId: string, quantity: number, isEssential: boolean) => {
    const line = lines.find((l) => l.ingredientId === ingredientId);
    const unit = db.ingredients.find((i) => i.id === ingredientId)?.canonicalUnit ?? 'G';
    if (line) line.quantity = round(line.quantity + quantity);
    else lines.push({ ingredientId, quantity, unit, isEssential });
  };
  if (spice.addedPerServing && !lines.some((l) => CHILLI_IDS.includes(l.ingredientId))) add('ing-chilli-powder', spice.addedPerServing * servings, false);
  EXTRAS.filter((e) => extras.includes(e.extra)).forEach((e) => add(e.ingredientId, e.amountPerServing * servings, true));
  return { ...r, servings, ingredients: lines };
}

export function cardFor(r: RecipeRec, userId: string, householdId: string): RecipeCard {
  const av = availabilityFor(r, householdId, r.servings);
  const counts = av.reduce(
    (acc, a) => {
      if (a.state === 'AVAILABLE' || a.state === 'STAPLE' || a.state === 'CHECK_QUANTITY') acc.full += 1;
      else if (a.state === 'NOT_ENOUGH') acc.half += 1;
      return acc;
    },
    { full: 0, half: 0 },
  );
  const score = Math.round(((counts.full + counts.half * 0.5) / Math.max(1, av.length)) * 100);
  const usesExpiring = r.ingredients.some((ri) => stockOf(householdId, ri.ingredientId)?.expiring);
  return {
    id: r.id,
    name: r.name,
    cuisine: r.cuisine,
    diet: r.diet,
    mealTypes: r.mealTypes,
    prepMinutes: r.prepMinutes,
    difficulty: r.difficulty,
    imageUrl: r.imageUrl ?? null,
    isCustom: r.householdId !== null,
    isFavourite: db.favourites.includes(`${userId}:${r.id}`),
    matchScore: score,
    missingEssential: av.filter((a) => a.isEssential && a.state === 'MISSING').map((a) => a.ingredient.name),
    usesExpiringItems: usesExpiring,
    availableCount: counts.full,
    requiredCount: av.length,
    nutrition: nutritionFor(r.ingredients, r.servings),
  };
}

/** Like the API, `servings` and `ingredients` stay as the recipe is written; availability and nutrition follow the choices. */
export function recipeDetail(r: RecipeRec, userId: string, householdId: string, choices: Partial<Choices> = {}): Recipe {
  const { servings = r.servings, spiceLevel = 'REGULAR', extras = [] } = choices;
  const cooked = customised(r, { servings, spiceLevel, extras });
  const card = cardFor(cooked, userId, householdId);
  const user = db.users.find((u) => u.id === userId);
  return {
    ...card,
    description: r.description,
    servings: r.servings,
    spiceLevel,
    extras,
    options: {
      spiceLevels: r.ingredients.some((i) => CHILLI_IDS.includes(i.ingredientId)) ? ['MILD', 'REGULAR', 'HOT', 'EXTRA_HOT'] : ['REGULAR', 'HOT', 'EXTRA_HOT'],
      extras: EXTRAS.map(({ ingredientId, ...option }) => {
        const ingredient = ingredientRef(ingredientId);
        return { ...option, ingredient, unit: ingredient.canonicalUnit };
      }),
    },
    steps: r.steps,
    ingredients: r.ingredients.map((ri) => ({ ingredient: ingredientRef(ri.ingredientId), quantity: ri.quantity, unit: ri.unit, isEssential: ri.isEssential })),
    availability: availabilityFor(cooked, householdId, servings),
    createdBy: userRef(r.createdBy),
    canEdit: r.householdId !== null && (r.createdBy === userId || user?.role === 'OWNER'),
    version: r.version,
  };
}

// ---------- Tasks ----------
export function isTaskOverdue(t: TaskRec): boolean {
  if (t.status !== 'PENDING' || !t.dueDate) return false;
  const d = daysBetween(today(), t.dueDate);
  if (d < 0) return true;
  if (d > 0) return false;
  return t.dueTime ? timeToMinutes(t.dueTime) < nowMinutes() : false;
}
export function toTask(t: TaskRec): Task {
  let blocked = false;
  const steps = t.steps.map((s, i) => {
    const locked = blocked;
    if (s.status !== 'DONE') blocked = true;
    return { id: s.id, title: s.title, order: i + 1, status: s.status, locked: locked && s.status !== 'DONE', completedAt: s.completedAt };
  });
  return {
    id: t.id,
    title: t.title,
    notes: t.notes,
    dueDate: t.dueDate,
    dueTime: t.dueTime,
    priority: t.priority,
    reminderOffsetMinutes: t.reminderOffsetMinutes,
    recurrence: t.recurrence,
    status: t.status,
    completedAt: t.completedAt,
    isOverdue: isTaskOverdue(t),
    source: t.source,
    mealPlanId: t.mealPlanId,
    steps,
    stepProgress: { done: t.steps.filter((s) => s.status === 'DONE').length, total: t.steps.length },
    version: t.version,
  };
}

// ---------- Chores ----------
export function toChore(c: ChoreRec, userId: string): Chore {
  const user = db.users.find((u) => u.id === userId);
  return {
    id: c.id,
    title: c.title,
    category: c.category,
    recurrence: c.recurrence,
    startDate: c.startDate,
    dueTime: c.dueTime,
    assignee: userRef(c.assigneeId),
    createdBy: userRef(c.createdById) ?? { id: c.createdById, name: 'Former member', colourIndex: 9, formerMember: true },
    active: c.active,
    canDelete: user?.role === 'OWNER' || c.createdById === userId,
    version: c.version,
  };
}

export function occurrencesFor(householdId: string, from: LocalDate, to: LocalDate, userId: string): ChoreOccurrence[] {
  const t = today();
  const user = db.users.find((u) => u.id === userId);
  const out: ChoreOccurrence[] = [];
  const includeYesterday = from === t;
  const start = includeYesterday ? addDays(from, -1) : from;
  for (let date = start; date <= to; date = addDays(date, 1)) {
    db.chores
      .filter((c) => c.householdId === householdId && c.active)
      .forEach((c) => {
        if (!recursOn(c.recurrence, c.startDate, date)) return;
        const id = `${c.id}_${date}`;
        const o = db.occ[id];
        const dueDate = o?.dueDate ?? date;
        let status: ChoreOccurrence['status'] = o?.status ?? 'PENDING';
        if (status === 'PENDING' && dueDate < t) status = 'MISSED';
        if (date < from && status !== 'MISSED') return; // yesterday: only missed ones (FR-CHORE-03)
        const overdue =
          status === 'MISSED' || (status === 'PENDING' && dueDate === t && c.dueTime !== null && timeToMinutes(c.dueTime) < nowMinutes());
        out.push({
          id,
          choreId: c.id,
          title: c.title,
          category: c.category,
          dueDate,
          dueTime: c.dueTime,
          scheduledDate: date,
          assignee: userRef(c.assigneeId),
          status,
          isOverdue: overdue,
          completedBy: userRef(o?.completedById ?? null),
          completedAt: o?.completedAt ?? null,
          canComplete: user?.role === 'OWNER' || c.assigneeId === userId || c.assigneeId === null,
        });
      });
  }
  return out.sort((a, b) => (a.dueDate + (a.dueTime ?? '99') + a.title).localeCompare(b.dueDate + (b.dueTime ?? '99') + b.title));
}

// ---------- Wardrobe ----------
export function toOutfit(o: OutfitRec): Outfit {
  return {
    id: o.id,
    items: o.itemIds.map((id) => db.clothes.find((c) => c.id === id)).filter((c): c is ClothingRec => Boolean(c)).map(stripUser),
    occasion: o.occasion,
    saved: o.saved,
    lastWornOn: o.lastWornOn,
    createdAt: o.createdAt,
  };
}
export function stripUser(c: ClothingRec): ClothingItem {
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  const { userId, ...rest } = c;
  return rest;
}

// ---------- Devices ----------
export function toDevice(d: DeviceRec): Device {
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  const { householdId, lastChangedById, ...rest } = d;
  return { ...rest, lastChangedBy: userRef(lastChangedById) };
}

// ---------- Notifications ----------
export function notify(userId: string, type: NotificationType, title: string, body: string, targetPath: string) {
  db.notifications.unshift({ id: uid('notif'), userId, type, title, body, targetPath, read: false, createdAt: nowIso() });
}

// ---------- Undo registry (in memory; AD7 30-minute window) ----------
const batches = new Map<string, { undo: (() => void)[]; expiresAt: number; userId: string; done: boolean }>();
export function recordBatch(userId: string, undo: (() => void)[]): { id: string; expiresAt: string } {
  const id = uid('batch');
  const expiresAt = Date.now() + 30 * 60_000;
  batches.set(id, { undo, expiresAt, userId, done: false });
  return { id, expiresAt: new Date(expiresAt).toISOString() };
}
export function undoBatch(id: string): 'ok' | 'expired' | 'missing' {
  const b = batches.get(id);
  if (!b) return 'missing';
  if (b.done || b.expiresAt < Date.now()) return 'expired';
  [...b.undo].reverse().forEach((fn) => fn());
  b.done = true;
  return 'ok';
}

export const RULE_IDS = seed.RULES.map((r) => r.ruleId as RuleId);
