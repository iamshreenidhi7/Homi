/**
 * The API contract (docs/API.md §7) as the frontend uses it.
 *
 * AGENTS.md §6.1: API types come from `src/api/generated/schema.ts` (`npm run generate:api`, never edited by hand).
 * This file re-exports them under the names the frontend uses. The few request bodies written by hand here (`…Write`)
 * are shared by a create and an update form; `contract.check.ts` checks that the API accepts them.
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
export type ClothingType = NonNullable<S['CreateItemRequest']['clothingType']>;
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

// ---- §8.1 Password reset ----
export type PasswordResetRequest = S['PasswordResetRequest'];
export type ConfirmPasswordResetRequest = S['ConfirmPasswordResetRequest'];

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
export type Quantity = S['Quantity'];
/** API.md §7.1: `id`, `name` and `colourIndex` are null with `formerMember: true` once the user has left (DR-03). */
export type UserRef = S['UserRef'];
export type IngredientRef = S['IngredientRef'];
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
export type Ingredient = S['Ingredient'];
export type PantryBatch = S['PantryBatch'];
export type PantryItem = S['PantryItem'];
export type PantryStatus = PantryItem['status'][number];
export type PantryLogEntry = S['PantryLogEntry'];

// ---- §7.6 Recipes, meal plans, shopping ----
export type RecipeCard = S['RecipeCard'];
export type Recipe = S['Recipe'];
export type RecipeIngredient = S['RecipeIngredient'];
/** Estimated for one serving; follows the chosen spice level and extras (ADR 0034). */
export type Nutrition = S['Nutrition'];
export type NutritionBenefit = Nutrition['benefits'][number];
export type SpiceLevel = Recipe['spiceLevel'];
export type RecipeExtra = Recipe['extras'][number];
export type RecipeExtraOption = Recipe['options']['extras'][number];
export type IngredientAvailability = S['IngredientAvailability'];
export type AvailabilityState = IngredientAvailability['state'];
/** An AI suggestion from `POST /recipes/ideas`; not saved until the user asks (ADR 0032). */
export type RecipeIdea = S['RecipeIdea'];
export type RecipeIdeas = S['RecipeIdeas'];
export type RecipeIdeasRequest = S['RecipeIdeasRequest'];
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
export type MealPlan = S['MealPlan'];
export type MealPlanStatus = MealPlan['status'];
export type DeductionLine = S['DeductionLine'];
export type DeductionPreview = S['DeductionPreview'];
export type ShoppingItem = S['ShoppingItem'];
export type ShoppingSource = S['ShoppingItemSource']['source'];
/** One bought item in `POST /shopping/complete`. `addToPantry` and `category` are for hand-typed items (ADR 0020). */
export type RestockLine = S['CompletedItemRequest'];

// ---- §7.7 Wardrobe, devices, intelligence, notifications ----
export type ClothingItem = S['ClothingItem'];
/** Body of POST /wardrobe/items and PATCH /wardrobe/items/{id}. `name: null` clears the name on PATCH. */
export interface ClothingWrite {
  name?: string | null;
  category: ClothingCategory;
  /** Must be a kind of `category`. */
  clothingType?: ClothingType;
  colour: ClothingColour;
  occasions: Occasion[];
  seasons: Season[];
  warmth?: Warmth;
  rainReady?: boolean;
}
/** Answer of POST /wardrobe/items/from-photo: the saved item with the tags HOMI worked out (ADR 0032). */
export type ClothingFromPhoto = S['ClothingItemPhotoResponse'];
export type Warmth = ClothingItem['warmth'];
export type ClothingPattern = NonNullable<ClothingItem['pattern']>;
export type City = S['City'];
export type WeatherCity = S['WeatherCity'];
export type DayWeather = S['DayWeather'];
export type OutfitOption = S['OutfitOption'];
export type OutfitExtra = S['OutfitExtra'];
export type OutfitOptionsRequest = S['OutfitOptionsRequest'];
export type OutfitOptionsResponse = S['OutfitOptionsResponse'];
export type StyleAspect = S['OutfitAspect']['aspect'];
export type StylePriority = S['UnderstoodRequest']['priorities'][number];
export type WardrobeGap = S['WardrobeGap'];
export type Trip = S['Trip'];
export type TripDay = S['TripDay'];
export type TripSummary = S['TripSummary'];
export type TripWrite = S['CreateTripRequest'];
export type TripUpdate = S['UpdateTripRequest'];
export type BagSize = Trip['bag'];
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
export type Briefing = S['Briefing'];
export type RuleSetting = S['RuleSetting'];
/** `body` and `targetPath` may be null (a notification with nowhere to go). */
export type AppNotification = S['Notification'];
export type NotificationSettings = S['NotificationSettings'];
export type AlexaStatus = S['AlexaStatus'];
export type AlexaAuthorization = S['AlexaAuthorization'];
export type AuthorizeAlexaRequest = S['AuthorizeAlexaRequest'];
