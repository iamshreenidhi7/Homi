import type {
  UserRef,
  BagSize,
  ChoreCategory,
  ClothingCategory,
  ClothingColour,
  ClothingType,
  ClothingPattern,
  DayWeather,
  Cuisine,
  DeviceType,
  Diet,
  Difficulty,
  IngredientCategory,
  MealType,
  NotificationType,
  NutritionBenefit,
  Occasion,
  Priority,
  RecipeExtra,
  Recurrence,
  Season,
  SpiceLevel,
  StorageLocation,
  StyleAspect,
  StylePriority,
  Warmth,
} from '@/api/contract';
import { WEEKDAY_LABELS } from './dates';

/** Sentence-case display labels for API enums (DESIGN §14.2, Indian English). */
export const INGREDIENT_CATEGORY_LABELS: Record<IngredientCategory, string> = {
  VEGETABLES: 'Vegetables',
  FRUITS: 'Fruits',
  DAIRY: 'Dairy',
  GRAINS_PULSES: 'Grains and pulses',
  SPICES: 'Spices',
  MEAT_SEAFOOD: 'Meat and seafood',
  BAKERY: 'Bakery',
  SNACKS: 'Snacks',
  BEVERAGES: 'Beverages',
  CONDIMENTS: 'Condiments',
  FROZEN: 'Frozen',
  OTHER: 'Other',
};
export const STORAGE_LABELS: Record<StorageLocation, string> = { FRIDGE: 'Fridge', FREEZER: 'Freezer', SHELF: 'Shelf' };
export const CHORE_CATEGORY_LABELS: Record<ChoreCategory, string> = {
  CLEANING: 'Cleaning',
  KITCHEN: 'Kitchen',
  LAUNDRY: 'Laundry',
  PLANTS: 'Plants',
  PETS: 'Pets',
  MAINTENANCE: 'Maintenance',
  OTHER: 'Other',
};
export const PRIORITY_LABELS: Record<Priority, string> = { LOW: 'Low', MEDIUM: 'Medium', HIGH: 'High' };
export const DIET_LABELS: Record<Diet, string> = {
  VEGETARIAN: 'Veg',
  VEGAN: 'Vegan',
  EGGETARIAN: 'Eggetarian',
  NON_VEGETARIAN: 'Non-veg',
};
export const DIET_LONG_LABELS: Record<Diet, string> = {
  VEGETARIAN: 'Vegetarian',
  VEGAN: 'Vegan',
  EGGETARIAN: 'Eggetarian',
  NON_VEGETARIAN: 'Non-vegetarian',
};
export const CUISINE_LABELS: Record<Cuisine, string> = {
  INDIAN: 'Indian',
  INDO_CHINESE: 'Indo-Chinese',
  SOUTH_ASIAN: 'South Asian',
  CHINESE: 'Chinese',
  JAPANESE: 'Japanese',
  KOREAN: 'Korean',
  THAI: 'Thai',
  VIETNAMESE: 'Vietnamese',
  SOUTHEAST_ASIAN: 'Southeast Asian',
  MIDDLE_EASTERN: 'Middle Eastern',
  AFRICAN: 'African',
  ITALIAN: 'Italian',
  GREEK: 'Greek',
  SPANISH: 'Spanish',
  FRENCH: 'French',
  BRITISH: 'British',
  EASTERN_EUROPEAN: 'Eastern European',
  CONTINENTAL: 'Continental',
  AMERICAN: 'American',
  MEXICAN: 'Mexican',
  LATIN_AMERICAN: 'Latin American',
  CARIBBEAN: 'Caribbean',
  OTHER: 'Other',
};
export const MEAL_TYPE_LABELS: Record<MealType, string> = {
  BREAKFAST: 'Breakfast',
  LUNCH: 'Lunch',
  DINNER: 'Dinner',
  SNACK: 'Snack',
};
/** Default cooking time per meal type for the Cook this sheet (DESIGN §15.5 S18). */
export const MEAL_TYPE_DEFAULT_TIME: Record<MealType, string> = {
  BREAKFAST: '08:00',
  LUNCH: '13:00',
  DINNER: '20:00',
  SNACK: '17:00',
};
export const SPICE_LEVEL_LABELS: Record<SpiceLevel, string> = { MILD: 'Mild', REGULAR: 'Regular', HOT: 'Hot', EXTRA_HOT: 'Extra hot' };
export const RECIPE_EXTRA_LABELS: Record<RecipeExtra, string> = {
  PANEER: 'Paneer',
  TOFU: 'Tofu',
  CHICKPEAS: 'Chickpeas',
  SOYA_CHUNKS: 'Soya chunks',
  EGGS: 'Eggs',
  CHICKEN_BREAST: 'Chicken breast',
  PRAWNS: 'Prawns',
  SPINACH: 'Spinach',
  BROCCOLI: 'Broccoli',
  MUSHROOM: 'Mushroom',
  CAPSICUM: 'Capsicum',
  CARROT: 'Carrot',
  GREEN_PEAS: 'Green peas',
  SWEET_CORN: 'Sweet corn',
  ZUCCHINI: 'Zucchini',
  GREEK_YOGURT: 'Greek yogurt',
  ALMONDS: 'Almonds',
  WALNUTS: 'Walnuts',
  PEANUT_BUTTER: 'Peanut butter',
  BANANA: 'Banana',
  STRAWBERRY: 'Strawberry',
  APPLE: 'Apple',
};
/** `why` says what the nutrient does, or what the claim means. No medical advice (FR-COOK-12). */
export const NUTRITION_BENEFIT_LABELS: Record<NutritionBenefit, { label: string; why: string }> = {
  HIGH_PROTEIN: { label: 'High protein', why: 'Helps build and repair muscle' },
  HIGH_FIBRE: { label: 'High fibre', why: 'Good for digestion and keeps you full for longer' },
  IRON_RICH: { label: 'Rich in iron', why: 'Helps your blood carry oxygen' },
  CALCIUM_RICH: { label: 'Rich in calcium', why: 'Keeps bones and teeth strong' },
  VITAMIN_C_RICH: { label: 'Rich in vitamin C', why: 'Supports immunity and helps you absorb iron' },
  LOW_CARB: { label: 'Low carb', why: '15 g of carbs or less' },
  LOW_FAT: { label: 'Low fat', why: '5 g of fat or less' },
  LIGHT: { label: 'Light', why: '300 kcal or less' },
};
export const DIFFICULTY_LABELS: Record<Difficulty, string> = { EASY: 'Easy', MEDIUM: 'Medium', HARD: 'Hard' };
export const CLOTHING_CATEGORY_LABELS: Record<ClothingCategory, string> = {
  TOP: 'Top',
  BOTTOM: 'Bottom',
  DRESS: 'Dress',
  KURTA_SET: 'Kurta or kurti set',
  OUTERWEAR: 'Outerwear',
  FOOTWEAR: 'Shoes',
  ACCESSORY: 'Accessory',
};
export const CLOTHING_TYPE_LABELS: Record<ClothingType, string> = {
  CASUAL_TEE: 'Casual tee',
  CROP_TOP: 'Crop top',
  FITTED_TOP: 'Fitted top',
  SHORT_KURTI: 'Short kurti',
  LONG_KURTI: 'Long kurti',
  KURTA: 'Kurta',
  OTHER_TOP: 'Shirt or other top',
  JACKET: 'Jacket',
  BLAZER: 'Blazer',
  PULLOVER: 'Pullover',
  SWEATER_HOODIE: 'Sweater or hoodie',
  COAT: 'Coat',
  EARRINGS: 'Earrings',
  BRACELET: 'Bracelet',
  RING: 'Ring',
  NECKLACE: 'Necklace',
  OTHER_JEWELLERY: 'Other jewellery',
  BAG: 'Bag',
  SCARF: 'Scarf',
  CAP: 'Cap',
  GLOVES: 'Gloves',
  OTHER_ACCESSORY: 'Something else',
};
export const COLOUR_LABELS: Record<ClothingColour, string> = {
  BLACK: 'Black',
  WHITE: 'White',
  GREY: 'Grey',
  NAVY: 'Navy',
  BLUE: 'Blue',
  LIGHT_BLUE: 'Light blue',
  GREEN: 'Green',
  OLIVE: 'Olive',
  RED: 'Red',
  MAROON: 'Maroon',
  PINK: 'Pink',
  YELLOW: 'Yellow',
  ORANGE: 'Orange',
  BROWN: 'Brown',
  BEIGE: 'Beige',
};
export const OCCASION_LABELS: Record<Occasion, string> = {
  COLLEGE_OFFICE: 'College or office',
  CASUAL: 'Casual',
  PARTY: 'Party',
  FORMAL: 'Formal',
  ETHNIC_FESTIVE: 'Ethnic or festive',
  GYM: 'Gym',
};
export const SEASON_LABELS: Record<Season, string> = { SUMMER: 'Summer', MONSOON: 'Monsoon', WINTER: 'Winter', ALL: 'All seasons' };
export const WARMTH_LABELS: Record<Warmth, string> = { LIGHT: 'Light', MEDIUM: 'Medium', WARM: 'Warm' };
export const PATTERN_LABELS: Record<ClothingPattern, string> = { SOLID: 'Plain', STRIPED: 'Striped', CHECKED: 'Checked', PRINTED: 'Printed', EMBELLISHED: 'Embellished' };
export const STYLE_PRIORITY_LABELS: Record<StylePriority, string> = {
  COMFORT: 'Comfortable',
  WARMTH: 'Keep warm',
  KEEP_COOL: 'Keep cool',
  RAIN_PROOF: 'Ready for rain',
  SMART: 'Look smart',
  STAND_OUT: 'Stand out',
};
export const STYLE_ASPECT_LABELS: Record<StyleAspect, string> = { WEATHER: 'Weather', COLOUR: 'Colours', OCCASION: 'Occasion', FRESHNESS: 'Freshness', REQUEST: 'Your request' };
export const WEATHER_LABELS: Record<DayWeather['condition'], string> = { CLEAR: 'Clear', CLOUDY: 'Cloudy', FOG: 'Foggy', RAIN: 'Rain', SNOW: 'Snow', STORM: 'Thunderstorms' };
export const BAG_LABELS: Record<BagSize, string> = { DAYPACK: 'Daypack', BACKPACK: 'Backpack', SUITCASE: 'Suitcase' };
export const DEVICE_TYPE_LABELS: Record<DeviceType, string> = {
  LIGHT: 'Light',
  PLUG: 'Plug',
  FAN: 'Fan',
  AC: 'AC',
  ROBOT_VACUUM: 'Robot vacuum',
  WASHING_MACHINE: 'Washing machine',
};
export const NOTIFICATION_TYPE_LABELS: Record<NotificationType, string> = {
  TASK_REMINDER: 'Task reminders',
  CHORE_DUE: 'Chore due',
  CHORE_MISSED: 'Chore missed',
  EXPIRY_ALERT: 'Expiry alerts',
  LOW_STOCK: 'Running low',
  COOKING_REMINDER: 'Cooking reminders',
  MORNING_BRIEFING: 'Morning briefing',
  HOUSEHOLD: 'Household updates',
};

