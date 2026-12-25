-- World recipe library, nutrition and per-meal customisation (ADR 0034, FR-COOK-02, FR-COOK-12 to FR-COOK-14).

-- 1. More cuisines, for recipes and for the household's preferred cuisines.
ALTER TABLE recipes DROP CONSTRAINT ck_recipes__cuisine;
ALTER TABLE recipes ADD CONSTRAINT ck_recipes__cuisine CHECK (cuisine IN (
    'INDIAN', 'INDO_CHINESE', 'SOUTH_ASIAN', 'CHINESE', 'JAPANESE', 'KOREAN', 'THAI', 'VIETNAMESE', 'SOUTHEAST_ASIAN',
    'MIDDLE_EASTERN', 'AFRICAN', 'ITALIAN', 'GREEK', 'SPANISH', 'FRENCH', 'BRITISH', 'EASTERN_EUROPEAN', 'CONTINENTAL',
    'AMERICAN', 'MEXICAN', 'LATIN_AMERICAN', 'CARIBBEAN', 'OTHER'));

ALTER TABLE households DROP CONSTRAINT ck_households__preferred_cuisines;
ALTER TABLE households ADD CONSTRAINT ck_households__preferred_cuisines CHECK (preferred_cuisines <@ ARRAY[
    'INDIAN', 'INDO_CHINESE', 'SOUTH_ASIAN', 'CHINESE', 'JAPANESE', 'KOREAN', 'THAI', 'VIETNAMESE', 'SOUTHEAST_ASIAN',
    'MIDDLE_EASTERN', 'AFRICAN', 'ITALIAN', 'GREEK', 'SPANISH', 'FRENCH', 'BRITISH', 'EASTERN_EUROPEAN', 'CONTINENTAL',
    'AMERICAN', 'MEXICAN', 'LATIN_AMERICAN', 'CARIBBEAN', 'OTHER']::text[]);

-- 2. Desserts and sweet drinks take different extras and no chilli.
ALTER TABLE recipes ADD COLUMN is_sweet boolean NOT NULL DEFAULT false;

-- 3. Nutrition per 100 g or 100 ml, or per piece or packet, following canonical_unit. All set or all null
--    (null for a household's own ingredients).
ALTER TABLE ingredients
    ADD COLUMN calories_kcal numeric(7,2),
    ADD COLUMN protein_g     numeric(7,2),
    ADD COLUMN carbs_g       numeric(7,2),
    ADD COLUMN fat_g         numeric(7,2),
    ADD COLUMN fibre_g       numeric(7,2),
    ADD COLUMN iron_mg       numeric(7,2),
    ADD COLUMN calcium_mg    numeric(7,2),
    ADD COLUMN vitamin_c_mg  numeric(7,2),
    ADD CONSTRAINT ck_ingredients__nutrition_together CHECK (
        num_nonnulls(calories_kcal, protein_g, carbs_g, fat_g, fibre_g, iron_mg, calcium_mg, vitamin_c_mg) IN (0, 8)),
    ADD CONSTRAINT ck_ingredients__nutrition_not_negative CHECK (
        least(calories_kcal, protein_g, carbs_g, fat_g, fibre_g, iron_mg, calcium_mg, vitamin_c_mg) >= 0);

-- 4. How a planned meal is cooked: the shopping list and the pantry deduction follow it.
ALTER TABLE meal_plans
    ADD COLUMN spice_level text   NOT NULL DEFAULT 'REGULAR',
    ADD COLUMN extras      text[] NOT NULL DEFAULT '{}',
    ADD CONSTRAINT ck_meal_plans__spice_level CHECK (spice_level IN ('MILD', 'REGULAR', 'HOT', 'EXTRA_HOT')),
    ADD CONSTRAINT ck_meal_plans__extras CHECK (cardinality(extras) <= 6 AND extras <@ ARRAY[
        'PANEER', 'TOFU', 'CHICKPEAS', 'SOYA_CHUNKS', 'EGGS', 'CHICKEN_BREAST', 'PRAWNS',
        'SPINACH', 'BROCCOLI', 'MUSHROOM', 'CAPSICUM', 'CARROT', 'GREEN_PEAS', 'SWEET_CORN', 'ZUCCHINI',
        'GREEK_YOGURT', 'ALMONDS', 'WALNUTS', 'PEANUT_BUTTER', 'BANANA', 'STRAWBERRY', 'APPLE']::text[]);
