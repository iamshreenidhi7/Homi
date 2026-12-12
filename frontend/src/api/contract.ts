/**
 * The API contract (docs/API.md §7) as the frontend uses it.
 *
 * AGENTS.md §6.1: API types come from `src/api/generated/schema.ts` (`npm run generate:api`, never edited by hand).
 * - Modules whose backend follows the contract conventions (common, accounts, household, tasks, homecare,
 *   notifications, wardrobe, devices, intelligence: backend `ContractConventions`) are re-exported from the
 *   generated schema below.
 * - The kitchen modules (pantry, recipes, shopping) are still generated with every field optional and some names
 *   differ from API.md (`PantryItemResponse` for `PantryItem`). Until they are annotated, those types stay written
 *   from API.md here, and `contract.check.ts` fails the type check if a field is added, removed or renamed on
 *   either side.
 */
import type { components } from './generated/schema';

type S = components['schemas'];

// ---- DATABASE.md §2.5 shared enumerations, taken from the generated schema ----
export type Role = S['HouseholdMember']['role'];
export type Diet = S['CreateRecipeRequest']['diet'];
export type Cuisine = S['CreateRecipeRequest']['cuisine'];
export type MealType = S['CreateRecipeRequest']['mealTypes'][number];
export type Difficulty = S['CreateRecipeRequest']['difficulty'];
export type Priority = S['Task']['priority'];
export type RecurrenceType = S['Recurrence']['type'];
export type ChoreCategory = S['Chore']['category'];
export type IngredientCategory = NonNullable<S['CreateIngredientRequest']['category']>;
export type Unit = S['QuantityDto']['unit'];
export type StorageLocation = NonNullable<S['AddStockRequest']['storageLocation']>;
export type ClothingCategory = S['CreateItemRequest']['category'];
export type ClothingColour = S['CreateItemRequest']['colour'];
export type Occasion = S['OutfitRequest']['occasion'];
export type Season = NonNullable<S['CreateItemRequest']['seasons']>[number];
export type DeviceType = S['CreateDeviceRequest']['type'];
export type RuleId = S['RuleSetting']['ruleId'];
export type NotificationType = S['Notification']['type'];
export type Weekday = NonNullable<S['Recurrence']['weekdays']>[number];
export type ErrorCode = S['ProblemDetails']['code'];

/** ISO local date, `YYYY-MM-DD`. */
export type LocalDate = string;
/** Local time, `HH:mm` (24-hour on the wire). */
export type LocalTime = string;
/** ISO 8601 instant in UTC. */
export type Instant = string;

// ---- §3.2 Token response ----
/** API.md §3.2. The refresh token is only ever a cookie. */
export type TokenResponse = S['TokenResponse'];

// ---- §6.1 Page envelope ----
export interface Page<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
}

// ---- §5.2 Problem details ----
export type FieldError = S['FieldError'];
export type ProblemDetails = Omit<S['ProblemDetails'], 'code' | 'current'> & {
  /** A known `ErrorCode`; kept as string so a code added on the server degrades to the generic message. */
  code: string;
  current?: unknown;
};

// ---- §7.1 Common value objects ----
export interface Quantity {
  amount: number;
  unit: Unit;
}
/** API.md §7.1: `id`, `name` and `colourIndex` are null with `formerMember: true` once the user has left (DR-03). */
export type UserRef = S['UserRef'];
export interface IngredientRef {
  id: string;
  name: string;
  category: IngredientCategory;
  canonicalUnit: Unit;
  isCustom: boolean;
}
/** The API sends the fields that do not apply to the type as null. */
export type Recurrence = S['Recurrence'];