/** "Repeats daily", "Every Saturday", "Every 3 days", "Monthly on the 5th". */
export function formatRecurrence(r: Recurrence | null | undefined, style: 'task' | 'chore' = 'task'): string {
  if (!r || r.type === 'NONE') return '';
  switch (r.type) {
    case 'DAILY':
      return style === 'task' ? 'Repeats daily' : 'Every day';
    case 'WEEKLY': {
      const days = (r.weekdays ?? []).map((d) => WEEKDAY_LABELS[d]);
      if (days.length === 7) return 'Every day';
      if (days.length === 1) {
        const full = new Intl.DateTimeFormat('en-IN', { weekday: 'long' });
        const idx = ['MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT', 'SUN'].indexOf(r.weekdays?.[0] ?? 'MON');
        // 5 Jan 2026 is a Monday.
        return `Every ${full.format(new Date(Date.UTC(2026, 0, 5 + idx, 12)))}`;
      }
      return `Every ${days.join(', ')}`;
    }
    case 'MONTHLY':
      return r.monthDay ? `Monthly on day ${r.monthDay}` : 'Repeats monthly';
    case 'EVERY_N_DAYS':
      return `Every ${r.intervalDays ?? 2} days`;
    default: {
      const exhaustive: never = r.type;
      return exhaustive;
    }
  }
}

export function initials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return '?';
  if (parts.length === 1) return parts[0].slice(0, 1).toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

export function firstName(name: string): string {
  return name.trim().split(/\s+/)[0] ?? name;
}

/** First name of a UserRef; people who left show as "a former member" (API.md §7.1, DR-03). */
export function refFirstName(ref: UserRef | null | undefined, formerLabel = 'a former member'): string {
  if (!ref || ref.formerMember || !ref.name) return formerLabel;
  return firstName(ref.name);
}

/** Full name of a UserRef, or "Former member". */
export function refName(ref: UserRef | null | undefined): string {
  return ref?.name && !ref.formerMember ? ref.name : 'Former member';
}