// ---- §7.2 Action results ----
export type ChangeModule = 'TASKS' | 'PANTRY' | 'RECIPES' | 'SHOPPING' | 'WARDROBE';
/** `module` and `kind` are plain strings in the spec; the UI knows the `ChangeModule` values and falls back for others. */
export type LinkedChange = Omit<S['LinkedChange'], 'module' | 'kind'> & {
  module: string;
  kind: string;
};
export type LinkedChanges = Omit<S['LinkedChanges'], 'changes'> & { changes: LinkedChange[] };
export type SuggestionType = 'NEXT_STEP_REMINDER' | 'RESCHEDULE' | 'IRON_OUTFIT' | 'UPDATE_PANTRY';
export interface Suggestion {
  type: SuggestionType;
  message: string;
  acceptAction: { method: 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE'; path: string; body?: unknown };
}
export type WarningCode = 'PUSH_UNAVAILABLE' | 'IMAGE_UPLOAD_FAILED' | 'WEATHER_UNAVAILABLE' | 'UNIT_NEEDS_CHECK';
export interface ApiWarning {
  code: WarningCode;
  message: string;
}
export interface ActionResult<T> {
  data: T;
  linkedChanges: LinkedChanges | null;
  suggestions: Suggestion[];
  warnings: ApiWarning[];
}

// ---- §7.3 Account and household ----
export type HouseholdSummary = S['HouseholdSummary'];
export type Me = S['Me'];
export type HouseholdMember = S['HouseholdMember'];
export type Household = S['Household'];

// ---- §7.4 Tasks and chores ----
export type TaskStatus = S['Task']['status'];
export type TaskStep = S['TaskStep'];
export type Task = S['Task'];
export interface TaskWrite {
  title: string;
  notes?: string | null;
  dueDate?: LocalDate | null;
  dueTime?: LocalTime | null;
  priority?: Priority;
  reminderOffsetMinutes?: number | null;
  recurrence?: Recurrence;
  steps?: { id?: string; title: string }[];
  version?: number;
}
export type TaskTemplate = S['TaskTemplate'];
export type RescheduleOptions = S['RescheduleOptions'];
export type Chore = S['Chore'];
export interface ChoreWrite {
  title: string;
  category?: ChoreCategory;
  recurrence: Recurrence;
  startDate?: LocalDate;
  dueTime?: LocalTime | null;
  assigneeUserId?: string | null;
  active?: boolean;
  version?: number;
}
export type ChoreOccurrenceStatus = S['ChoreOccurrence']['status'];
export type ChoreOccurrence = S['ChoreOccurrence'];
export type ChoreHistory = S['ChoreHistory'];

// ---- §7.5 Pantry ----
export interface Ingredient {
  id: string;
  name: string;
  aliases: string[];
  category: IngredientCategory;
  canonicalUnit: Unit;
  defaultThreshold: number | null;
  isCustom: boolean;
}
export type PantryStatus = 'EXPIRING_SOON' | 'EXPIRED' | 'LOW_STOCK' | 'OUT_OF_STOCK';
export interface PantryBatch {
  id: string;
  quantity: number;
  expiryDate: LocalDate | null;
  status: 'OK' | 'EXPIRING_SOON' | 'EXPIRED' | 'EXPIRED_KEPT';
}
export interface PantryItem {
  id: string;
  ingredient: IngredientRef;
  unit: Unit;
  totalQuantity: number;
  lowStockThreshold: number;
  storageLocation: StorageLocation | null;
  status: PantryStatus[];
  nearestExpiryDate: LocalDate | null;
  batches: PantryBatch[];
  updatedBy: UserRef | null;
  updatedAt: Instant;
}
export interface PantryLogEntry {
  id: string;
  changeAmount: number;
  unit: Unit;
  reason: string;
  user: UserRef | null;
  createdAt: Instant;
}

// ---- §7.6 Recipes, meal plans, shopping ----
export interface RecipeCard {
  id: string;
  name: string;
  cuisine: Cuisine;
  diet: Diet;
  mealTypes: MealType[];
  prepMinutes: number;
  difficulty: Difficulty;
  imageUrl: string | null;
  isCustom: boolean;
  isFavourite: boolean;
  matchScore: number;
  missingEssential: string[];
  usesExpiringItems: boolean;
  availableCount: number;
  requiredCount: number;
}
export type AvailabilityState = 'AVAILABLE' | 'NOT_ENOUGH' | 'MISSING' | 'CHECK_QUANTITY' | 'STAPLE';
export interface IngredientAvailability {
  ingredient: IngredientRef;
  needed: Quantity;
  have: Quantity | null;
  state: AvailabilityState;
  isEssential: boolean;
}
export interface RecipeIngredient {
  ingredient: IngredientRef;
  quantity: number;
  unit: Unit;
  isEssential: boolean;
}
export interface Recipe extends RecipeCard {
  description: string | null;
  servings: number;
  steps: string[];
  ingredients: RecipeIngredient[];
  availability: IngredientAvailability[];
  createdBy: UserRef | null;
  canEdit: boolean;
  version: number;
}
export interface RecipeWrite {
  name: string;
  description?: string | null;
  cuisine: Cuisine;
  diet: Diet;
  mealTypes: MealType[];
  prepMinutes: number;
  difficulty: Difficulty;
  servings: number;
  steps: string[];
  ingredients: { ingredientId: string; quantity: number; unit: Unit; isEssential: boolean }[];
  version?: number;
}
export type MealPlanStatus = 'PLANNED' | 'COOKED' | 'CANCELLED';
export interface MealPlan {
  id: string;
  recipeId: string | null;
  recipeName: string;
  plannedDate: LocalDate;
  plannedTime: LocalTime | null;
  servings: number;
  status: MealPlanStatus;
  cookingTaskId: string | null;
  createdBy: UserRef | null;
  cookedAt: Instant | null;
}
export interface DeductionLine {
  pantryItemId: string | null;
  ingredient: IngredientRef;
  deduct: Quantity;
  currentlyHave: Quantity | null;
  remainingAfter: Quantity | null;
  state: AvailabilityState;
}
export interface DeductionPreview {
  mealPlanId: string;
  lines: DeductionLine[];
}
export type ShoppingSource = 'MANUAL' | 'LOW_STOCK' | 'RECIPE';
export interface ShoppingItem {
  id: string;
  ingredient: IngredientRef | null;
  customName: string | null;
  quantity: Quantity | null;
  category: IngredientCategory;
  bought: boolean;
  sources: { source: ShoppingSource; mealPlanId: string | null; recipeName: string | null; isAutomatic: boolean }[];
  addedBy: UserRef | null;
  createdAt: Instant;
}

// ---- §7.7 Wardrobe, devices, intelligence, notifications ----
export type ClothingItem = S['ClothingItem'];
/** Body of POST /wardrobe/items and PATCH /wardrobe/items/{id}. `name: null` clears the name on PATCH. */
export interface ClothingWrite {
  name?: string | null;
  category: ClothingCategory;
  colour: ClothingColour;
  occasions: Occasion[];
  seasons: Season[];
}
export type OutfitSuggestion = S['OutfitSuggestion'];
export type Outfit = S['Outfit'];
export type OutfitSuggestionsResponse = S['OutfitSuggestionsResponse'];
export type Device = S['Device'];
export type DeviceSchedule = S['DeviceSchedule'];
export type DeviceLogEntry = S['DeviceLogEntry'];
export type WhatsNextKind = S['WhatsNextItem']['kind'];
export type Severity = S['WhatsNextItem']['reasonSeverity'];
/** `targetId` is null for an item that points at a whole screen (the grocery run). */
export type WhatsNextItem = S['WhatsNextItem'];
export type BriefingItem = S['BriefingItem'];
/** The meal suggestion is a kitchen RecipeCard, which is still written by hand above (see the header). */
export type Briefing = Omit<S['Briefing'], 'mealSuggestion'> & { mealSuggestion: RecipeCard | null };
export type RuleSetting = S['RuleSetting'];
/** `body` and `targetPath` may be null (a notification with nowhere to go). */
export type AppNotification = S['Notification'];
export type NotificationSettings = S['NotificationSettings'];
