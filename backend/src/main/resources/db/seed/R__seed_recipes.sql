-- System recipe library (FR-COOK-02, ADR 0007, ADR 0034): 191 hand-written recipes from around the
-- world, one block per cuisine. Nutrition is not stored here: it is worked out from the ingredients.
-- Runs after R__seed_ingredients (alphabetical order). Recipes are upserted by seed_key; each
-- seeded recipe's ingredient list is replaced as a whole (DATABASE.md §11.4). Never deletes recipes.
-- Every recipe ingredient unit must be convertible to the ingredient's canonical unit
-- (FR-PAN-03); SeedDataIntegrationTest checks this.

CREATE TEMP TABLE seed_recipes (
    seed_key     text PRIMARY KEY,
    name         text NOT NULL,
    description  text NOT NULL,
    cuisine      text NOT NULL,
    diet         text NOT NULL,
    meal_types   text[] NOT NULL,
    prep_minutes smallint NOT NULL,
    difficulty   text NOT NULL,
    servings     smallint NOT NULL,
    steps        text[] NOT NULL
) ON COMMIT DROP;

CREATE TEMP TABLE seed_recipe_ingredients (
    recipe_key     text NOT NULL,
    ingredient_key text NOT NULL,
    quantity       numeric(12,3) NOT NULL,
    unit           text NOT NULL,
    is_essential   boolean NOT NULL,
    PRIMARY KEY (recipe_key, ingredient_key)
) ON COMMIT DROP;

INSERT INTO seed_recipes (seed_key, name, description, cuisine, diet, meal_types, prep_minutes, difficulty, servings, steps) VALUES
-- Indian
('dal_tadka', 'Dal Tadka', 'Everyday yellow lentils finished with a sizzling cumin and garlic tempering.', 'INDIAN', 'VEGETARIAN', '{LUNCH,DINNER}', 35, 'EASY', 4, ARRAY[
    'Rinse the toor dal and pressure-cook it with turmeric, salt and three cups of water for four whistles.',
    'Heat half the ghee, add cumin seeds, then onion, ginger, garlic and green chilli; fry until golden.',
    'Add tomato and red chilli powder and cook until soft.',
    'Pour in the cooked dal, simmer for five minutes and adjust the consistency with hot water.',
    'Heat the remaining ghee, pour it over the dal and garnish with coriander leaves.']),
('jeera_rice', 'Jeera Rice', 'Fluffy basmati rice tempered with cumin seeds and bay leaf.', 'INDIAN', 'VEGAN', '{LUNCH,DINNER}', 25, 'EASY', 3, ARRAY[
    'Rinse the rice and soak it for fifteen minutes, then drain.',
    'Heat oil, add cumin seeds and bay leaf and let them crackle.',
    'Add the rice and stir gently for a minute.',
    'Add water and salt, cover and cook on low heat until the water is absorbed.',
    'Rest for five minutes and fluff with a fork.']),
('paneer_butter_masala', 'Paneer Butter Masala', 'Soft paneer cubes in a rich, mildly sweet tomato and cashew gravy.', 'INDIAN', 'VEGETARIAN', '{LUNCH,DINNER}', 40, 'MEDIUM', 4, ARRAY[
    'Cook tomato, onion and cashews in a little water until soft, cool and blend to a smooth puree.',
    'Melt butter, add ginger garlic paste and fry for a minute.',
    'Add the puree, Kashmiri chilli powder, salt and sugar; simmer for ten minutes.',
    'Stir in cream, garam masala and crushed kasuri methi.',
    'Add paneer cubes and simmer for three minutes.']),
('palak_paneer', 'Palak Paneer', 'Paneer in a smooth, lightly spiced spinach gravy.', 'INDIAN', 'VEGETARIAN', '{LUNCH,DINNER}', 40, 'MEDIUM', 4, ARRAY[
    'Blanch the spinach for two minutes, cool in cold water and blend with green chilli.',
    'Heat oil, add cumin seeds, then onion, ginger and garlic, and fry until golden.',
    'Add tomato and cook until soft.',
    'Add the spinach puree, salt and garam masala and simmer for five minutes.',
    'Add paneer cubes and cream and cook for two more minutes.']),
('chole', 'Chole', 'Punjabi-style chickpeas simmered in a tangy, spiced onion and tomato gravy.', 'INDIAN', 'VEGAN', '{LUNCH,DINNER}', 50, 'MEDIUM', 4, ARRAY[
    'Soak the chickpeas overnight, then pressure-cook with salt until soft.',
    'Heat oil, add cumin seeds, then onion, and fry until deep golden.',
    'Add ginger garlic paste, tomato, turmeric and red chilli powder and cook until the oil separates.',
    'Add the chickpeas with some cooking water and the chole masala; simmer for fifteen minutes.',
    'Mash a few chickpeas to thicken and garnish with coriander leaves.']),
('rajma_chawal', 'Rajma Chawal', 'Comforting kidney bean curry served with steamed rice.', 'INDIAN', 'VEGAN', '{LUNCH,DINNER}', 60, 'MEDIUM', 4, ARRAY[
    'Soak the rajma overnight and pressure-cook with salt until very soft.',
    'Cook the rice separately and keep it warm.',
    'Heat oil, add cumin seeds and onion and fry until golden.',
    'Add ginger garlic paste, tomato, turmeric and red chilli powder and cook until thick.',
    'Add the rajma with its liquid and garam masala, simmer for twenty minutes and serve with rice.']),
('aloo_paratha', 'Aloo Paratha', 'Whole wheat flatbread stuffed with spiced mashed potato.', 'INDIAN', 'VEGETARIAN', '{BREAKFAST,LUNCH}', 40, 'MEDIUM', 4, ARRAY[
    'Knead the wheat flour with water and a pinch of salt into a soft dough and rest it.',
    'Boil, peel and mash the potatoes; mix with green chilli, coriander, amchur, cumin powder, chilli powder and salt.',
    'Roll a small disc of dough, place the filling in the centre, seal and roll out gently.',
    'Cook on a hot griddle with ghee until golden spots appear on both sides.',
    'Serve hot with curd.']),
('kanda_poha', 'Kanda Poha', 'Light flattened rice with onion, peanuts and curry leaves.', 'INDIAN', 'VEGAN', '{BREAKFAST,SNACK}', 20, 'EASY', 3, ARRAY[
    'Rinse the poha in a sieve and let it soften for five minutes.',
    'Heat oil, fry the peanuts until crisp and set aside.',
    'In the same oil add mustard seeds, curry leaves, green chilli, onion and diced potato; cook until the potato is tender.',
    'Add turmeric, salt, sugar and the poha; mix gently and steam covered for two minutes.',
    'Finish with lemon juice, peanuts and coriander leaves.']),
('rava_upma', 'Rava Upma', 'Savoury semolina porridge with vegetables and a South Indian tempering.', 'INDIAN', 'VEGAN', '{BREAKFAST}', 20, 'EASY', 3, ARRAY[
    'Dry roast the semolina until fragrant and set aside.',
    'Heat oil, add mustard seeds, urad dal, curry leaves, ginger and green chilli.',
    'Add onion, carrot and peas and cook for three minutes.',
    'Pour in water with salt and bring to a boil.',
    'Add the semolina slowly while stirring, cover and cook on low heat for two minutes.']),
('masala_dosa', 'Masala Dosa', 'Crisp fermented rice and lentil crepe filled with spiced potato.', 'INDIAN', 'VEGAN', '{BREAKFAST,LUNCH}', 60, 'HARD', 4, ARRAY[
    'Soak rice, urad dal and fenugreek seeds for six hours, grind to a smooth batter and ferment overnight.',
    'Boil and roughly mash the potatoes.',
    'Heat oil, add mustard seeds, curry leaves, green chilli and onion; add turmeric, salt and the potatoes.',
    'Spread a ladle of batter thinly on a hot griddle, drizzle oil and cook until crisp.',
    'Place the potato filling in the centre, fold and serve.']),
('idli_sambar', 'Idli Sambar', 'Steamed rice cakes with a tangy lentil and vegetable stew.', 'INDIAN', 'VEGAN', '{BREAKFAST}', 45, 'MEDIUM', 4, ARRAY[
    'Grind soaked rice and urad dal into a batter and ferment it overnight with salt.',
    'Steam the batter in greased idli moulds for twelve minutes.',
    'Pressure-cook the toor dal with turmeric until soft.',
    'Boil shallots, tomato and drumstick in tamarind water with sambar powder, then add the dal.',
    'Temper mustard seeds, curry leaves and asafoetida in oil and pour over the sambar.']),
('veg_pulao', 'Vegetable Pulao', 'One-pot basmati rice cooked with mixed vegetables and whole spices.', 'INDIAN', 'VEGAN', '{LUNCH,DINNER}', 35, 'EASY', 4, ARRAY[
    'Rinse and soak the rice for twenty minutes.',
    'Heat oil and fry cumin seeds, bay leaf, cinnamon, cloves and cardamom.',
    'Add onion and fry until light golden, then add carrot, beans and peas.',
    'Add the drained rice, water and salt and bring to a boil.',
    'Cover and cook on low heat until the rice is done; rest for five minutes.']),
('chicken_curry', 'Home-style Chicken Curry', 'Bone-in chicken simmered in a spiced onion, tomato and yogurt gravy.', 'INDIAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 50, 'MEDIUM', 4, ARRAY[
    'Marinate the chicken with curd, turmeric, red chilli powder and salt for twenty minutes.',
    'Heat oil and fry the onion until deep brown.',
    'Add ginger garlic paste, tomato and coriander powder and cook until the oil separates.',
    'Add the chicken and cook on high heat for five minutes, then cover and simmer for twenty minutes.',
    'Sprinkle garam masala and coriander leaves.']),
('chicken_biryani', 'Chicken Biryani', 'Layered basmati rice and spiced chicken, slow-cooked with saffron and mint.', 'INDIAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 90, 'HARD', 5, ARRAY[
    'Marinate the chicken with curd, ginger garlic paste, biryani masala, mint and salt for one hour.',
    'Fry the sliced onion in ghee until crisp and brown; keep half aside.',
    'Cook the marinated chicken with tomato and green chilli in the same pot until half done.',
    'Parboil the soaked rice in salted water until seventy percent cooked and drain.',
    'Layer the rice over the chicken, top with fried onion, coriander, mint and saffron milk.',
    'Seal the pot and cook on very low heat for twenty-five minutes.']),
('egg_curry', 'Egg Curry', 'Boiled eggs in a simple spiced onion and tomato gravy.', 'INDIAN', 'EGGETARIAN', '{LUNCH,DINNER}', 35, 'EASY', 3, ARRAY[
    'Hard-boil the eggs, peel them and make shallow slits.',
    'Heat oil and lightly fry the eggs with a pinch of turmeric; set aside.',
    'Fry the onion until golden, add ginger garlic paste and tomato and cook until soft.',
    'Add red chilli powder, coriander powder, salt and a cup of water; simmer for five minutes.',
    'Add the eggs and garam masala, simmer for three minutes and garnish with coriander leaves.']),
('masala_omelette', 'Masala Omelette', 'Quick omelette with onion, tomato and green chilli.', 'INDIAN', 'EGGETARIAN', '{BREAKFAST}', 10, 'EASY', 1, ARRAY[
    'Whisk the eggs with turmeric and salt.',
    'Stir in chopped onion, tomato, green chilli and coriander leaves.',
    'Heat oil in a pan, pour in the mixture and spread evenly.',
    'Cook until set, flip and cook the other side for a minute.',
    'Serve with toasted bread.']),
('aloo_gobi', 'Aloo Gobi', 'Dry stir-fry of cauliflower and potato with turmeric and cumin.', 'INDIAN', 'VEGAN', '{LUNCH,DINNER}', 35, 'EASY', 4, ARRAY[
    'Cut the cauliflower into florets and the potatoes into cubes.',
    'Heat oil, add cumin seeds, ginger and green chilli.',
    'Add onion and fry until soft, then add tomato, turmeric and coriander powder.',
    'Add the vegetables and salt, cover and cook on low heat until tender, stirring occasionally.',
    'Finish with garam masala.']),
('bhindi_masala', 'Bhindi Masala', 'Okra cooked until crisp-edged with onion and dry spices.', 'INDIAN', 'VEGAN', '{LUNCH,DINNER}', 30, 'EASY', 3, ARRAY[
    'Wash and dry the okra completely, then slice it.',
    'Heat oil, add cumin seeds and fry the okra on medium heat until it stops being sticky.',
    'Add onion and cook until soft, then add tomato.',
    'Add turmeric, red chilli powder, coriander powder, amchur and salt.',
    'Cook uncovered for five minutes and serve.']),
('baingan_bharta', 'Baingan Bharta', 'Smoky roasted brinjal mashed with onion, tomato and garlic.', 'INDIAN', 'VEGAN', '{LUNCH,DINNER}', 40, 'MEDIUM', 3, ARRAY[
    'Roast the brinjal directly over a flame until the skin chars and the inside is soft.',
    'Cool, peel and mash the flesh.',
    'Heat mustard oil, add garlic, ginger, green chilli and onion and fry until golden.',
    'Add tomato, red chilli powder and salt and cook until soft.',
    'Add the mashed brinjal, cook for five minutes and garnish with coriander leaves.']),
('pav_bhaji', 'Pav Bhaji', 'Mumbai street-style buttery mashed vegetable curry with soft bread rolls.', 'INDIAN', 'VEGETARIAN', '{DINNER,SNACK}', 45, 'MEDIUM', 4, ARRAY[
    'Boil the potatoes, cauliflower and peas until soft and mash them.',
    'Melt butter, fry onion and capsicum, then add tomato and cook until mushy.',
    'Add pav bhaji masala and salt, then the mashed vegetables and a little water.',
    'Simmer and mash for ten minutes until thick; finish with lemon juice and coriander leaves.',
    'Toast the pav in butter on a griddle and serve with the bhaji.']),
('moong_dal_khichdi', 'Moong Dal Khichdi', 'Soft one-pot rice and lentils, gentle and comforting.', 'INDIAN', 'VEGETARIAN', '{LUNCH,DINNER}', 30, 'EASY', 3, ARRAY[
    'Rinse the rice and moong dal together.',
    'Heat ghee in a pressure cooker, add cumin seeds, asafoetida and ginger.',
    'Add the rice and dal, turmeric, salt and water.',
    'Pressure-cook for four whistles and let the pressure release naturally.',
    'Stir well and add hot water if it is too thick.']),
('matar_paneer', 'Matar Paneer', 'Paneer and green peas in a homestyle tomato gravy.', 'INDIAN', 'VEGETARIAN', '{LUNCH,DINNER}', 40, 'MEDIUM', 4, ARRAY[
    'Blend onion and tomato separately into purees.',
    'Heat oil, fry the onion puree until golden, then add ginger garlic paste.',
    'Add the tomato puree, turmeric, red chilli powder and coriander powder and cook until thick.',
    'Add peas, salt and a cup of water and simmer until the peas are tender.',
    'Add paneer, cream and garam masala and simmer for three minutes.']),
('lemon_rice', 'Lemon Rice', 'Tangy South Indian rice with peanuts and curry leaves.', 'INDIAN', 'VEGAN', '{LUNCH}', 25, 'EASY', 3, ARRAY[
    'Cook the rice and spread it out to cool.',
    'Heat oil, fry the peanuts, then add mustard seeds, chana dal, urad dal, curry leaves and green chilli.',
    'Add turmeric and salt and turn off the heat.',
    'Mix the tempering into the rice with the lemon juice.']),
('curd_rice', 'Curd Rice', 'Cooling rice mixed with curd and a light mustard tempering.', 'INDIAN', 'VEGETARIAN', '{LUNCH}', 15, 'EASY', 2, ARRAY[
    'Cook the rice until very soft and mash it lightly.',
    'Cool, then mix in the curd, milk and salt.',
    'Heat oil, add mustard seeds, curry leaves, ginger and green chilli.',
    'Pour the tempering over the rice and mix.']),
('besan_chilla', 'Besan Chilla', 'Savoury gram flour pancakes with onion and tomato.', 'INDIAN', 'VEGAN', '{BREAKFAST}', 20, 'EASY', 2, ARRAY[
    'Whisk the gram flour with water, turmeric, carom seeds and salt into a smooth batter.',
    'Stir in onion, tomato, green chilli and coriander leaves.',
    'Spread a ladle of batter on a hot oiled pan.',
    'Cook until golden on both sides.']),
('suji_halwa', 'Suji Halwa', 'Quick semolina pudding with ghee, cardamom and nuts.', 'INDIAN', 'VEGETARIAN', '{SNACK}', 20, 'EASY', 4, ARRAY[
    'Boil the water with sugar and cardamom until the sugar dissolves.',
    'Roast the semolina in ghee on low heat until golden and fragrant.',
    'Carefully pour the hot syrup into the semolina while stirring.',
    'Cook until it leaves the sides of the pan and stir in cashews and raisins.']),
('rice_kheer', 'Rice Kheer', 'Slow-simmered rice and milk pudding with cardamom and saffron.', 'INDIAN', 'VEGETARIAN', '{SNACK}', 45, 'EASY', 4, ARRAY[
    'Rinse the rice and soak it for twenty minutes.',
    'Bring the milk to a boil, add the rice and simmer on low heat, stirring often.',
    'When the rice is soft and the milk has thickened, add sugar.',
    'Stir in cardamom, saffron, almonds and cashews and simmer for five minutes.',
    'Serve warm or chilled.']),
('masala_chai', 'Masala Chai', 'Milky spiced tea with ginger and cardamom.', 'INDIAN', 'VEGETARIAN', '{BREAKFAST,SNACK}', 10, 'EASY', 2, ARRAY[
    'Boil the water with crushed ginger and cardamom.',
    'Add the tea leaves and simmer for two minutes.',
    'Add milk and sugar and bring to a boil twice.',
    'Strain and serve hot.']),
('jeera_aloo', 'Jeera Aloo', 'Boiled potatoes tossed with cumin and dry spices.', 'INDIAN', 'VEGAN', '{LUNCH,DINNER,SNACK}', 25, 'EASY', 3, ARRAY[
    'Boil, peel and cube the potatoes.',
    'Heat oil, add cumin seeds and green chilli.',
    'Add turmeric, red chilli powder and the potatoes.',
    'Add amchur and salt and toss until lightly crisp.',
    'Garnish with coriander leaves.']),
('mutton_rogan_josh', 'Mutton Rogan Josh', 'Kashmiri-style slow-cooked mutton in a red, aromatic gravy.', 'INDIAN', 'NON_VEGETARIAN', '{DINNER}', 90, 'HARD', 4, ARRAY[
    'Heat mustard oil until it smokes lightly, then cool slightly and add bay leaf, cloves and cardamom.',
    'Add the mutton and sear on high heat until browned.',
    'Add onion, ginger and garlic and cook for five minutes.',
    'Mix Kashmiri chilli powder and fennel powder into the whisked curd and add to the pot.',
    'Cover and cook on low heat until the mutton is tender, about one hour.',
    'Finish with garam masala.']),
('fish_curry', 'Coconut Fish Curry', 'Coastal fish curry with coconut milk and tamarind.', 'INDIAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 40, 'MEDIUM', 4, ARRAY[
    'Rub the fish with turmeric and salt and set aside.',
    'Heat coconut oil, add curry leaves and onion and fry until soft.',
    'Add ginger garlic paste, tomato, red chilli powder and coriander powder and cook until soft.',
    'Add tamarind water and simmer for five minutes.',
    'Add coconut milk and the fish and simmer gently for eight minutes without stirring.']),
('butter_chicken', 'Butter Chicken', 'Grilled chicken pieces in a creamy, buttery tomato gravy.', 'INDIAN', 'NON_VEGETARIAN', '{DINNER}', 60, 'MEDIUM', 4, ARRAY[
    'Marinate the chicken with curd, ginger garlic paste, chilli powder and salt for thirty minutes.',
    'Sear or grill the chicken until lightly charred.',
    'Cook tomato and cashews until soft and blend to a smooth puree.',
    'Melt butter, add the puree, Kashmiri chilli powder and honey and simmer for ten minutes.',
    'Add the chicken, cream, garam masala and kasuri methi and simmer for five minutes.']),
('dal_makhani', 'Dal Makhani', 'Creamy black lentils and kidney beans, slow-cooked with butter.', 'INDIAN', 'VEGETARIAN', '{DINNER}', 75, 'HARD', 4, ARRAY[
    'Soak the whole urad and rajma overnight and pressure-cook with salt until very soft.',
    'Melt butter, add ginger garlic paste and tomato and cook until thick.',
    'Add red chilli powder and the cooked lentils with their water.',
    'Simmer on low heat for thirty minutes, mashing lightly and stirring often.',
    'Stir in cream, garam masala and kasuri methi.']),
('sabudana_khichdi', 'Sabudana Khichdi', 'Soft tapioca pearls with peanuts and potato, popular for fasting days.', 'INDIAN', 'VEGETARIAN', '{BREAKFAST,SNACK}', 25, 'EASY', 2, ARRAY[
    'Soak the sabudana overnight in just enough water to cover it; drain well.',
    'Roast the peanuts and crush them coarsely.',
    'Heat ghee, add cumin seeds, green chilli and diced boiled potato.',
    'Add the sabudana, peanuts, salt and sugar and cook until the pearls turn translucent.',
    'Finish with lemon juice and coriander leaves.']),
('methi_thepla', 'Methi Thepla', 'Soft Gujarati flatbread with fenugreek leaves, good for travel.', 'INDIAN', 'VEGETARIAN', '{BREAKFAST,SNACK}', 35, 'MEDIUM', 4, ARRAY[
    'Mix wheat flour, gram flour, chopped fenugreek leaves, turmeric, chilli powder, carom seeds and salt.',
    'Add curd and a little oil and knead into a soft dough.',
    'Roll out thin rounds.',
    'Cook on a hot griddle with a little oil until golden on both sides.']),
('egg_bhurji', 'Egg Bhurji', 'Spiced Indian scrambled eggs served with pav.', 'INDIAN', 'EGGETARIAN', '{BREAKFAST,DINNER}', 15, 'EASY', 2, ARRAY[
    'Melt butter and fry onion and green chilli until soft.',
    'Add tomato, turmeric, red chilli powder and pav bhaji masala and cook for two minutes.',
    'Break in the eggs with salt and scramble on medium heat.',
    'Garnish with coriander leaves and serve with toasted pav.']),
('tomato_rasam', 'Tomato Rasam', 'Thin, peppery tomato and tamarind soup from South India.', 'INDIAN', 'VEGAN', '{LUNCH}', 25, 'EASY', 3, ARRAY[
    'Cook the toor dal until soft and mash it.',
    'Boil tomato and crushed garlic in tamarind water with rasam powder and salt.',
    'Add the dal and water and bring to a gentle froth; do not boil hard.',
    'Temper mustard seeds, cumin seeds, curry leaves and asafoetida in oil and pour over.',
    'Garnish with coriander leaves.']),
('veg_korma', 'Vegetable Korma', 'Mixed vegetables in a mild, creamy cashew and yogurt sauce.', 'INDIAN', 'VEGETARIAN', '{DINNER}', 45, 'MEDIUM', 4, ARRAY[
    'Soak the cashews in hot water and blend with the curd into a smooth paste.',
    'Heat oil, fry the onion until golden and add ginger garlic paste.',
    'Add the vegetables, coriander powder and salt and cook for five minutes.',
    'Add water, cover and cook until the vegetables are tender.',
    'Stir in the cashew paste and garam masala and simmer for five minutes.']),
('tandoori_chicken', 'Tandoori Chicken', 'Yogurt-marinated chicken roasted until smoky and charred.', 'INDIAN', 'NON_VEGETARIAN', '{DINNER,SNACK}', 60, 'MEDIUM', 4, ARRAY[
    'Make deep cuts in the chicken pieces and rub them with lemon juice and salt.',
    'Mix curd, tandoori masala, Kashmiri chilli powder, ginger garlic paste and mustard oil.',
    'Coat the chicken and marinate for at least two hours.',
    'Roast in a very hot oven or grill, turning once, until cooked through and charred.',
    'Serve with sliced onion and lemon wedges.']),
-- Indo-Chinese
('veg_hakka_noodles', 'Veg Hakka Noodles', 'Stir-fried noodles with crunchy vegetables and soy sauce.', 'INDO_CHINESE', 'VEGAN', '{DINNER}', 25, 'EASY', 3, ARRAY[
    'Boil the noodles until just cooked, drain and toss with a little oil.',
    'Heat oil on high heat and fry the garlic.',
    'Add cabbage, carrot and capsicum and stir-fry for two minutes.',
    'Add the noodles, soy sauce, vinegar, green chilli sauce, pepper and salt and toss well.',
    'Finish with spring onion.']),
('veg_fried_rice', 'Veg Fried Rice', 'Wok-tossed rice with vegetables and soy sauce.', 'INDO_CHINESE', 'VEGAN', '{LUNCH,DINNER}', 25, 'EASY', 3, ARRAY[
    'Cook the rice a few hours ahead and cool it completely.',
    'Heat oil on high heat and fry the garlic.',
    'Add carrot, beans and cabbage and stir-fry for two minutes.',
    'Add the rice, soy sauce, vinegar, pepper and salt and toss on high heat.',
    'Finish with spring onion.']),
('chilli_paneer', 'Chilli Paneer', 'Crisp paneer tossed with peppers in a spicy, tangy sauce.', 'INDO_CHINESE', 'VEGETARIAN', '{DINNER,SNACK}', 30, 'MEDIUM', 3, ARRAY[
    'Coat the paneer cubes in a batter of cornflour, flour, salt and water and shallow-fry until crisp.',
    'Heat a little oil and fry garlic, ginger and green chilli.',
    'Add onion and capsicum and stir-fry on high heat for two minutes.',
    'Add soy sauce, red chilli sauce, ketchup and vinegar.',
    'Toss in the paneer and finish with spring onion.']),
('gobi_manchurian', 'Gobi Manchurian', 'Fried cauliflower florets in a garlicky Manchurian sauce.', 'INDO_CHINESE', 'VEGAN', '{DINNER,SNACK}', 40, 'MEDIUM', 3, ARRAY[
    'Blanch the cauliflower florets for two minutes and drain.',
    'Coat them in a batter of cornflour, flour, salt and water and deep-fry until crisp.',
    'Heat a little oil and fry garlic, ginger and green chilli.',
    'Add soy sauce, ketchup, red chilli sauce, vinegar and a splash of water.',
    'Toss in the fried florets and spring onion and serve immediately.']),
('chicken_fried_rice', 'Chicken Fried Rice', 'Fried rice with chicken, egg and spring onion.', 'INDO_CHINESE', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 30, 'EASY', 3, ARRAY[
    'Cook the rice ahead and cool it completely.',
    'Stir-fry thin chicken strips in hot oil until cooked and set aside.',
    'Scramble the eggs in the same pan and set aside.',
    'Fry garlic and carrot, then add the rice, soy sauce, pepper and salt.',
    'Return the chicken and egg, toss well and finish with spring onion.']),
('schezwan_noodles', 'Schezwan Noodles', 'Fiery noodles tossed in Schezwan sauce with vegetables.', 'INDO_CHINESE', 'VEGAN', '{DINNER}', 25, 'EASY', 3, ARRAY[
    'Boil the noodles until just cooked and drain.',
    'Heat oil and fry the garlic.',
    'Add cabbage, capsicum and carrot and stir-fry for two minutes.',
    'Add Schezwan sauce, soy sauce, vinegar and salt.',
    'Toss in the noodles and spring onion.']),
('hot_and_sour_soup', 'Hot and Sour Soup', 'Thick, peppery soup with vegetables, soy and vinegar.', 'INDO_CHINESE', 'VEGAN', '{DINNER,SNACK}', 25, 'EASY', 3, ARRAY[
    'Heat oil and fry garlic and ginger.',
    'Add finely chopped cabbage, carrot, beans and mushroom and stir-fry for a minute.',
    'Add water, soy sauce, red chilli sauce, pepper and salt and bring to a boil.',
    'Thicken with cornflour mixed in cold water.',
    'Stir in the vinegar and spring onion just before serving.']),
-- Italian
('penne_arrabbiata', 'Penne Arrabbiata', 'Penne in a spicy garlic and tomato sauce.', 'ITALIAN', 'VEGAN', '{LUNCH,DINNER}', 25, 'EASY', 2, ARRAY[
    'Cook the penne in well-salted boiling water until al dente.',
    'Warm the olive oil with sliced garlic and chilli flakes without browning the garlic.',
    'Add the pasta sauce and simmer for five minutes.',
    'Toss in the penne with a splash of pasta water and finish with torn basil.']),
('white_sauce_pasta', 'White Sauce Pasta', 'Macaroni in a creamy bechamel sauce with corn and peppers.', 'ITALIAN', 'VEGETARIAN', '{LUNCH,DINNER}', 30, 'EASY', 2, ARRAY[
    'Boil the macaroni until al dente and drain.',
    'Melt butter, stir in the flour and cook for a minute.',
    'Whisk in the milk gradually and cook until smooth and thick.',
    'Add cheese, corn, capsicum, mixed herbs, pepper and salt.',
    'Fold in the pasta and serve hot.']),
('margherita_pizza', 'Margherita Pizza', 'Classic pizza with tomato sauce, mozzarella and basil.', 'ITALIAN', 'VEGETARIAN', '{DINNER}', 30, 'MEDIUM', 2, ARRAY[
    'Preheat the oven to its highest setting.',
    'Spread pizza sauce over the base.',
    'Top with sliced tomato and torn mozzarella.',
    'Bake for ten to twelve minutes until the cheese bubbles.',
    'Finish with basil leaves, oregano and a drizzle of olive oil.']),
('mushroom_risotto', 'Mushroom Risotto', 'Creamy arborio rice with sauteed mushrooms and parmesan.', 'ITALIAN', 'VEGETARIAN', '{DINNER}', 45, 'MEDIUM', 3, ARRAY[
    'Saute the mushrooms in olive oil until golden and set aside.',
    'Soften the onion and garlic in butter, add the rice and stir for two minutes.',
    'Add hot water one ladle at a time, stirring until each addition is absorbed.',
    'After about twenty minutes, when the rice is creamy and just tender, fold in the mushrooms.',
    'Stir in parmesan, pepper and salt and rest for two minutes.']),
('spaghetti_aglio_olio', 'Spaghetti Aglio e Olio', 'Spaghetti tossed with garlic, olive oil and chilli.', 'ITALIAN', 'VEGAN', '{DINNER}', 20, 'EASY', 2, ARRAY[
    'Cook the spaghetti in well-salted boiling water until al dente.',
    'Gently cook sliced garlic in olive oil until pale golden.',
    'Add chilli flakes and a ladle of pasta water.',
    'Toss in the spaghetti until glossy and finish with parsley.']),
('pesto_pasta', 'Pesto Pasta', 'Fusilli tossed with basil pesto and cherry tomatoes.', 'ITALIAN', 'VEGETARIAN', '{LUNCH,DINNER}', 20, 'EASY', 2, ARRAY[
    'Cook the fusilli until al dente and keep some pasta water.',
    'Warm the halved cherry tomatoes in olive oil for two minutes.',
    'Off the heat, toss the pasta with pesto and a splash of pasta water.',
    'Add the tomatoes and top with parmesan.']),
('vegetable_lasagne', 'Vegetable Lasagne', 'Layers of pasta, vegetables, tomato sauce, bechamel and cheese.', 'ITALIAN', 'VEGETARIAN', '{DINNER}', 75, 'HARD', 4, ARRAY[
    'Saute the zucchini, mushroom and spinach and mix with the pasta sauce and oregano.',
    'Make a bechamel with butter, flour and milk, seasoned with salt.',
    'Layer lasagne sheets, vegetable sauce, bechamel and mozzarella; repeat three times.',
    'Top with mozzarella and parmesan.',
    'Bake covered for twenty-five minutes, then uncovered until golden; rest ten minutes.']),
-- Mexican
('veg_tacos', 'Bean Tacos', 'Crunchy taco shells with refried beans, salad and cheese.', 'MEXICAN', 'VEGETARIAN', '{DINNER,SNACK}', 30, 'EASY', 3, ARRAY[
    'Fry the onion in oil, add the refried beans and taco seasoning and heat through.',
    'Warm the taco shells in the oven for five minutes.',
    'Fill each shell with beans.',
    'Top with lettuce, tomato, grated cheese and sour cream.']),
('burrito_bowl', 'Burrito Bowl', 'Rice bowl with beans, corn, salsa and avocado.', 'MEXICAN', 'VEGETARIAN', '{LUNCH,DINNER}', 40, 'MEDIUM', 2, ARRAY[
    'Soak the black beans overnight and cook until soft, then season with cumin and salt.',
    'Cook the rice and stir in lemon juice and coriander leaves.',
    'Char the corn in a dry pan.',
    'Chop tomato and onion and slice the avocado.',
    'Assemble the bowls with rice, beans, corn, vegetables, salsa and sour cream.']),
('chicken_quesadilla', 'Chicken Quesadilla', 'Toasted tortillas filled with spiced chicken and melted cheese.', 'MEXICAN', 'NON_VEGETARIAN', '{LUNCH,DINNER,SNACK}', 25, 'EASY', 2, ARRAY[
    'Cook thin chicken strips with taco seasoning, onion and capsicum until done.',
    'Spread the filling and cheese over half of each tortilla and fold.',
    'Toast in a buttered pan until golden and the cheese melts.',
    'Cut into wedges and serve with salsa.']),
('guacamole_nachos', 'Guacamole with Nachos', 'Fresh avocado dip served with tortilla chips.', 'MEXICAN', 'VEGAN', '{SNACK}', 15, 'EASY', 2, ARRAY[
    'Mash the avocados with lemon juice and salt.',
    'Fold in finely chopped onion, tomato, jalapeno and coriander leaves.',
    'Serve immediately with nachos.']),
('mexican_rice', 'Mexican Rice', 'Tomato rice with peppers, corn and smoky spices.', 'MEXICAN', 'VEGAN', '{LUNCH,DINNER}', 35, 'EASY', 3, ARRAY[
    'Rinse the rice and fry it in oil until lightly toasted.',
    'Add onion, garlic and capsicum and cook for two minutes.',
    'Add tomato puree, cumin powder, paprika, salt and water.',
    'Add the corn, cover and simmer until the rice is cooked.',
    'Rest for five minutes and fluff.']),
-- Continental
('veg_cheese_sandwich', 'Vegetable Cheese Sandwich', 'Layered sandwich with cucumber, tomato, potato and cheese.', 'CONTINENTAL', 'VEGETARIAN', '{BREAKFAST,SNACK}', 15, 'EASY', 2, ARRAY[
    'Butter the bread slices.',
    'Layer sliced boiled potato, cucumber, tomato and onion.',
    'Season with pepper and salt and add grated cheese.',
    'Close the sandwiches and toast or grill until golden.']),
('french_toast', 'French Toast', 'Bread soaked in sweet egg custard and pan-fried in butter.', 'CONTINENTAL', 'EGGETARIAN', '{BREAKFAST}', 15, 'EASY', 2, ARRAY[
    'Whisk the eggs with milk, sugar and cinnamon.',
    'Dip each bread slice in the mixture.',
    'Cook in butter on medium heat until golden on both sides.',
    'Drizzle with honey and serve.']),
('pancakes', 'Fluffy Pancakes', 'Soft breakfast pancakes served with honey.', 'CONTINENTAL', 'EGGETARIAN', '{BREAKFAST,SNACK}', 25, 'EASY', 3, ARRAY[
    'Mix flour, sugar, baking powder and salt.',
    'Whisk in milk, egg and melted butter until just combined.',
    'Pour small ladles onto a hot buttered pan.',
    'Flip when bubbles appear and cook until golden.',
    'Serve with honey.']),
('tomato_soup', 'Cream of Tomato Soup', 'Smooth tomato soup finished with butter and cream.', 'CONTINENTAL', 'VEGETARIAN', '{LUNCH,DINNER}', 30, 'EASY', 3, ARRAY[
    'Melt butter and soften the onion and garlic.',
    'Add chopped tomato and water and simmer for fifteen minutes.',
    'Blend until smooth and strain.',
    'Season with sugar, pepper and salt and simmer for two minutes.',
    'Finish with cream and basil.']),
('grilled_chicken_salad', 'Grilled Chicken Salad', 'Herby grilled chicken over crisp greens with a honey lemon dressing.', 'CONTINENTAL', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 30, 'EASY', 2, ARRAY[
    'Season the chicken breast with mixed herbs, pepper, salt and a little olive oil.',
    'Grill for six minutes per side until cooked through and rest it.',
    'Whisk olive oil, lemon juice, honey, pepper and salt into a dressing.',
    'Toss lettuce, cucumber and cherry tomatoes with the dressing.',
    'Slice the chicken and place on top.']),
('overnight_oats', 'Overnight Oats', 'No-cook oats soaked overnight with milk, curd and banana.', 'CONTINENTAL', 'VEGETARIAN', '{BREAKFAST}', 10, 'EASY', 1, ARRAY[
    'Mix the oats with milk, curd and honey in a jar.',
    'Cover and refrigerate overnight.',
    'Top with sliced banana and chopped almonds in the morning.']),

-- Chinese
('kung_pao_chicken', 'Kung Pao Chicken', 'Sichuan stir-fry of chicken, peanuts and dried chillies in a glossy sweet-sour sauce.', 'CHINESE', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 30, 'MEDIUM', 3, ARRAY[
    'Dice the chicken and toss with half the soy sauce and half the cornflour.',
    'Mix the remaining soy sauce and cornflour with vinegar, sugar and four tablespoons of water.',
    'Heat the oil and fry the dried chillies for twenty seconds, then stir-fry the chicken until golden.',
    'Add garlic, ginger and capsicum and toss for two minutes on high heat.',
    'Pour in the sauce, boil until glossy and fold in the peanuts and spring onion.']),
('mapo_tofu', 'Mapo Tofu', 'Silky tofu in a fiery, savoury chilli and garlic sauce.', 'CHINESE', 'VEGAN', '{LUNCH,DINNER}', 25, 'EASY', 3, ARRAY[
    'Cut the tofu into cubes, simmer in salted water for three minutes and drain.',
    'Fry finely chopped mushrooms in oil until brown and dry.',
    'Add garlic, ginger, chilli paste and chilli powder and cook until the oil turns red.',
    'Pour in the stock and soy sauce, slide in the tofu and simmer for five minutes.',
    'Thicken with cornflour mixed in water and finish with sesame oil, pepper and spring onion.']),
('egg_drop_soup', 'Egg Drop Soup', 'Clear, peppery broth with soft ribbons of egg.', 'CHINESE', 'EGGETARIAN', '{LUNCH,DINNER,SNACK}', 15, 'EASY', 2, ARRAY[
    'Bring the stock to a boil with ginger, sweet corn, soy sauce and salt.',
    'Stir in cornflour mixed with cold water and simmer until lightly thick.',
    'Turn the heat low and stir the soup in one direction.',
    'Pour in the beaten eggs in a thin stream so they set in ribbons.',
    'Season with white pepper and sesame oil and top with spring onion.']),
('vegetable_spring_rolls', 'Vegetable Spring Rolls', 'Crisp golden rolls packed with cabbage, carrot and noodles.', 'CHINESE', 'VEGAN', '{SNACK}', 40, 'MEDIUM', 4, ARRAY[
    'Soak the noodles in hot water until soft, drain and snip into short pieces.',
    'Stir-fry garlic and the shredded vegetables on high heat for two minutes, keeping them crunchy.',
    'Add noodles, soy sauce and pepper, then cool the filling completely.',
    'Fill and roll the wrappers tightly, sealing the edges with cornflour paste.',
    'Fry in batches until golden and serve with chilli sauce.']),
('chicken_chow_mein', 'Chicken Chow Mein', 'Wok-fried noodles with chicken, cabbage and bean sprouts.', 'CHINESE', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 25, 'EASY', 3, ARRAY[
    'Boil the noodles until just tender, rinse in cold water and toss with sesame oil.',
    'Stir-fry thin strips of chicken in hot oil until cooked, then set aside.',
    'Fry garlic, cabbage and carrot for two minutes on high heat.',
    'Add the noodles, chicken, soy sauce and oyster sauce and toss until coated.',
    'Fold in the bean sprouts and spring onion and serve at once.']),
('sweet_and_sour_chicken', 'Sweet and Sour Chicken', 'Crispy chicken with peppers and pineapple in a tangy red sauce.', 'CHINESE', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 40, 'MEDIUM', 4, ARRAY[
    'Coat bite-size chicken in beaten egg and then cornflour.',
    'Shallow fry in batches until crisp and drain on paper.',
    'Whisk ketchup, vinegar, sugar, soy sauce and half a cup of water.',
    'Stir-fry garlic, onion and peppers for two minutes, then add the pineapple and sauce.',
    'Boil until sticky, return the chicken and toss to coat.']),
('steamed_fish_ginger', 'Steamed Fish with Ginger', 'Delicate steamed fish under sizzling ginger, spring onion and soy.', 'CHINESE', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 20, 'EASY', 2, ARRAY[
    'Lay the fish on a plate with half the ginger and season with white pepper.',
    'Steam over boiling water for eight to ten minutes until it flakes.',
    'Pour away the liquid and top with shredded ginger, spring onion and coriander.',
    'Warm the soy sauce with the sugar and a little water and pour it around the fish.',
    'Heat both oils until smoking and pour over the herbs so they sizzle.']),
('tomato_egg_stir_fry', 'Tomato Egg Stir-fry', 'Soft scrambled eggs in a sweet and savoury tomato sauce.', 'CHINESE', 'EGGETARIAN', '{BREAKFAST,LUNCH,DINNER}', 15, 'EASY', 2, ARRAY[
    'Cook the rice and keep it warm.',
    'Beat the eggs with salt and scramble in hot oil until just set, then remove.',
    'Fry garlic and tomato wedges with sugar until the tomatoes collapse.',
    'Add soy sauce and cornflour mixed with a little water and simmer until glossy.',
    'Fold the eggs and spring onion through and serve over the rice.']),
-- Japanese
('chicken_teriyaki', 'Chicken Teriyaki', 'Pan-seared chicken lacquered with a sweet soy glaze.', 'JAPANESE', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 25, 'EASY', 3, ARRAY[
    'Cook the rice, and steam the broccoli until bright green.',
    'Mix soy sauce, honey, vinegar, grated ginger, garlic and cornflour.',
    'Sear the chicken in oil until golden and cooked through, then slice.',
    'Pour in the sauce and let it bubble until it coats the chicken.',
    'Serve over rice with broccoli, sesame seeds and spring onion.']),
('miso_soup', 'Miso Soup', 'Light fermented soybean broth with tofu and seaweed.', 'JAPANESE', 'VEGAN', '{BREAKFAST,LUNCH,DINNER,SNACK}', 15, 'EASY', 3, ARRAY[
    'Simmer the sliced mushrooms and ginger in the stock for five minutes.',
    'Add small cubes of tofu and warm gently for two minutes.',
    'Take the pot off the heat and dissolve the miso in a ladle of hot broth.',
    'Stir the miso back into the soup without letting it boil.',
    'Top with torn nori and spring onion.']),
('vegetable_sushi_rolls', 'Vegetable Sushi Rolls', 'Maki rolls with vinegared rice, cucumber, carrot and avocado.', 'JAPANESE', 'VEGAN', '{LUNCH,SNACK}', 50, 'HARD', 3, ARRAY[
    'Rinse the rice until the water runs clear, cook it and rest for ten minutes.',
    'Fold in warm vinegar mixed with sugar and salt, then fan until cool.',
    'Spread rice over a nori sheet, leaving a strip clear at the top.',
    'Lay cucumber, carrot and avocado along the edge and roll up firmly.',
    'Slice with a wet knife and serve with soy sauce, ginger and sesame seeds.']),
('chicken_katsu_curry', 'Chicken Katsu Curry', 'Crunchy crumbed chicken over rice with a mild, velvety curry sauce.', 'JAPANESE', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 50, 'MEDIUM', 4, ARRAY[
    'Soften onion, carrot and potato in a little oil with garlic and ginger.',
    'Stir in curry powder and two spoons of flour, then add stock, honey and soy sauce.',
    'Simmer for twenty minutes and mash or blend until silky.',
    'Coat flattened chicken in flour, egg and breadcrumbs and shallow fry until golden.',
    'Slice the chicken and serve on rice with the curry sauce.']),
('okonomiyaki', 'Okonomiyaki', 'Savoury cabbage pancake with mayonnaise and a sticky brown sauce.', 'JAPANESE', 'EGGETARIAN', '{LUNCH,DINNER,SNACK}', 30, 'MEDIUM', 2, ARRAY[
    'Whisk flour, water and eggs into a smooth batter.',
    'Fold in the finely shredded cabbage and spring onion.',
    'Cook thick pancakes in oil for five minutes on each side until crisp.',
    'Stir ketchup, soy sauce and honey into a sauce and brush it over.',
    'Zigzag with mayonnaise and scatter with shredded nori.']),
('oyakodon', 'Oyakodon', 'Chicken and egg simmered in sweet soy broth over a bowl of rice.', 'JAPANESE', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 25, 'EASY', 2, ARRAY[
    'Cook the rice and keep it hot.',
    'Simmer sliced onion in stock, soy sauce and sugar until soft.',
    'Add small pieces of chicken and cook for five minutes.',
    'Pour the lightly beaten eggs over, cover and cook until barely set.',
    'Slide everything over the rice and top with spring onion and nori.']),
('vegetable_tempura', 'Vegetable Tempura', 'Seasonal vegetables in an airy, lacy batter with a soy dipping sauce.', 'JAPANESE', 'EGGETARIAN', '{DINNER,SNACK}', 35, 'MEDIUM', 3, ARRAY[
    'Slice the vegetables thinly and pat them completely dry.',
    'Stir flour, cornflour, egg and ice-cold soda water briefly, leaving lumps.',
    'Dip the vegetables and fry a few at a time in hot oil until pale and crisp.',
    'Drain on a rack so they stay crunchy.',
    'Serve with soy sauce mixed with grated radish and ginger.']),
-- Korean
('bibimbap', 'Bibimbap', 'Rice bowl with seasoned vegetables, a fried egg and spicy gochujang.', 'KOREAN', 'EGGETARIAN', '{LUNCH,DINNER}', 40, 'MEDIUM', 2, ARRAY[
    'Cook the rice and keep it hot.',
    'Blanch the spinach and bean sprouts, then dress with sesame oil, garlic and salt.',
    'Stir-fry the carrot and mushrooms separately with a little soy sauce.',
    'Fry the eggs sunny side up.',
    'Arrange everything over the rice and serve with gochujang mixed with sugar and sesame oil.']),
('kimchi_fried_rice', 'Kimchi Fried Rice', 'Tangy, spicy rice with crisp edges and a runny egg on top.', 'KOREAN', 'EGGETARIAN', '{BREAKFAST,LUNCH,DINNER}', 20, 'EASY', 2, ARRAY[
    'Cook the rice ahead and let it cool, or use leftovers.',
    'Fry chopped vegetarian kimchi and garlic in oil until the edges caramelise.',
    'Stir in gochujang and soy sauce, then add the rice and press it into the pan.',
    'Leave undisturbed for two minutes so the bottom turns crisp.',
    'Top with sesame oil, fried eggs, spring onion and nori.']),
('japchae', 'Japchae', 'Glossy sweet potato noodles tossed with colourful vegetables.', 'KOREAN', 'VEGAN', '{LUNCH,DINNER,SNACK}', 35, 'MEDIUM', 3, ARRAY[
    'Boil the noodles until chewy, rinse and cut into shorter lengths.',
    'Blanch the spinach, squeeze it dry and season lightly.',
    'Stir-fry onion, carrot, pepper and mushrooms separately until just tender.',
    'Mix soy sauce, sugar, sesame oil and garlic.',
    'Toss everything together over low heat and finish with sesame seeds.']),
('korean_fried_chicken', 'Korean Fried Chicken', 'Double-fried chicken in a sticky, sweet and spicy glaze.', 'KOREAN', 'NON_VEGETARIAN', '{DINNER,SNACK}', 50, 'MEDIUM', 4, ARRAY[
    'Season the chicken with salt, pepper and ginger, then coat in cornflour.',
    'Fry at medium heat for ten minutes, lift out and rest for five.',
    'Fry again on high heat until deeply golden and very crisp.',
    'Bubble gochujang, honey, soy sauce, vinegar and garlic until sticky.',
    'Toss the chicken in the glaze and shower with sesame seeds.']),
('kimchi_jjigae', 'Kimchi Jjigae', 'Bubbling kimchi stew with tofu and tuna.', 'KOREAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 30, 'EASY', 3, ARRAY[
    'Fry the kimchi and onion in sesame oil until soft.',
    'Add garlic and gochujang and cook for one minute.',
    'Pour in the stock and soy sauce and simmer for ten minutes.',
    'Add tuna, mushrooms and thick slices of tofu and simmer for ten more.',
    'Scatter with spring onion and serve bubbling hot.']),
-- Thai
('pad_thai', 'Pad Thai', 'Rice noodles with prawns, egg and peanuts in a tamarind sauce.', 'THAI', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 30, 'MEDIUM', 2, ARRAY[
    'Soak the noodles in warm water until pliable, then drain.',
    'Stir tamarind pulp, fish sauce and jaggery into a sauce.',
    'Stir-fry garlic and prawns until pink, then push aside and scramble the eggs.',
    'Add the noodles and sauce and toss until the noodles are tender.',
    'Fold in bean sprouts and spring onion and serve with peanuts, chilli flakes and lime.']),
('thai_green_curry', 'Thai Green Curry', 'Fragrant coconut curry with chicken, brinjal and basil.', 'THAI', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 35, 'EASY', 4, ARRAY[
    'Cook the rice and keep it warm.',
    'Fry the curry paste in oil until fragrant, then add a splash of coconut milk.',
    'Add the chicken and stir until it turns white.',
    'Pour in the rest of the coconut milk with brinjal and beans and simmer for twelve minutes.',
    'Season with fish sauce, jaggery and lime, then stir in the basil.']),
('tom_yum_soup', 'Tom Yum Soup', 'Hot and sour prawn soup scented with lemongrass.', 'THAI', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 25, 'EASY', 3, ARRAY[
    'Bruise the lemongrass and simmer in the stock with ginger for ten minutes.',
    'Add mushrooms and tomato wedges and cook for three minutes.',
    'Add the prawns and chilli and cook until the prawns turn pink.',
    'Take off the heat and stir in fish sauce, sugar and lime juice.',
    'Finish with coriander leaves.']),
('thai_basil_chicken', 'Thai Basil Chicken', 'Minced chicken stir-fried with chilli and a handful of basil.', 'THAI', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 20, 'EASY', 2, ARRAY[
    'Cook the rice and keep it hot.',
    'Pound the garlic and chilli and fry in hot oil for thirty seconds.',
    'Add the mince and break it up until browned.',
    'Add beans and all the sauces and stir-fry for three minutes.',
    'Toss in the basil off the heat and serve on rice with a crisp fried egg.']),
('mango_sticky_rice', 'Mango Sticky Rice', 'Warm coconut rice with ripe mango, a classic Thai dessert.', 'THAI', 'VEGAN', '{SNACK}', 40, 'EASY', 3, ARRAY[
    'Soak the rice for at least an hour, then steam until tender.',
    'Warm the coconut milk with sugar and salt without boiling it.',
    'Stir two thirds of it into the hot rice, cover and rest for twenty minutes.',
    'Slice the mango cheeks.',
    'Serve the rice with mango, the remaining coconut sauce and sesame seeds.']),
('thai_red_curry_tofu', 'Thai Red Curry with Tofu', 'Creamy red curry with tofu and crunchy vegetables.', 'THAI', 'VEGAN', '{LUNCH,DINNER}', 30, 'EASY', 3, ARRAY[
    'Cook the rice; choose a curry paste without shrimp to keep the dish vegan.',
    'Brown the tofu in oil and set aside.',
    'Fry the curry paste until fragrant and stir in the coconut milk.',
    'Simmer the vegetables in the sauce for six minutes.',
    'Return the tofu, season with soy sauce, jaggery and lime and add the basil.']),
-- Vietnamese
('chicken_pho', 'Chicken Pho', 'Clear spiced broth with rice noodles, chicken and fresh herbs.', 'VIETNAMESE', 'NON_VEGETARIAN', '{BREAKFAST,LUNCH,DINNER}', 60, 'MEDIUM', 4, ARRAY[
    'Char the onion and ginger over a flame until blackened in spots.',
    'Simmer them with the chicken, toasted spices and two litres of water for forty minutes.',
    'Strain the broth, shred the chicken and season the broth with fish sauce and sugar.',
    'Soften the noodles in hot water and divide between bowls.',
    'Add chicken and boiling broth and serve with herbs, sprouts, chilli and lime.']),
('banh_mi', 'Banh Mi', 'Crackling baguette with lemongrass tofu, quick pickles and herbs.', 'VIETNAMESE', 'EGGETARIAN', '{LUNCH,SNACK}', 30, 'EASY', 2, ARRAY[
    'Toss shredded carrot and radish with vinegar and sugar and leave for fifteen minutes.',
    'Marinate sliced tofu in soy sauce and chopped lemongrass.',
    'Fry the tofu until dark and crisp at the edges.',
    'Split and warm the baguette, then spread with mayonnaise.',
    'Fill with tofu, drained pickles, cucumber, chilli and coriander.']),
('summer_rolls', 'Summer Rolls', 'Fresh rice paper rolls with prawns, herbs and peanut dip.', 'VIETNAMESE', 'NON_VEGETARIAN', '{LUNCH,SNACK}', 30, 'MEDIUM', 3, ARRAY[
    'Poach the prawns until pink, cool and halve lengthways.',
    'Soak the noodles until soft and cut the vegetables into thin sticks.',
    'Dip each rice paper in warm water until flexible.',
    'Layer lettuce, noodles, vegetables, mint and prawns and roll tightly.',
    'Whisk peanut butter, soy sauce, honey, lime and warm water for the dip.']),
('lemongrass_chicken', 'Lemongrass Chicken', 'Caramelised chicken with lemongrass, garlic and chilli.', 'VIETNAMESE', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 30, 'EASY', 3, ARRAY[
    'Marinate the chicken with fish sauce, half the lemongrass and garlic for fifteen minutes.',
    'Cook the rice.',
    'Melt the sugar in the oil until amber, then add shallots and the remaining lemongrass.',
    'Add the chicken and chilli and stir-fry until sticky and cooked.',
    'Squeeze over lime and serve with rice and cucumber.']),
-- Southeast Asian
('nasi_goreng', 'Nasi Goreng', 'Indonesian fried rice with sweet soy, prawns and a fried egg.', 'SOUTHEAST_ASIAN', 'NON_VEGETARIAN', '{BREAKFAST,LUNCH,DINNER}', 25, 'EASY', 3, ARRAY[
    'Use cold cooked rice so the grains stay separate.',
    'Pound shallots and garlic and fry in oil until golden.',
    'Add the prawns and chilli sauce and cook until pink.',
    'Add rice, soy sauce and jaggery and toss over high heat until smoky.',
    'Serve with fried eggs, cucumber, tomato and spring onion.']),
('gado_gado', 'Gado Gado', 'Indonesian salad of vegetables, tofu and egg with peanut sauce.', 'SOUTHEAST_ASIAN', 'EGGETARIAN', '{LUNCH,DINNER}', 35, 'MEDIUM', 3, ARRAY[
    'Boil the potatoes and eggs until tender and hard, then slice.',
    'Blanch the beans, cabbage and sprouts briefly and refresh in cold water.',
    'Fry the tofu until golden.',
    'Simmer peanut butter, coconut milk, tamarind, jaggery, garlic, chilli and soy sauce until thick.',
    'Arrange everything on a platter and pour the warm sauce over.']),
('chicken_satay', 'Chicken Satay', 'Turmeric-marinated skewers with a rich peanut dip.', 'SOUTHEAST_ASIAN', 'NON_VEGETARIAN', '{DINNER,SNACK}', 35, 'EASY', 4, ARRAY[
    'Marinate chicken strips in half the coconut milk with the ground spices and lemongrass.',
    'Thread onto skewers.',
    'Grill over high heat for eight minutes, turning, until charred.',
    'Simmer peanut butter, the remaining coconut milk, soy sauce, jaggery and chilli.',
    'Sharpen the sauce with lime and serve with cucumber.']),
('laksa', 'Laksa', 'Malaysian coconut noodle soup with prawns and tofu.', 'SOUTHEAST_ASIAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 35, 'MEDIUM', 3, ARRAY[
    'Fry the curry paste and turmeric in oil until fragrant.',
    'Pour in stock and coconut milk and simmer for ten minutes.',
    'Add tofu and prawns and cook until the prawns turn pink, then season with fish sauce.',
    'Soften the noodles and boil and halve the eggs.',
    'Ladle the soup over noodles and sprouts and top with egg, coriander and lime.']),
('hainanese_chicken_rice', 'Hainanese Chicken Rice', 'Gently poached chicken with rice cooked in its own broth.', 'SOUTHEAST_ASIAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 60, 'MEDIUM', 4, ARRAY[
    'Poach the chicken with half the ginger, spring onion and salt for thirty-five minutes.',
    'Fry garlic and ginger in oil, stir in the rice and cook it in the poaching broth.',
    'Cool the chicken in iced water, then slice.',
    'Mix chilli sauce with lime and grated ginger.',
    'Serve the chicken on the rice with cucumber, soy sauce, sesame oil and the chilli dip.']),
('chicken_adobo', 'Chicken Adobo', 'Filipino chicken braised in soy, vinegar, garlic and pepper.', 'SOUTHEAST_ASIAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 50, 'EASY', 4, ARRAY[
    'Combine the chicken with soy sauce, vinegar, garlic, bay leaf and pepper for fifteen minutes.',
    'Lift out the chicken and brown it in oil with the onion.',
    'Pour in the marinade and a cup of water and simmer for thirty minutes.',
    'Stir in jaggery and boil until the sauce is dark and glossy.',
    'Serve with steamed rice.']),
('chicken_rendang', 'Chicken Rendang', 'Slow-cooked dry coconut curry, deep with lemongrass and spice.', 'SOUTHEAST_ASIAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 80, 'HARD', 5, ARRAY[
    'Blend shallots, garlic, ginger and soaked chillies into a paste.',
    'Fry the paste in oil with lemongrass and whole spices until dark and fragrant.',
    'Add the chicken and coconut milk and simmer uncovered for forty minutes.',
    'Toast the grated coconut until brown, grind it and stir it in with tamarind and jaggery.',
    'Keep cooking and stirring until the sauce clings to the meat.']),
-- South Asian
('vegetable_momos', 'Vegetable Momos', 'Steamed Nepali dumplings with a spicy tomato chutney.', 'SOUTH_ASIAN', 'VEGAN', '{LUNCH,DINNER,SNACK}', 60, 'HARD', 4, ARRAY[
    'Knead the flour with water into a firm dough and rest for thirty minutes.',
    'Salt and squeeze the shredded vegetables, then mix with onion, ginger, soy sauce and coriander.',
    'Roll thin circles, fill and pleat them closed.',
    'Steam in an oiled steamer for twelve minutes until translucent.',
    'Roast tomatoes, chillies and garlic and blend with sesame seeds for the chutney.']),
('chicken_karahi', 'Chicken Karahi', 'Pakistani wok-style chicken in a thick tomato and ginger masala.', 'SOUTH_ASIAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 45, 'EASY', 4, ARRAY[
    'Sear the chicken in hot oil until it changes colour.',
    'Add garlic and half the ginger and fry for two minutes.',
    'Add halved tomatoes, cover until soft, then lift off the skins.',
    'Stir in the spices and curd and cook on high heat until the oil separates.',
    'Finish with green chilli, ginger matchsticks, garam masala and coriander.']),
('kothu_roti', 'Kothu Roti', 'Sri Lankan street food of chopped flatbread, egg and vegetables.', 'SOUTH_ASIAN', 'EGGETARIAN', '{DINNER,SNACK}', 30, 'EASY', 3, ARRAY[
    'Cook the parathas on a griddle and slice them into ribbons.',
    'Fry onion, garlic, ginger, curry leaves and chilli in oil.',
    'Add the vegetables and curry powder and stir-fry for three minutes.',
    'Push aside, scramble the eggs and mix them through.',
    'Add the bread and soy sauce and chop and toss everything until hot.']),
('sri_lankan_dal_curry', 'Sri Lankan Dal Curry', 'Red lentils in coconut milk with a crackling mustard temper.', 'SOUTH_ASIAN', 'VEGAN', '{LUNCH,DINNER}', 30, 'EASY', 4, ARRAY[
    'Rinse the lentils and simmer with turmeric, cinnamon, half the onion and water until soft.',
    'Pour in the coconut milk and salt and cook gently for five minutes.',
    'Heat coconut oil and pop the mustard seeds with curry leaves and dried chilli.',
    'Add the remaining onion and garlic and fry until brown.',
    'Tip the tempering and chopped tomato into the dal and stir.']),
('chapli_kebab', 'Chapli Kebab', 'Flat, spice-crusted minced kebabs from Peshawar.', 'SOUTH_ASIAN', 'NON_VEGETARIAN', '{DINNER,SNACK}', 30, 'MEDIUM', 4, ARRAY[
    'Squeeze the chopped onion and tomato until dry.',
    'Mix with the mince, spices, cornmeal, egg and pomegranate seeds.',
    'Chill for fifteen minutes, then flatten into wide thin patties.',
    'Shallow fry for four minutes on each side until the edges are crisp.',
    'Serve hot with naan and mint chutney.']),
-- Middle Eastern
('hummus', 'Hummus', 'Velvety chickpea and tahini dip with olive oil.', 'MIDDLE_EASTERN', 'VEGAN', '{SNACK}', 20, 'EASY', 4, ARRAY[
    'Soak the chickpeas overnight and boil until very soft.',
    'Blend the tahini with lemon juice and garlic until pale.',
    'Add the warm chickpeas, cumin, salt and a little iced water.',
    'Blend for four minutes until completely smooth.',
    'Swirl onto a plate with olive oil, paprika and parsley.']),
('falafel', 'Falafel', 'Herb-green chickpea fritters, crisp outside and fluffy inside.', 'MIDDLE_EASTERN', 'VEGAN', '{LUNCH,SNACK}', 40, 'MEDIUM', 4, ARRAY[
    'Soak the chickpeas overnight and drain well; do not cook them.',
    'Grind with herbs, onion, garlic, spices and salt to a coarse paste.',
    'Stir in gram flour and baking powder and chill for twenty minutes.',
    'Shape into balls and fry until deep brown.',
    'Serve in warm pita with tahini thinned with lemon juice.']),
('shakshuka', 'Shakshuka', 'Eggs poached in a smoky pepper and tomato sauce.', 'MIDDLE_EASTERN', 'EGGETARIAN', '{BREAKFAST,LUNCH,DINNER}', 30, 'EASY', 2, ARRAY[
    'Soften onion and pepper in olive oil for ten minutes.',
    'Add garlic, cumin, paprika and chilli and stir for a minute.',
    'Add chopped tomatoes and simmer until thick.',
    'Make four wells, crack in the eggs, cover and cook until just set.',
    'Crumble over feta and coriander and serve with warm pita.']),
('tabbouleh', 'Tabbouleh', 'Lemony parsley and mint salad flecked with bulgur.', 'MIDDLE_EASTERN', 'VEGAN', '{LUNCH,SNACK}', 25, 'EASY', 3, ARRAY[
    'Soak the bulgur in hot water for fifteen minutes and drain well.',
    'Chop the parsley and mint finely with a sharp knife.',
    'Dice the tomato and cucumber small and drain off the juice.',
    'Toss everything with spring onion, lemon juice, olive oil and allspice.',
    'Rest for ten minutes before serving.']),
('baba_ganoush', 'Baba Ganoush', 'Smoky charred aubergine whipped with tahini and lemon.', 'MIDDLE_EASTERN', 'VEGAN', '{SNACK}', 35, 'EASY', 3, ARRAY[
    'Char the whole brinjal over a flame until collapsed and black all over.',
    'Cool, peel and leave the flesh to drain in a sieve.',
    'Mash with tahini, lemon juice, garlic, cumin and salt.',
    'Spread on a plate and make a swirl with a spoon.',
    'Finish with olive oil, pomegranate seeds and parsley.']),
('chicken_shawarma', 'Chicken Shawarma', 'Spiced roast chicken wrapped in pita with garlic yogurt.', 'MIDDLE_EASTERN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 45, 'EASY', 4, ARRAY[
    'Marinate the chicken in half the curd with lemon, spices, oil and half the garlic for thirty minutes.',
    'Roast in a very hot oven for twenty minutes until charred at the edges.',
    'Rest and slice thinly.',
    'Stir the remaining garlic into the remaining curd.',
    'Pile into warm pita with salad and garlic yogurt.']),
('mujaddara', 'Mujaddara', 'Lentils and rice under a tangle of dark caramelised onions.', 'MIDDLE_EASTERN', 'VEGAN', '{LUNCH,DINNER}', 50, 'EASY', 4, ARRAY[
    'Fry the sliced onions slowly in olive oil for twenty-five minutes until deep brown.',
    'Boil the lentils until half cooked and drain.',
    'Stir cumin, allspice and cinnamon into a third of the onions in a pot.',
    'Add rice, lentils, salt and water, cover and cook for eighteen minutes.',
    'Fluff and top with the remaining onions, parsley and lemon.']),
('chicken_kabsa', 'Chicken Kabsa', 'Saudi spiced rice with chicken, raisins and almonds.', 'MIDDLE_EASTERN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 70, 'MEDIUM', 5, ARRAY[
    'Brown the chicken in ghee with the onion and whole spices.',
    'Add garlic, tomato, ground spices and water and simmer for thirty minutes.',
    'Lift out the chicken and roast it until golden.',
    'Cook the soaked rice and grated carrot in the broth.',
    'Serve the rice topped with chicken, fried almonds and raisins.']),
('menemen', 'Menemen', 'Turkish soft-scrambled eggs with tomato and green pepper.', 'MIDDLE_EASTERN', 'EGGETARIAN', '{BREAKFAST}', 20, 'EASY', 2, ARRAY[
    'Melt the butter and soften the onion and pepper.',
    'Add grated tomato and simmer until saucy.',
    'Pour in the beaten eggs and stir slowly over low heat.',
    'Take off the heat while still creamy.',
    'Season with chilli flakes and oregano and serve with bread.']),
('turkish_red_lentil_soup', 'Turkish Red Lentil Soup', 'Silky lentil soup with a sizzling paprika butter.', 'MIDDLE_EASTERN', 'VEGETARIAN', '{LUNCH,DINNER}', 35, 'EASY', 4, ARRAY[
    'Soften onion, carrot and garlic in oil.',
    'Stir in tomato puree and cumin, then add lentils, potato and stock.',
    'Simmer for twenty-five minutes until everything is soft and blend smooth.',
    'Melt the butter with paprika and mint until foaming.',
    'Drizzle over the soup and serve with lemon.']),
('adana_kebab', 'Adana Kebab', 'Charcoal-style minced lamb skewers with red pepper.', 'MIDDLE_EASTERN', 'NON_VEGETARIAN', '{DINNER}', 40, 'MEDIUM', 4, ARRAY[
    'Chop the pepper finely and squeeze out all the liquid.',
    'Knead with the mince, garlic, spices and salt until sticky, then chill.',
    'Press onto flat skewers in long shapes.',
    'Grill over high heat for ten minutes, turning often.',
    'Serve on pita with charred tomato and onion tossed with sumac and parsley.']),
('baklava', 'Baklava', 'Crisp layers of phyllo and nuts soaked in lemony syrup.', 'MIDDLE_EASTERN', 'VEGETARIAN', '{SNACK}', 70, 'HARD', 12, ARRAY[
    'Chop the nuts with the cinnamon and a spoon of sugar.',
    'Brush half the phyllo sheets with melted butter and layer them in a tray.',
    'Spread over the nuts and cover with the remaining buttered sheets.',
    'Cut into diamonds and bake at 170 degrees for forty-five minutes until golden.',
    'Boil sugar, water, honey and lemon to a syrup and pour it cooled over the hot baklava.']),
-- African
('jollof_rice', 'Jollof Rice', 'West Africa''s celebrated smoky tomato and pepper rice.', 'AFRICAN', 'VEGAN', '{LUNCH,DINNER}', 50, 'MEDIUM', 4, ARRAY[
    'Blend tomatoes, peppers, chilli and half the onion until smooth.',
    'Fry the remaining onion in oil, add tomato puree and cook until it darkens.',
    'Add the blended sauce, garlic, ginger, thyme and curry powder and reduce by half.',
    'Stir in the rinsed rice, bay leaf and stock, then cover tightly.',
    'Cook on low heat for thirty minutes and let the base catch slightly for a smoky taste.']),
('moroccan_chicken_tagine', 'Moroccan Chicken Tagine', 'Chicken braised with olives, lemon and warm spices.', 'AFRICAN', 'NON_VEGETARIAN', '{DINNER}', 70, 'MEDIUM', 4, ARRAY[
    'Rub the chicken with the ground spices, garlic and ginger.',
    'Brown it in olive oil, then soften the onions in the same pot.',
    'Add saffron, lemon wedges and a cup of water, cover and simmer for forty minutes.',
    'Stir in the olives and coriander for the last ten minutes.',
    'Serve with fluffy couscous.']),
('vegetable_couscous', 'Vegetable Couscous', 'Seven-vegetable style stew with chickpeas over steamed couscous.', 'AFRICAN', 'VEGAN', '{LUNCH,DINNER}', 50, 'EASY', 4, ARRAY[
    'Soak the chickpeas overnight and boil until tender.',
    'Fry onion in oil with the spices, then add tomato and stock.',
    'Add carrot and pumpkin and simmer for fifteen minutes.',
    'Add zucchini, chickpeas and raisins and cook for ten more.',
    'Pour hot stock over the couscous, rest, fluff and ladle the stew over.']),
('misir_wot', 'Misir Wot', 'Ethiopian red lentils simmered with berbere spice.', 'AFRICAN', 'VEGAN', '{LUNCH,DINNER}', 45, 'EASY', 4, ARRAY[
    'Cook the finely chopped onions in a dry pan until soft and golden.',
    'Add oil, garlic, ginger and berbere and fry gently for five minutes.',
    'Stir in tomato puree and the rinsed lentils.',
    'Add water gradually and simmer for thirty minutes until thick.',
    'Season with salt and lemon and serve with injera or flatbread.']),
('doro_wat', 'Doro Wat', 'Ethiopian festive chicken stew with boiled eggs.', 'AFRICAN', 'NON_VEGETARIAN', '{DINNER}', 90, 'HARD', 5, ARRAY[
    'Rest the chicken in lemon juice and salt for twenty minutes.',
    'Cook the minced onions slowly without oil for thirty minutes until jammy.',
    'Add ghee, berbere, garlic and ginger and fry until the fat turns red.',
    'Add tomato puree, chicken and water and simmer for forty minutes.',
    'Slip in the peeled boiled eggs and cook for ten minutes more.']),
('bobotie', 'Bobotie', 'South African spiced mince baked under a golden custard.', 'AFRICAN', 'NON_VEGETARIAN', '{DINNER}', 60, 'MEDIUM', 5, ARRAY[
    'Soak the bread in half the milk and squeeze it out.',
    'Fry onion with curry powder and turmeric, then brown the mince.',
    'Stir in the bread, raisins, jam, almonds, lemon juice and salt.',
    'Press into a dish, pour over the eggs beaten with the milk and add bay leaves.',
    'Bake at 180 degrees for thirty-five minutes until set and golden.']),
('west_african_peanut_stew', 'West African Peanut Stew', 'Creamy groundnut stew with sweet potato and greens.', 'AFRICAN', 'VEGAN', '{LUNCH,DINNER}', 40, 'EASY', 4, ARRAY[
    'Soak the chickpeas overnight and boil until tender.',
    'Fry onion, garlic, ginger and chilli in oil until soft.',
    'Add tomatoes, coriander powder, sweet potato and stock and simmer for fifteen minutes.',
    'Loosen the peanut butter with hot broth and stir it in with the chickpeas.',
    'Wilt the spinach into the stew and season.']),
('koshari', 'Koshari', 'Egypt''s street bowl of rice, lentils, macaroni and crispy onions.', 'AFRICAN', 'VEGAN', '{LUNCH,DINNER}', 60, 'MEDIUM', 5, ARRAY[
    'Boil the soaked chickpeas, the lentils and the macaroni separately until tender.',
    'Fry the sliced onions until crisp and brown and keep the oil.',
    'Cook the rice with the lentils in a little of the onion oil.',
    'Simmer tomato puree with garlic, cumin, vinegar and chilli for fifteen minutes.',
    'Layer rice, lentils and macaroni and top with sauce, chickpeas and onions.']),
('harira', 'Harira', 'Moroccan tomato, lentil and chickpea soup.', 'AFRICAN', 'VEGAN', '{LUNCH,DINNER}', 60, 'EASY', 5, ARRAY[
    'Soak the chickpeas overnight.',
    'Soften onion and celery in olive oil with the spices.',
    'Add blended tomatoes, chickpeas, lentils and plenty of water and simmer for forty minutes.',
    'Whisk flour with water and stir it in to thicken, then add the vermicelli.',
    'Finish with herbs and lemon juice.']),
('chicken_yassa', 'Chicken Yassa', 'Senegalese grilled chicken smothered in lemon and mustard onions.', 'AFRICAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 60, 'EASY', 4, ARRAY[
    'Marinate the chicken with onions, lemon juice, mustard, garlic and chilli for at least an hour.',
    'Grill or sear the chicken until browned.',
    'Cook the onions from the marinade in oil until golden and soft.',
    'Return the chicken with the marinade and bay leaf and simmer for twenty-five minutes.',
    'Serve over steamed rice.']),
-- Greek
('greek_salad', 'Greek Salad', 'Tomato, cucumber and olives under a slab of feta.', 'GREEK', 'VEGETARIAN', '{LUNCH,SNACK}', 15, 'EASY', 3, ARRAY[
    'Cut the tomatoes into wedges and the cucumber into thick slices.',
    'Slice the onion and pepper thinly.',
    'Toss the vegetables with olives, vinegar and salt.',
    'Lay the feta on top.',
    'Pour over olive oil and scatter with oregano.']),
('moussaka', 'Moussaka', 'Baked layers of aubergine and spiced lamb with bechamel.', 'GREEK', 'NON_VEGETARIAN', '{DINNER}', 90, 'HARD', 6, ARRAY[
    'Slice and salt the brinjal, pat dry and roast with olive oil until soft.',
    'Brown the mince with onion and garlic, then simmer with tomato puree, cinnamon and oregano.',
    'Cook butter, flour and milk into a thick sauce and beat in the egg and half the cheese.',
    'Layer brinjal and mince in a dish and cover with the sauce.',
    'Top with cheese and bake at 180 degrees for forty-five minutes; rest before cutting.']),
('spanakopita', 'Spanakopita', 'Flaky phyllo pie filled with spinach, feta and dill.', 'GREEK', 'EGGETARIAN', '{LUNCH,DINNER,SNACK}', 60, 'MEDIUM', 6, ARRAY[
    'Wilt the spinach, cool and squeeze out every drop of water.',
    'Mix with feta, eggs, spring onion, dill, nutmeg and pepper.',
    'Layer half the phyllo in a tray, brushing each sheet with olive oil.',
    'Spread the filling and cover with the remaining oiled sheets.',
    'Score the top and bake at 180 degrees for forty minutes until golden.']),
('chicken_souvlaki', 'Chicken Souvlaki', 'Lemon and oregano chicken skewers with pita and tzatziki.', 'GREEK', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 35, 'EASY', 4, ARRAY[
    'Marinate cubed chicken in lemon, oregano, garlic, paprika and olive oil for twenty minutes.',
    'Stir grated, squeezed cucumber into the yogurt with salt.',
    'Thread the chicken onto skewers.',
    'Grill for ten minutes, turning, until charred and cooked.',
    'Serve in warm pita with tomato, onion and the cucumber yogurt.']),
('tzatziki', 'Tzatziki', 'Cool, garlicky cucumber and yogurt dip.', 'GREEK', 'VEGETARIAN', '{SNACK}', 15, 'EASY', 4, ARRAY[
    'Grate the cucumber, salt it and leave for ten minutes.',
    'Squeeze it firmly in a cloth until dry.',
    'Stir into the yogurt with crushed garlic and lemon juice.',
    'Fold in the dill.',
    'Chill and drizzle with olive oil to serve.']),
-- Spanish
('prawn_paella', 'Prawn Paella', 'Saffron rice with prawns, peppers and a crisp golden base.', 'SPANISH', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 50, 'MEDIUM', 4, ARRAY[
    'Steep the saffron in the hot stock.',
    'Sear the prawns in olive oil and set aside.',
    'Fry onion, pepper and garlic, then add grated tomato and paprika and cook until dark.',
    'Stir in the rice, pour in the stock and simmer without stirring for eighteen minutes.',
    'Add peas and prawns, raise the heat to crisp the base, rest and serve with lemon.']),
('patatas_bravas', 'Patatas Bravas', 'Crisp potatoes with a smoky, spicy tomato sauce.', 'SPANISH', 'EGGETARIAN', '{SNACK}', 45, 'EASY', 4, ARRAY[
    'Parboil the potato cubes for eight minutes, drain and shake to rough up the edges.',
    'Roast with most of the olive oil at 220 degrees until deep golden.',
    'Soften onion and garlic, then add paprika, chilli, tomato puree and vinegar.',
    'Simmer for ten minutes and blend smooth.',
    'Spoon the sauce and mayonnaise over the hot potatoes.']),
('gazpacho', 'Gazpacho', 'Chilled Andalusian soup of ripe tomatoes and peppers.', 'SPANISH', 'VEGAN', '{LUNCH,SNACK}', 15, 'EASY', 4, ARRAY[
    'Roughly chop the vegetables and tear the bread.',
    'Leave to stand with salt and vinegar for ten minutes.',
    'Blend until very smooth, pouring in the olive oil slowly.',
    'Pass through a sieve for a silky texture.',
    'Chill well and top with diced cucumber and a thread of oil.']),
('spanish_omelette', 'Spanish Omelette', 'Thick, tender omelette of potato and slow-cooked onion.', 'SPANISH', 'EGGETARIAN', '{BREAKFAST,LUNCH,DINNER,SNACK}', 40, 'MEDIUM', 4, ARRAY[
    'Slice the potatoes and onion thinly.',
    'Cook them gently in olive oil for twenty minutes until tender but not brown.',
    'Drain and fold into the beaten eggs with salt, then rest for ten minutes.',
    'Cook in a small pan over low heat until the edges set.',
    'Flip with the help of a plate and cook the other side for three minutes.']),
('churros', 'Churros', 'Crisp ridged doughnuts with dark chocolate sauce.', 'SPANISH', 'VEGETARIAN', '{SNACK}', 35, 'MEDIUM', 4, ARRAY[
    'Boil water, butter and salt, beat in the flour and stir to a smooth dough.',
    'Cool slightly and spoon into a piping bag with a star nozzle.',
    'Pipe short lengths into hot oil and fry until golden.',
    'Roll in sugar mixed with cinnamon.',
    'Melt the chocolate into hot milk and serve for dipping.']),
('gambas_al_ajillo', 'Gambas al Ajillo', 'Sizzling prawns in garlic and chilli oil.', 'SPANISH', 'NON_VEGETARIAN', '{SNACK}', 15, 'EASY', 3, ARRAY[
    'Pat the prawns dry and season with salt.',
    'Warm sliced garlic and chilli slowly in the olive oil until pale gold.',
    'Raise the heat, add prawns and paprika and cook for two minutes.',
    'Squeeze in the lemon and add the parsley.',
    'Serve still sizzling with bread.']),
-- French
('ratatouille', 'Ratatouille', 'Provencal summer vegetables baked slowly with herbs.', 'FRENCH', 'VEGAN', '{LUNCH,DINNER}', 65, 'MEDIUM', 4, ARRAY[
    'Soften onion, pepper and garlic in olive oil and stir in tomato puree and thyme.',
    'Spread this sauce in a baking dish.',
    'Slice brinjal, zucchini and tomatoes thinly and arrange them overlapping on top.',
    'Brush with oil, cover and bake at 190 degrees for thirty-five minutes.',
    'Uncover for ten minutes and finish with basil.']),
('french_onion_soup', 'French Onion Soup', 'Caramelised onion broth under a toasted cheese crust.', 'FRENCH', 'VEGETARIAN', '{DINNER}', 70, 'MEDIUM', 4, ARRAY[
    'Cook the sliced onions in butter and oil for forty minutes until deep brown.',
    'Stir in the flour, then add stock, thyme, bay leaf and vinegar.',
    'Simmer for twenty minutes.',
    'Ladle into bowls and top with toasted baguette and grated cheese.',
    'Grill until bubbling and golden.']),
('quiche_lorraine', 'Quiche Lorraine', 'Buttery tart with bacon in a savoury custard.', 'FRENCH', 'NON_VEGETARIAN', '{BREAKFAST,LUNCH,DINNER}', 60, 'MEDIUM', 6, ARRAY[
    'Line a tart tin with the pastry and bake it blind for fifteen minutes.',
    'Fry the bacon until crisp and drain.',
    'Whisk eggs, cream, milk, nutmeg and pepper.',
    'Scatter the bacon and cheese in the case and pour in the custard.',
    'Bake at 180 degrees for thirty minutes until just set in the middle.']),
('crepes', 'Crepes', 'Paper-thin French pancakes with lemon and sugar.', 'FRENCH', 'EGGETARIAN', '{BREAKFAST,SNACK}', 30, 'EASY', 4, ARRAY[
    'Whisk flour, eggs, milk, salt and half the melted butter into a thin batter.',
    'Rest for twenty minutes.',
    'Swirl a small ladle of batter in a hot buttered pan.',
    'Flip when the edges lift and cook for thirty seconds more.',
    'Fold with sugar and lemon juice and serve with strawberries.']),
('coq_au_vin', 'Coq au Vin', 'Chicken braised with mushrooms and bacon, made here without wine.', 'FRENCH', 'NON_VEGETARIAN', '{DINNER}', 80, 'MEDIUM', 5, ARRAY[
    'Crush the grapes and strain the juice; mix it with the vinegar.',
    'Brown the bacon and chicken in oil and set aside.',
    'Cook shallots, carrot and mushrooms in the same pot, then stir in flour.',
    'Add the grape juice, stock, herbs and garlic, return the chicken and simmer for forty-five minutes.',
    'Whisk in the butter to make the sauce glossy.']),
('salade_nicoise', 'Salade Nicoise', 'Composed salad of tuna, eggs, beans and potatoes.', 'FRENCH', 'NON_VEGETARIAN', '{LUNCH}', 35, 'EASY', 3, ARRAY[
    'Boil the potatoes until tender and the eggs for eight minutes.',
    'Blanch the beans for three minutes and cool in iced water.',
    'Shake olive oil, vinegar, mustard and chopped shallots into a dressing.',
    'Dress the potatoes while they are warm.',
    'Arrange everything on the lettuce and spoon over the remaining dressing.']),
('chocolate_mousse', 'Chocolate Mousse', 'Light and intensely dark chocolate dessert.', 'FRENCH', 'EGGETARIAN', '{SNACK}', 25, 'MEDIUM', 4, ARRAY[
    'Melt the chocolate gently with the coffee and let it cool a little.',
    'Stir in the egg yolks; use very fresh or pasteurised eggs, as they stay raw.',
    'Whisk the whites with sugar to soft peaks and whip the cream lightly.',
    'Fold the cream and then the whites into the chocolate.',
    'Chill for three hours and serve with strawberries.']),
-- British
('fish_and_chips', 'Fish and Chips', 'Bubbly battered fish with thick-cut chips and peas.', 'BRITISH', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 50, 'MEDIUM', 4, ARRAY[
    'Cut the potatoes into thick chips, parboil for five minutes and dry well.',
    'Fry or roast the chips until golden.',
    'Whisk most of the flour with baking powder, salt and cold soda water.',
    'Dust the fish with flour, dip in batter and fry for six minutes until crisp.',
    'Serve with crushed peas, lemon and vinegar.']),
('shepherds_pie', 'Shepherd''s Pie', 'Lamb and vegetable stew under buttery mashed potato.', 'BRITISH', 'NON_VEGETARIAN', '{DINNER}', 70, 'MEDIUM', 5, ARRAY[
    'Boil the potatoes and mash with butter and milk.',
    'Brown the mince, then soften onion, carrot and celery in the same pan.',
    'Stir in flour, tomato puree, rosemary and stock and simmer for twenty minutes.',
    'Add the peas and tip into a dish.',
    'Spread over the mash, rough up with a fork, add cheese and bake until browned.']),
('full_english_breakfast', 'Full English Breakfast', 'Eggs, sausages, beans, mushrooms and tomato with toast.', 'BRITISH', 'NON_VEGETARIAN', '{BREAKFAST}', 30, 'EASY', 2, ARRAY[
    'Soak and boil the beans until soft, then simmer with tomato puree, sugar and salt.',
    'Cook the sausages slowly until browned all over.',
    'Fry the bacon until crisp, then the mushrooms and halved tomatoes in the same pan.',
    'Fry the eggs to your liking.',
    'Serve everything hot with buttered toast.']),
('scones', 'Scones', 'Tender tea-time scones with jam and cream.', 'BRITISH', 'EGGETARIAN', '{BREAKFAST,SNACK}', 30, 'EASY', 8, ARRAY[
    'Rub the cold butter into the flour, baking powder and salt.',
    'Stir in sugar and raisins, then bring together lightly with the milk.',
    'Pat out three centimetres thick and cut rounds without twisting.',
    'Brush with beaten egg and bake at 220 degrees for twelve minutes.',
    'Split while warm and fill with jam and whipped cream.']),
('leek_potato_soup', 'Leek and Potato Soup', 'Smooth, gentle soup with a swirl of cream.', 'BRITISH', 'VEGETARIAN', '{LUNCH,DINNER}', 35, 'EASY', 4, ARRAY[
    'Wash the sliced leeks well.',
    'Sweat the leeks and onion in butter with a lid on for ten minutes.',
    'Add potatoes and stock and simmer until soft.',
    'Blend until smooth and season with nutmeg, salt and pepper.',
    'Swirl in the cream and top with parsley.']),
-- Eastern European
('borscht', 'Borscht', 'Ruby beetroot and cabbage soup with sour cream and dill.', 'EASTERN_EUROPEAN', 'VEGETARIAN', '{LUNCH,DINNER}', 60, 'EASY', 5, ARRAY[
    'Fry onion and carrot in oil, then stir in grated beetroot, vinegar and sugar.',
    'Add tomato puree and cook for ten minutes.',
    'Boil the potatoes in the stock for ten minutes, then add the cabbage.',
    'Tip in the beetroot mixture and simmer for fifteen minutes.',
    'Stir in garlic, rest, and serve with sour cream and dill.']),
('pierogi', 'Pierogi', 'Polish dumplings filled with potato and cheese, finished in onion butter.', 'EASTERN_EUROPEAN', 'EGGETARIAN', '{LUNCH,DINNER}', 75, 'HARD', 5, ARRAY[
    'Knead flour, egg, salt and warm water into a soft dough and rest it.',
    'Mash boiled potatoes with crumbled fresh cheese, pepper and a third of the fried onion.',
    'Cut circles of dough, fill and pinch into half moons.',
    'Boil until they float, then drain.',
    'Fry in butter until golden and serve with the remaining onions and sour cream.']),
('mushroom_stroganoff', 'Mushroom Stroganoff', 'Mushrooms in a paprika and sour cream sauce over pasta.', 'EASTERN_EUROPEAN', 'VEGETARIAN', '{LUNCH,DINNER}', 25, 'EASY', 3, ARRAY[
    'Boil the pasta until tender.',
    'Fry the mushrooms in butter on high heat until browned.',
    'Add onion and garlic and cook until soft, then stir in paprika and flour.',
    'Pour in stock, mustard and soy sauce and simmer for five minutes.',
    'Stir in the sour cream off the heat and serve over pasta with parsley.']),
('chicken_paprikash', 'Chicken Paprikash', 'Hungarian chicken in a velvety paprika sauce.', 'EASTERN_EUROPEAN', 'NON_VEGETARIAN', '{DINNER}', 55, 'EASY', 4, ARRAY[
    'Brown the chicken in oil and set aside.',
    'Soften the onions slowly, then stir in paprika off the heat so it does not burn.',
    'Add pepper, tomato, garlic and stock, return the chicken and simmer for thirty-five minutes.',
    'Mix flour into the sour cream and whisk it into the sauce.',
    'Warm through without boiling and serve with pasta.']),
('syrniki', 'Syrniki', 'Golden Ukrainian cheese pancakes with berries.', 'EASTERN_EUROPEAN', 'EGGETARIAN', '{BREAKFAST,SNACK}', 25, 'EASY', 3, ARRAY[
    'Mash the fresh cheese until smooth.',
    'Mix in egg, sugar, vanilla, salt and flour to a soft dough.',
    'Shape small thick rounds and dust with flour.',
    'Fry in butter over low heat for four minutes on each side.',
    'Serve warm with sour cream and blueberries.']),
('potato_pancakes', 'Potato Pancakes', 'Lacy grated potato fritters, crisp at the edges.', 'EASTERN_EUROPEAN', 'EGGETARIAN', '{BREAKFAST,SNACK}', 30, 'EASY', 4, ARRAY[
    'Grate the potatoes and onion and squeeze very dry in a cloth.',
    'Mix with egg, flour, salt and pepper.',
    'Drop spoonfuls into hot oil and flatten.',
    'Fry for three minutes on each side until brown and crisp.',
    'Drain and serve with sour cream and dill.']),
-- Continental
('swedish_meatballs', 'Swedish Meatballs', 'Tender meatballs in cream gravy with mashed potato.', 'CONTINENTAL', 'NON_VEGETARIAN', '{DINNER}', 50, 'MEDIUM', 4, ARRAY[
    'Soak the breadcrumbs in some milk, then mix with mince, egg, fried onion and allspice.',
    'Roll into small balls and brown in butter.',
    'Stir flour into the pan juices and whisk in stock, cream and mustard.',
    'Return the meatballs and simmer for ten minutes.',
    'Serve with mashed potato and a spoonful of berry jam.']),
('chicken_schnitzel', 'Chicken Schnitzel', 'Thin, crisp crumbed chicken with lemon and potato salad.', 'CONTINENTAL', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 35, 'EASY', 4, ARRAY[
    'Boil and slice the potatoes and dress them warm with mustard, vinegar and parsley.',
    'Pound the chicken to half a centimetre thick and season.',
    'Coat in flour, then egg, then breadcrumbs.',
    'Fry in hot oil for three minutes on each side until golden.',
    'Drain and serve with lemon and the potato salad.']),
-- American
('mac_and_cheese', 'Mac and Cheese', 'Baked macaroni in a rich cheddar sauce.', 'AMERICAN', 'VEGETARIAN', '{LUNCH,DINNER}', 40, 'EASY', 4, ARRAY[
    'Boil the macaroni until just tender.',
    'Melt the butter, stir in flour and whisk in the milk until thick.',
    'Add mustard and most of the cheese and stir until smooth.',
    'Fold in the macaroni and tip into a dish.',
    'Top with breadcrumbs, cheese and paprika and bake until bubbling.']),
('chicken_burger', 'Chicken Burger', 'Juicy grilled chicken patty with lettuce, tomato and cheese.', 'AMERICAN', 'NON_VEGETARIAN', '{LUNCH,DINNER,SNACK}', 30, 'EASY', 4, ARRAY[
    'Mix the mince with breadcrumbs, garlic, paprika and salt and shape into patties.',
    'Chill for ten minutes.',
    'Cook in a hot oiled pan for five minutes on each side.',
    'Lay the cheese on top to melt and toast the buns.',
    'Stack with mayonnaise, mustard, lettuce, tomato and onion.']),
('buffalo_wings', 'Buffalo Wings', 'Crispy wings tossed in buttery hot sauce.', 'AMERICAN', 'NON_VEGETARIAN', '{SNACK}', 55, 'EASY', 4, ARRAY[
    'Dry the wings well and toss with baking powder and salt.',
    'Bake on a rack at 220 degrees for forty-five minutes until crisp.',
    'Melt the butter with hot sauce, garlic and vinegar.',
    'Toss the hot wings in the sauce.',
    'Serve with celery sticks and sour cream.']),
('caesar_salad', 'Caesar Salad', 'Crisp lettuce, grilled chicken, croutons and parmesan.', 'AMERICAN', 'NON_VEGETARIAN', '{LUNCH}', 25, 'EASY', 3, ARRAY[
    'Cube the bread, toss with olive oil and garlic and bake until crisp.',
    'Season and grill the chicken, then rest and slice it.',
    'Whisk mayonnaise, yogurt, mustard, lemon juice and half the parmesan.',
    'Toss the lettuce in the dressing.',
    'Top with chicken, croutons, parmesan and pepper.']),
('corn_chowder', 'Corn Chowder', 'Creamy sweet corn and potato soup.', 'AMERICAN', 'VEGETARIAN', '{LUNCH,DINNER}', 35, 'EASY', 4, ARRAY[
    'Soften onion and celery in butter, then stir in the flour.',
    'Whisk in the stock, add potatoes and thyme and simmer for twelve minutes.',
    'Add the corn and milk and cook gently for eight minutes.',
    'Blend a third of the soup and stir it back in.',
    'Finish with paprika and spring onion.']),
('jambalaya', 'Jambalaya', 'Louisiana one-pot rice with chicken, sausage and prawns.', 'AMERICAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 50, 'MEDIUM', 5, ARRAY[
    'Brown the sausages and chicken in oil and set aside.',
    'Soften onion, celery and capsicum with garlic and spices.',
    'Stir in tomatoes and rice, then add stock and the browned meat.',
    'Cover and cook on low heat for twenty minutes.',
    'Push in the prawns for the last five minutes and rest before serving.']),
('chocolate_brownies', 'Chocolate Brownies', 'Fudgy brownies with a crackly top and walnuts.', 'AMERICAN', 'EGGETARIAN', '{SNACK}', 45, 'EASY', 12, ARRAY[
    'Melt the chocolate with the butter and cool slightly.',
    'Whisk eggs and sugar until pale and thick.',
    'Fold in the chocolate and vanilla.',
    'Sift in flour, cocoa and salt and fold in the walnuts.',
    'Bake at 170 degrees for twenty-five minutes and cool before cutting.']),
('avocado_toast', 'Avocado Toast', 'Lemony smashed avocado on toast with cherry tomatoes.', 'AMERICAN', 'VEGAN', '{BREAKFAST,SNACK}', 10, 'EASY', 2, ARRAY[
    'Toast the bread until crisp.',
    'Mash the avocado with lemon juice and salt, leaving some texture.',
    'Spread thickly on the toast.',
    'Top with halved tomatoes.',
    'Finish with olive oil, chilli flakes and sesame seeds.']),
('banana_bread', 'Banana Bread', 'Moist loaf made with very ripe bananas.', 'AMERICAN', 'EGGETARIAN', '{BREAKFAST,SNACK}', 70, 'EASY', 10, ARRAY[
    'Mash the bananas until almost smooth.',
    'Whisk in melted butter, sugar, eggs and vanilla.',
    'Fold in flour, baking soda, cinnamon and salt until just combined.',
    'Stir in the walnuts and scrape into a lined loaf tin.',
    'Bake at 170 degrees for fifty-five minutes until a skewer comes out clean.']),
-- Mexican
('chicken_fajitas', 'Chicken Fajitas', 'Sizzling chicken and peppers with warm tortillas.', 'MEXICAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 25, 'EASY', 3, ARRAY[
    'Toss chicken strips with taco seasoning, lime and half the oil.',
    'Fry the peppers and onion on very high heat until charred, then remove.',
    'Sear the chicken in the same pan until cooked.',
    'Return the vegetables and toss together.',
    'Serve with warm tortillas, sour cream and coriander.']),
('huevos_rancheros', 'Huevos Rancheros', 'Fried eggs on corn tortillas with beans and warm salsa.', 'MEXICAN', 'EGGETARIAN', '{BREAKFAST}', 25, 'EASY', 2, ARRAY[
    'Char the tomatoes, onion, jalapeno and garlic in a dry pan and blend roughly.',
    'Simmer the salsa for five minutes.',
    'Warm the beans and toast the tortillas.',
    'Fry the eggs until the whites are crisp.',
    'Layer tortillas, beans, eggs and salsa and top with avocado, cheese and coriander.']),
('chicken_enchiladas', 'Chicken Enchiladas', 'Rolled tortillas baked in red chilli sauce with cheese.', 'MEXICAN', 'NON_VEGETARIAN', '{DINNER}', 50, 'MEDIUM', 4, ARRAY[
    'Soak and boil the black beans until soft.',
    'Fry onion, garlic, chilli powder and cumin, then simmer with tomato puree and water.',
    'Poach and shred the chicken and mix with beans and a third of the sauce.',
    'Fill and roll the tortillas and pack them in a dish.',
    'Cover with sauce and cheese, bake for twenty minutes and serve with sour cream.']),
('elote', 'Elote', 'Charred corn on the cob with lime, chilli and cheese.', 'MEXICAN', 'EGGETARIAN', '{SNACK}', 20, 'EASY', 4, ARRAY[
    'Grill the corn over a flame until charred in patches.',
    'Mix the mayonnaise and sour cream.',
    'Brush the mixture over the hot corn.',
    'Roll in crumbled cheese.',
    'Dust with chilli powder and finish with lime and coriander.']),
('fish_tacos', 'Fish Tacos', 'Spiced fish with crunchy slaw in soft corn tortillas.', 'MEXICAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 30, 'EASY', 3, ARRAY[
    'Shred the cabbage and carrot and dress with lime and salt.',
    'Coat the fish in taco seasoning.',
    'Pan-fry for three minutes on each side and flake into chunks.',
    'Stir hot sauce into the sour cream.',
    'Fill warm tortillas with slaw, fish, avocado, sauce and coriander.']),
-- Latin American
('ceviche', 'Ceviche', 'Peruvian fish cured in lime with onion and chilli.', 'LATIN_AMERICAN', 'NON_VEGETARIAN', '{LUNCH,SNACK}', 30, 'EASY', 3, ARRAY[
    'Buy sushi-grade fish and keep it very cold; lime cures but does not cook it.',
    'Boil the sweet potato and corn and let them cool.',
    'Cube the fish and season with salt, garlic and chilli.',
    'Pour over the lime juice and leave for fifteen minutes until opaque.',
    'Toss with thin onion and coriander and serve with sweet potato and corn.']),
('pollo_saltado', 'Pollo Saltado', 'Peruvian stir-fry of chicken, tomato and chips in soy sauce.', 'LATIN_AMERICAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 35, 'EASY', 3, ARRAY[
    'Cook the rice and fry or roast the potatoes as thick chips.',
    'Season chicken strips with cumin and garlic and sear in a smoking hot pan.',
    'Add thick onion wedges and jalapeno and toss for a minute.',
    'Splash in soy sauce and vinegar, then add the tomato wedges briefly.',
    'Fold in the chips and coriander and serve with rice.']),
('arepas', 'Arepas', 'Venezuelan corn cakes stuffed with black beans and cheese.', 'LATIN_AMERICAN', 'VEGETARIAN', '{BREAKFAST,LUNCH,SNACK}', 40, 'EASY', 4, ARRAY[
    'Soak and boil the black beans until soft.',
    'Mix the masarepa with warm water and salt and rest for five minutes.',
    'Shape thick discs and cook on an oiled griddle for seven minutes on each side.',
    'Fry onion, garlic and cumin and simmer with the beans.',
    'Split the arepas and fill with beans, cheese and avocado.']),
('empanadas', 'Empanadas', 'Baked Argentinian pastries with chicken, olives and egg.', 'LATIN_AMERICAN', 'NON_VEGETARIAN', '{LUNCH,SNACK}', 60, 'MEDIUM', 5, ARRAY[
    'Boil two eggs and chop them.',
    'Fry the onion until soft, add the mince and spices and cook until dry.',
    'Cool, then mix in olives, chopped egg and spring onion.',
    'Cut circles of pastry, fill, fold and crimp the edges.',
    'Brush with beaten egg and bake at 200 degrees for twenty-two minutes.']),
('black_bean_feijoada', 'Black Bean Feijoada', 'A meat-free take on Brazil''s smoky black bean stew.', 'LATIN_AMERICAN', 'VEGAN', '{LUNCH,DINNER}', 70, 'EASY', 5, ARRAY[
    'Soak the beans overnight and boil with bay leaf until soft.',
    'Brown the mushrooms in oil with paprika and cumin.',
    'Add onion and garlic, then the sweet potato and beans with their liquid.',
    'Simmer for thirty minutes and mash some of the beans to thicken.',
    'Serve with rice, garlicky wilted greens and orange slices.']),
('gallo_pinto', 'Gallo Pinto', 'Costa Rican breakfast of speckled rice and beans with eggs.', 'LATIN_AMERICAN', 'EGGETARIAN', '{BREAKFAST,LUNCH}', 25, 'EASY', 3, ARRAY[
    'Use beans and rice cooked the day before and keep some bean liquid.',
    'Fry onion, pepper and garlic until soft.',
    'Add beans, cumin and a little of their liquid and simmer for three minutes.',
    'Fold in the rice, soy sauce and coriander and fry until hot.',
    'Serve with fried eggs.']),
('moqueca', 'Moqueca', 'Brazilian fish stew with coconut milk, peppers and lime.', 'LATIN_AMERICAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 35, 'EASY', 4, ARRAY[
    'Rub the fish with lime, garlic and salt for fifteen minutes.',
    'Layer onion, peppers and tomatoes in a wide pot with oil and paprika.',
    'Lay the fish on top, add chilli and pour in the coconut milk.',
    'Cover and simmer for fifteen minutes without stirring.',
    'Scatter with coriander and serve with rice.']),
-- Caribbean
('jerk_chicken', 'Jerk Chicken', 'Jamaican chicken with allspice, thyme and fierce chilli.', 'CARIBBEAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 60, 'MEDIUM', 4, ARRAY[
    'Blend everything except the chicken into a coarse marinade.',
    'Slash the chicken, rub it in and chill for at least two hours.',
    'Sear on a hot grill until charred.',
    'Move to gentler heat, cover and cook for thirty-five minutes.',
    'Rest, chop and serve with lime.']),
('rice_and_peas', 'Rice and Peas', 'Coconut rice with kidney beans and thyme.', 'CARIBBEAN', 'VEGAN', '{LUNCH,DINNER}', 50, 'EASY', 5, ARRAY[
    'Soak the kidney beans overnight and boil hard until tender.',
    'Add coconut milk, garlic, thyme, allspice, ginger and spring onion to the beans and their water.',
    'Stir in the rinsed rice and salt and lay the whole chilli on top.',
    'Cover tightly and cook on the lowest heat for twenty minutes.',
    'Remove the chilli and fluff with a fork.']),
('fried_plantains', 'Fried Plantains', 'Sweet, caramelised slices of ripe plantain.', 'CARIBBEAN', 'VEGAN', '{SNACK}', 15, 'EASY', 3, ARRAY[
    'Choose plantains with nearly black skins for sweetness.',
    'Peel and slice on the diagonal.',
    'Fry in a single layer over medium heat for three minutes on each side.',
    'Drain when deep golden and soft.',
    'Sprinkle with salt and lime.']),
('trinidad_doubles', 'Trinidad Doubles', 'Soft fried flatbreads filled with curried chickpeas.', 'CARIBBEAN', 'VEGAN', '{BREAKFAST,LUNCH,SNACK}', 60, 'MEDIUM', 5, ARRAY[
    'Mix flour, yeast, turmeric, salt and warm water into a soft dough and prove for an hour.',
    'Soak and boil the chickpeas until very soft.',
    'Fry onion, garlic, curry powder and cumin, then simmer with the chickpeas until saucy.',
    'Flatten small balls of dough and fry for twenty seconds on each side.',
    'Fill two breads with chickpeas, cucumber, tamarind and chilli.']),
('curry_goat', 'Curry Goat', 'Tender goat simmered in Caribbean curry spices.', 'CARIBBEAN', 'NON_VEGETARIAN', '{DINNER}', 110, 'MEDIUM', 5, ARRAY[
    'Marinate the goat with curry powder, garlic, ginger, thyme and salt for at least an hour.',
    'Brown the meat in hot oil in batches.',
    'Add onion, tomato, allspice and chilli, cover with water and simmer for seventy minutes.',
    'Add potatoes and coconut milk and cook until tender.',
    'Reduce to a thick gravy and top with spring onion.']),
-- Italian
('minestrone', 'Minestrone', 'Hearty vegetable, bean and pasta soup.', 'ITALIAN', 'VEGETARIAN', '{LUNCH,DINNER}', 45, 'EASY', 4, ARRAY[
    'Soak and boil the beans until tender.',
    'Soften onion, carrot, celery and garlic in olive oil.',
    'Add tomatoes and stock and simmer for fifteen minutes.',
    'Add beans, zucchini and macaroni and cook until the pasta is tender.',
    'Wilt in the spinach and serve with basil and parmesan.']),
('caprese_salad', 'Caprese Salad', 'Ripe tomatoes, mozzarella and basil in the colours of Italy.', 'ITALIAN', 'VEGETARIAN', '{LUNCH,SNACK}', 10, 'EASY', 2, ARRAY[
    'Slice the tomatoes and mozzarella evenly.',
    'Overlap them on a plate with basil leaves between.',
    'Season with salt and pepper.',
    'Drizzle with olive oil and a few drops of vinegar.',
    'Serve at room temperature.']),
('spaghetti_carbonara', 'Spaghetti Carbonara', 'Roman pasta in a silky egg, cheese and bacon sauce.', 'ITALIAN', 'NON_VEGETARIAN', '{LUNCH,DINNER}', 25, 'MEDIUM', 2, ARRAY[
    'Boil the spaghetti in salted water and save a cup of the water.',
    'Fry the bacon until the fat runs and the edges crisp.',
    'Beat the eggs with parmesan and plenty of pepper.',
    'Toss the hot pasta with the bacon off the heat.',
    'Stir in the egg mixture with splashes of pasta water until creamy.']),
('tiramisu', 'Tiramisu', 'Coffee-soaked sponge layered with mascarpone cream.', 'ITALIAN', 'EGGETARIAN', '{SNACK}', 35, 'MEDIUM', 6, ARRAY[
    'Brew strong coffee and let it cool.',
    'Whisk egg yolks with sugar over simmering water until thick and hot, then beat in mascarpone.',
    'Whisk the whites to soft peaks and fold them in; use pasteurised eggs, as the whites stay raw.',
    'Dip the sponge fingers quickly in coffee and layer with the cream.',
    'Chill for four hours and dust with cocoa.']),
('bruschetta', 'Bruschetta', 'Garlic-rubbed toast piled with marinated tomatoes.', 'ITALIAN', 'VEGAN', '{SNACK}', 15, 'EASY', 3, ARRAY[
    'Dice the tomatoes, salt them and drain for ten minutes.',
    'Mix with torn basil, vinegar and half the olive oil.',
    'Slice and toast the bread until charred in places.',
    'Rub the hot toast with cut garlic.',
    'Spoon over the tomatoes and finish with olive oil.']),
('chicken_parmigiana', 'Chicken Parmigiana', 'Crumbed chicken baked with tomato sauce and mozzarella.', 'ITALIAN', 'NON_VEGETARIAN', '{DINNER}', 45, 'MEDIUM', 4, ARRAY[
    'Flatten the chicken and season with salt and oregano.',
    'Coat in flour, beaten egg and breadcrumbs mixed with parmesan.',
    'Fry in olive oil until golden on both sides.',
    'Lay in a dish, spoon over the sauce and top with mozzarella.',
    'Bake at 200 degrees for fifteen minutes and finish with basil.']);

INSERT INTO seed_recipe_ingredients (recipe_key, ingredient_key, quantity, unit, is_essential) VALUES
('dal_tadka', 'toor_dal', 200, 'G', true), ('dal_tadka', 'onion', 100, 'G', false), ('dal_tadka', 'tomato', 150, 'G', false),
('dal_tadka', 'garlic', 15, 'G', false), ('dal_tadka', 'ginger', 10, 'G', false), ('dal_tadka', 'green_chilli', 10, 'G', false),
('dal_tadka', 'cumin_seeds', 5, 'G', false), ('dal_tadka', 'turmeric', 3, 'G', false), ('dal_tadka', 'red_chilli_powder', 3, 'G', false),
('dal_tadka', 'ghee', 20, 'G', false), ('dal_tadka', 'salt', 8, 'G', false), ('dal_tadka', 'coriander_leaves', 10, 'G', false),

('jeera_rice', 'basmati_rice', 250, 'G', true), ('jeera_rice', 'cumin_seeds', 5, 'G', true), ('jeera_rice', 'cooking_oil', 15, 'ML', false),
('jeera_rice', 'bay_leaf', 1, 'G', false), ('jeera_rice', 'salt', 5, 'G', false), ('jeera_rice', 'water', 500, 'ML', false),

('paneer_butter_masala', 'paneer', 250, 'G', true), ('paneer_butter_masala', 'tomato', 300, 'G', true), ('paneer_butter_masala', 'onion', 100, 'G', false),
('paneer_butter_masala', 'butter', 40, 'G', false), ('paneer_butter_masala', 'fresh_cream', 100, 'ML', false), ('paneer_butter_masala', 'cashews', 30, 'G', false),
('paneer_butter_masala', 'ginger_garlic_paste', 15, 'G', false), ('paneer_butter_masala', 'kashmiri_chilli_powder', 5, 'G', false),
('paneer_butter_masala', 'garam_masala', 3, 'G', false), ('paneer_butter_masala', 'kasuri_methi', 2, 'G', false),
('paneer_butter_masala', 'sugar', 5, 'G', false), ('paneer_butter_masala', 'salt', 6, 'G', false),

('palak_paneer', 'spinach', 500, 'G', true), ('palak_paneer', 'paneer', 200, 'G', true), ('palak_paneer', 'onion', 100, 'G', false),
('palak_paneer', 'tomato', 100, 'G', false), ('palak_paneer', 'garlic', 10, 'G', false), ('palak_paneer', 'ginger', 10, 'G', false),
('palak_paneer', 'green_chilli', 10, 'G', false), ('palak_paneer', 'cumin_seeds', 3, 'G', false), ('palak_paneer', 'garam_masala', 2, 'G', false),
('palak_paneer', 'fresh_cream', 50, 'ML', false), ('palak_paneer', 'cooking_oil', 30, 'ML', false), ('palak_paneer', 'salt', 6, 'G', false),

('chole', 'chickpeas', 250, 'G', true), ('chole', 'chole_masala', 10, 'G', true), ('chole', 'onion', 150, 'G', false),
('chole', 'tomato', 200, 'G', false), ('chole', 'ginger_garlic_paste', 15, 'G', false), ('chole', 'cooking_oil', 30, 'ML', false),
('chole', 'cumin_seeds', 3, 'G', false), ('chole', 'turmeric', 2, 'G', false), ('chole', 'red_chilli_powder', 3, 'G', false),
('chole', 'salt', 6, 'G', false), ('chole', 'coriander_leaves', 10, 'G', false),

('rajma_chawal', 'rajma', 250, 'G', true), ('rajma_chawal', 'rice', 300, 'G', true), ('rajma_chawal', 'onion', 150, 'G', false),
('rajma_chawal', 'tomato', 200, 'G', false), ('rajma_chawal', 'ginger_garlic_paste', 15, 'G', false), ('rajma_chawal', 'cumin_seeds', 3, 'G', false),
('rajma_chawal', 'garam_masala', 3, 'G', false), ('rajma_chawal', 'red_chilli_powder', 3, 'G', false), ('rajma_chawal', 'turmeric', 2, 'G', false),
('rajma_chawal', 'cooking_oil', 30, 'ML', false), ('rajma_chawal', 'salt', 8, 'G', false),

('aloo_paratha', 'wheat_flour', 300, 'G', true), ('aloo_paratha', 'potato', 400, 'G', true), ('aloo_paratha', 'green_chilli', 10, 'G', false),
('aloo_paratha', 'coriander_leaves', 10, 'G', false), ('aloo_paratha', 'amchur', 3, 'G', false), ('aloo_paratha', 'cumin_powder', 3, 'G', false),
('aloo_paratha', 'red_chilli_powder', 2, 'G', false), ('aloo_paratha', 'salt', 6, 'G', false), ('aloo_paratha', 'ghee', 40, 'G', false),
('aloo_paratha', 'curd', 200, 'G', false),

('kanda_poha', 'poha', 200, 'G', true), ('kanda_poha', 'onion', 100, 'G', false), ('kanda_poha', 'potato', 100, 'G', false),
('kanda_poha', 'peanuts', 30, 'G', false), ('kanda_poha', 'green_chilli', 10, 'G', false), ('kanda_poha', 'mustard_seeds', 3, 'G', false),
('kanda_poha', 'curry_leaves', 5, 'G', false), ('kanda_poha', 'turmeric', 2, 'G', false), ('kanda_poha', 'lemon', 1, 'PCS', false),
('kanda_poha', 'sugar', 5, 'G', false), ('kanda_poha', 'salt', 4, 'G', false), ('kanda_poha', 'cooking_oil', 20, 'ML', false),
('kanda_poha', 'coriander_leaves', 10, 'G', false),

('rava_upma', 'semolina', 180, 'G', true), ('rava_upma', 'onion', 80, 'G', false), ('rava_upma', 'green_chilli', 10, 'G', false),
('rava_upma', 'ginger', 5, 'G', false), ('rava_upma', 'mustard_seeds', 3, 'G', false), ('rava_upma', 'urad_dal', 5, 'G', false),
('rava_upma', 'curry_leaves', 5, 'G', false), ('rava_upma', 'cooking_oil', 20, 'ML', false), ('rava_upma', 'salt', 5, 'G', false),
('rava_upma', 'water', 500, 'ML', false), ('rava_upma', 'carrot', 50, 'G', false), ('rava_upma', 'green_peas', 50, 'G', false),

('masala_dosa', 'idli_rice', 300, 'G', true), ('masala_dosa', 'urad_dal', 100, 'G', true), ('masala_dosa', 'potato', 400, 'G', true),
('masala_dosa', 'fenugreek_seeds', 3, 'G', false), ('masala_dosa', 'onion', 100, 'G', false), ('masala_dosa', 'mustard_seeds', 3, 'G', false),
('masala_dosa', 'curry_leaves', 5, 'G', false), ('masala_dosa', 'turmeric', 2, 'G', false), ('masala_dosa', 'green_chilli', 10, 'G', false),
('masala_dosa', 'cooking_oil', 40, 'ML', false), ('masala_dosa', 'salt', 8, 'G', false),

('idli_sambar', 'idli_rice', 300, 'G', true), ('idli_sambar', 'urad_dal', 100, 'G', true), ('idli_sambar', 'toor_dal', 100, 'G', true),
('idli_sambar', 'sambar_powder', 15, 'G', false), ('idli_sambar', 'tamarind', 15, 'G', false), ('idli_sambar', 'drumstick', 1, 'PCS', false),
('idli_sambar', 'shallots', 100, 'G', false), ('idli_sambar', 'tomato', 100, 'G', false), ('idli_sambar', 'mustard_seeds', 3, 'G', false),
('idli_sambar', 'curry_leaves', 5, 'G', false), ('idli_sambar', 'asafoetida', 1, 'G', false), ('idli_sambar', 'turmeric', 2, 'G', false),
('idli_sambar', 'cooking_oil', 20, 'ML', false), ('idli_sambar', 'salt', 8, 'G', false),

('veg_pulao', 'basmati_rice', 300, 'G', true), ('veg_pulao', 'carrot', 80, 'G', false), ('veg_pulao', 'french_beans', 80, 'G', false),
('veg_pulao', 'green_peas', 80, 'G', false), ('veg_pulao', 'onion', 100, 'G', false), ('veg_pulao', 'bay_leaf', 1, 'G', false),
('veg_pulao', 'cinnamon', 2, 'G', false), ('veg_pulao', 'cloves', 1, 'G', false), ('veg_pulao', 'green_cardamom', 1, 'G', false),
('veg_pulao', 'cumin_seeds', 3, 'G', false), ('veg_pulao', 'cooking_oil', 30, 'ML', false), ('veg_pulao', 'salt', 6, 'G', false),
('veg_pulao', 'water', 600, 'ML', false),

('chicken_curry', 'chicken', 750, 'G', true), ('chicken_curry', 'onion', 250, 'G', false), ('chicken_curry', 'tomato', 200, 'G', false),
('chicken_curry', 'ginger_garlic_paste', 25, 'G', false), ('chicken_curry', 'curd', 100, 'G', false), ('chicken_curry', 'coriander_powder', 8, 'G', false),
('chicken_curry', 'red_chilli_powder', 5, 'G', false), ('chicken_curry', 'turmeric', 3, 'G', false), ('chicken_curry', 'garam_masala', 4, 'G', false),
('chicken_curry', 'cooking_oil', 40, 'ML', false), ('chicken_curry', 'salt', 8, 'G', false), ('chicken_curry', 'coriander_leaves', 10, 'G', false),

('chicken_biryani', 'basmati_rice', 500, 'G', true), ('chicken_biryani', 'chicken', 750, 'G', true), ('chicken_biryani', 'onion', 300, 'G', false),
('chicken_biryani', 'curd', 200, 'G', false), ('chicken_biryani', 'tomato', 100, 'G', false), ('chicken_biryani', 'ginger_garlic_paste', 30, 'G', false),
('chicken_biryani', 'biryani_masala', 15, 'G', false), ('chicken_biryani', 'mint_leaves', 20, 'G', false), ('chicken_biryani', 'coriander_leaves', 20, 'G', false),
('chicken_biryani', 'ghee', 50, 'G', false), ('chicken_biryani', 'saffron', 0.2, 'G', false), ('chicken_biryani', 'milk', 50, 'ML', false),
('chicken_biryani', 'salt', 12, 'G', false), ('chicken_biryani', 'green_chilli', 10, 'G', false),

('egg_curry', 'eggs', 6, 'PCS', true), ('egg_curry', 'onion', 150, 'G', false), ('egg_curry', 'tomato', 150, 'G', false),
('egg_curry', 'ginger_garlic_paste', 15, 'G', false), ('egg_curry', 'turmeric', 2, 'G', false), ('egg_curry', 'red_chilli_powder', 4, 'G', false),
('egg_curry', 'coriander_powder', 5, 'G', false), ('egg_curry', 'garam_masala', 3, 'G', false), ('egg_curry', 'cooking_oil', 30, 'ML', false),
('egg_curry', 'salt', 5, 'G', false), ('egg_curry', 'coriander_leaves', 10, 'G', false),

('masala_omelette', 'eggs', 2, 'PCS', true), ('masala_omelette', 'onion', 30, 'G', false), ('masala_omelette', 'tomato', 30, 'G', false),
('masala_omelette', 'green_chilli', 5, 'G', false), ('masala_omelette', 'coriander_leaves', 5, 'G', false), ('masala_omelette', 'turmeric', 0.5, 'G', false),
('masala_omelette', 'salt', 1, 'G', false), ('masala_omelette', 'cooking_oil', 10, 'ML', false), ('masala_omelette', 'white_bread', 2, 'PCS', false),

('aloo_gobi', 'cauliflower', 500, 'G', true), ('aloo_gobi', 'potato', 300, 'G', true), ('aloo_gobi', 'onion', 100, 'G', false),
('aloo_gobi', 'tomato', 100, 'G', false), ('aloo_gobi', 'ginger', 10, 'G', false), ('aloo_gobi', 'green_chilli', 10, 'G', false),
('aloo_gobi', 'cumin_seeds', 3, 'G', false), ('aloo_gobi', 'turmeric', 3, 'G', false), ('aloo_gobi', 'coriander_powder', 5, 'G', false),
('aloo_gobi', 'garam_masala', 2, 'G', false), ('aloo_gobi', 'cooking_oil', 30, 'ML', false), ('aloo_gobi', 'salt', 6, 'G', false),

('bhindi_masala', 'okra', 400, 'G', true), ('bhindi_masala', 'onion', 150, 'G', false), ('bhindi_masala', 'tomato', 100, 'G', false),
('bhindi_masala', 'amchur', 3, 'G', false), ('bhindi_masala', 'coriander_powder', 5, 'G', false), ('bhindi_masala', 'red_chilli_powder', 3, 'G', false),
('bhindi_masala', 'turmeric', 2, 'G', false), ('bhindi_masala', 'cumin_seeds', 3, 'G', false), ('bhindi_masala', 'cooking_oil', 30, 'ML', false),
('bhindi_masala', 'salt', 5, 'G', false),

('baingan_bharta', 'brinjal', 500, 'G', true), ('baingan_bharta', 'onion', 150, 'G', false), ('baingan_bharta', 'tomato', 150, 'G', false),
('baingan_bharta', 'garlic', 15, 'G', false), ('baingan_bharta', 'green_chilli', 10, 'G', false), ('baingan_bharta', 'ginger', 5, 'G', false),
('baingan_bharta', 'red_chilli_powder', 3, 'G', false), ('baingan_bharta', 'mustard_oil', 30, 'ML', false), ('baingan_bharta', 'salt', 5, 'G', false),
('baingan_bharta', 'coriander_leaves', 10, 'G', false),

('pav_bhaji', 'pav', 8, 'PCS', true), ('pav_bhaji', 'potato', 400, 'G', true), ('pav_bhaji', 'pav_bhaji_masala', 15, 'G', true),
('pav_bhaji', 'cauliflower', 150, 'G', false), ('pav_bhaji', 'green_peas', 100, 'G', false), ('pav_bhaji', 'capsicum', 100, 'G', false),
('pav_bhaji', 'onion', 150, 'G', false), ('pav_bhaji', 'tomato', 300, 'G', false), ('pav_bhaji', 'butter', 80, 'G', false),
('pav_bhaji', 'lemon', 1, 'PCS', false), ('pav_bhaji', 'salt', 6, 'G', false), ('pav_bhaji', 'coriander_leaves', 10, 'G', false),

('moong_dal_khichdi', 'rice', 150, 'G', true), ('moong_dal_khichdi', 'moong_dal', 100, 'G', true), ('moong_dal_khichdi', 'turmeric', 2, 'G', false),
('moong_dal_khichdi', 'cumin_seeds', 3, 'G', false), ('moong_dal_khichdi', 'asafoetida', 0.5, 'G', false), ('moong_dal_khichdi', 'ghee', 20, 'G', false),
('moong_dal_khichdi', 'salt', 6, 'G', false), ('moong_dal_khichdi', 'water', 800, 'ML', false), ('moong_dal_khichdi', 'ginger', 5, 'G', false),

('matar_paneer', 'paneer', 200, 'G', true), ('matar_paneer', 'green_peas', 200, 'G', true), ('matar_paneer', 'onion', 150, 'G', false),
('matar_paneer', 'tomato', 200, 'G', false), ('matar_paneer', 'ginger_garlic_paste', 15, 'G', false), ('matar_paneer', 'red_chilli_powder', 4, 'G', false),
('matar_paneer', 'turmeric', 2, 'G', false), ('matar_paneer', 'coriander_powder', 5, 'G', false), ('matar_paneer', 'garam_masala', 3, 'G', false),
('matar_paneer', 'cooking_oil', 30, 'ML', false), ('matar_paneer', 'salt', 6, 'G', false), ('matar_paneer', 'fresh_cream', 30, 'ML', false),

('lemon_rice', 'rice', 250, 'G', true), ('lemon_rice', 'lemon', 2, 'PCS', true), ('lemon_rice', 'peanuts', 30, 'G', false),
('lemon_rice', 'mustard_seeds', 3, 'G', false), ('lemon_rice', 'chana_dal', 10, 'G', false), ('lemon_rice', 'urad_dal', 10, 'G', false),
('lemon_rice', 'curry_leaves', 5, 'G', false), ('lemon_rice', 'green_chilli', 10, 'G', false), ('lemon_rice', 'turmeric', 2, 'G', false),
('lemon_rice', 'cooking_oil', 20, 'ML', false), ('lemon_rice', 'salt', 5, 'G', false),

('curd_rice', 'rice', 150, 'G', true), ('curd_rice', 'curd', 250, 'G', true), ('curd_rice', 'milk', 50, 'ML', false),
('curd_rice', 'mustard_seeds', 2, 'G', false), ('curd_rice', 'curry_leaves', 3, 'G', false), ('curd_rice', 'green_chilli', 5, 'G', false),
('curd_rice', 'ginger', 5, 'G', false), ('curd_rice', 'cooking_oil', 10, 'ML', false), ('curd_rice', 'salt', 3, 'G', false),

('besan_chilla', 'gram_flour', 150, 'G', true), ('besan_chilla', 'onion', 60, 'G', false), ('besan_chilla', 'tomato', 60, 'G', false),
('besan_chilla', 'green_chilli', 5, 'G', false), ('besan_chilla', 'coriander_leaves', 10, 'G', false), ('besan_chilla', 'carom_seeds', 1, 'G', false),
('besan_chilla', 'turmeric', 1, 'G', false), ('besan_chilla', 'cooking_oil', 15, 'ML', false), ('besan_chilla', 'salt', 3, 'G', false),
('besan_chilla', 'water', 200, 'ML', false),

('suji_halwa', 'semolina', 150, 'G', true), ('suji_halwa', 'ghee', 100, 'G', true), ('suji_halwa', 'sugar', 150, 'G', true),
('suji_halwa', 'water', 400, 'ML', false), ('suji_halwa', 'green_cardamom', 1, 'G', false), ('suji_halwa', 'cashews', 20, 'G', false),
('suji_halwa', 'raisins', 15, 'G', false),

('rice_kheer', 'milk', 1000, 'ML', true), ('rice_kheer', 'rice', 60, 'G', true), ('rice_kheer', 'sugar', 100, 'G', true),
('rice_kheer', 'green_cardamom', 1, 'G', false), ('rice_kheer', 'almonds', 15, 'G', false), ('rice_kheer', 'cashews', 15, 'G', false),
('rice_kheer', 'saffron', 0.1, 'G', false),

('masala_chai', 'tea_leaves', 6, 'G', true), ('masala_chai', 'milk', 200, 'ML', true), ('masala_chai', 'water', 200, 'ML', false),
('masala_chai', 'sugar', 15, 'G', false), ('masala_chai', 'ginger', 5, 'G', false), ('masala_chai', 'green_cardamom', 1, 'G', false),

('jeera_aloo', 'potato', 500, 'G', true), ('jeera_aloo', 'cumin_seeds', 5, 'G', true), ('jeera_aloo', 'green_chilli', 5, 'G', false),
('jeera_aloo', 'turmeric', 2, 'G', false), ('jeera_aloo', 'red_chilli_powder', 2, 'G', false), ('jeera_aloo', 'amchur', 2, 'G', false),
('jeera_aloo', 'cooking_oil', 25, 'ML', false), ('jeera_aloo', 'salt', 5, 'G', false), ('jeera_aloo', 'coriander_leaves', 5, 'G', false),

('mutton_rogan_josh', 'mutton', 750, 'G', true), ('mutton_rogan_josh', 'curd', 200, 'G', false), ('mutton_rogan_josh', 'onion', 150, 'G', false),
('mutton_rogan_josh', 'kashmiri_chilli_powder', 10, 'G', false), ('mutton_rogan_josh', 'fennel_seeds', 5, 'G', false), ('mutton_rogan_josh', 'ginger', 15, 'G', false),
('mutton_rogan_josh', 'garlic', 15, 'G', false), ('mutton_rogan_josh', 'garam_masala', 4, 'G', false), ('mutton_rogan_josh', 'bay_leaf', 1, 'G', false),
('mutton_rogan_josh', 'cloves', 1, 'G', false), ('mutton_rogan_josh', 'green_cardamom', 2, 'G', false), ('mutton_rogan_josh', 'mustard_oil', 50, 'ML', false),
('mutton_rogan_josh', 'salt', 8, 'G', false),

('fish_curry', 'fish', 500, 'G', true), ('fish_curry', 'coconut_milk', 200, 'ML', true), ('fish_curry', 'onion', 150, 'G', false),
('fish_curry', 'tomato', 100, 'G', false), ('fish_curry', 'tamarind', 15, 'G', false), ('fish_curry', 'ginger_garlic_paste', 15, 'G', false),
('fish_curry', 'turmeric', 3, 'G', false), ('fish_curry', 'red_chilli_powder', 5, 'G', false), ('fish_curry', 'coriander_powder', 5, 'G', false),
('fish_curry', 'curry_leaves', 5, 'G', false), ('fish_curry', 'coconut_oil', 30, 'ML', false), ('fish_curry', 'salt', 6, 'G', false),

('butter_chicken', 'chicken_breast', 500, 'G', true), ('butter_chicken', 'tomato', 400, 'G', true), ('butter_chicken', 'curd', 100, 'G', false),
('butter_chicken', 'butter', 50, 'G', false), ('butter_chicken', 'fresh_cream', 100, 'ML', false), ('butter_chicken', 'ginger_garlic_paste', 20, 'G', false),
('butter_chicken', 'kashmiri_chilli_powder', 8, 'G', false), ('butter_chicken', 'garam_masala', 4, 'G', false), ('butter_chicken', 'kasuri_methi', 2, 'G', false),
('butter_chicken', 'honey', 10, 'G', false), ('butter_chicken', 'salt', 8, 'G', false), ('butter_chicken', 'cashews', 30, 'G', false),

('dal_makhani', 'whole_urad', 200, 'G', true), ('dal_makhani', 'rajma', 50, 'G', false), ('dal_makhani', 'butter', 50, 'G', false),
('dal_makhani', 'fresh_cream', 100, 'ML', false), ('dal_makhani', 'tomato', 200, 'G', false), ('dal_makhani', 'ginger_garlic_paste', 15, 'G', false),
('dal_makhani', 'red_chilli_powder', 4, 'G', false), ('dal_makhani', 'garam_masala', 3, 'G', false), ('dal_makhani', 'kasuri_methi', 2, 'G', false),
('dal_makhani', 'salt', 8, 'G', false),

('sabudana_khichdi', 'sabudana', 200, 'G', true), ('sabudana_khichdi', 'peanuts', 60, 'G', true), ('sabudana_khichdi', 'potato', 150, 'G', false),
('sabudana_khichdi', 'green_chilli', 10, 'G', false), ('sabudana_khichdi', 'cumin_seeds', 3, 'G', false), ('sabudana_khichdi', 'ghee', 20, 'G', false),
('sabudana_khichdi', 'lemon', 1, 'PCS', false), ('sabudana_khichdi', 'sugar', 5, 'G', false), ('sabudana_khichdi', 'salt', 4, 'G', false),
('sabudana_khichdi', 'coriander_leaves', 5, 'G', false),

('methi_thepla', 'wheat_flour', 250, 'G', true), ('methi_thepla', 'fenugreek_leaves', 100, 'G', true), ('methi_thepla', 'gram_flour', 30, 'G', false),
('methi_thepla', 'curd', 60, 'G', false), ('methi_thepla', 'turmeric', 2, 'G', false), ('methi_thepla', 'red_chilli_powder', 3, 'G', false),
('methi_thepla', 'carom_seeds', 1, 'G', false), ('methi_thepla', 'cooking_oil', 30, 'ML', false), ('methi_thepla', 'salt', 5, 'G', false),

('egg_bhurji', 'eggs', 4, 'PCS', true), ('egg_bhurji', 'onion', 80, 'G', false), ('egg_bhurji', 'tomato', 80, 'G', false),
('egg_bhurji', 'green_chilli', 5, 'G', false), ('egg_bhurji', 'turmeric', 1, 'G', false), ('egg_bhurji', 'red_chilli_powder', 2, 'G', false),
('egg_bhurji', 'pav_bhaji_masala', 2, 'G', false), ('egg_bhurji', 'butter', 15, 'G', false), ('egg_bhurji', 'salt', 2, 'G', false),
('egg_bhurji', 'coriander_leaves', 5, 'G', false), ('egg_bhurji', 'pav', 4, 'PCS', false),

('tomato_rasam', 'tomato', 250, 'G', true), ('tomato_rasam', 'rasam_powder', 8, 'G', true), ('tomato_rasam', 'toor_dal', 50, 'G', false),
('tomato_rasam', 'tamarind', 10, 'G', false), ('tomato_rasam', 'garlic', 10, 'G', false), ('tomato_rasam', 'mustard_seeds', 2, 'G', false),
('tomato_rasam', 'cumin_seeds', 2, 'G', false), ('tomato_rasam', 'curry_leaves', 5, 'G', false), ('tomato_rasam', 'asafoetida', 0.5, 'G', false),
('tomato_rasam', 'cooking_oil', 10, 'ML', false), ('tomato_rasam', 'salt', 5, 'G', false), ('tomato_rasam', 'water', 600, 'ML', false),
('tomato_rasam', 'coriander_leaves', 5, 'G', false),

('veg_korma', 'cashews', 50, 'G', true), ('veg_korma', 'potato', 150, 'G', true), ('veg_korma', 'carrot', 100, 'G', false),
('veg_korma', 'french_beans', 100, 'G', false), ('veg_korma', 'green_peas', 100, 'G', false), ('veg_korma', 'cauliflower', 150, 'G', false),
('veg_korma', 'curd', 100, 'G', false), ('veg_korma', 'onion', 150, 'G', false), ('veg_korma', 'ginger_garlic_paste', 15, 'G', false),
('veg_korma', 'garam_masala', 4, 'G', false), ('veg_korma', 'coriander_powder', 4, 'G', false), ('veg_korma', 'cooking_oil', 30, 'ML', false),
('veg_korma', 'salt', 6, 'G', false),

('tandoori_chicken', 'chicken', 800, 'G', true), ('tandoori_chicken', 'curd', 200, 'G', true), ('tandoori_chicken', 'tandoori_masala', 15, 'G', true),
('tandoori_chicken', 'ginger_garlic_paste', 20, 'G', false), ('tandoori_chicken', 'lemon', 1, 'PCS', false), ('tandoori_chicken', 'kashmiri_chilli_powder', 5, 'G', false),
('tandoori_chicken', 'mustard_oil', 20, 'ML', false), ('tandoori_chicken', 'salt', 8, 'G', false), ('tandoori_chicken', 'onion', 100, 'G', false),

('veg_hakka_noodles', 'hakka_noodles', 200, 'G', true), ('veg_hakka_noodles', 'cabbage', 150, 'G', false), ('veg_hakka_noodles', 'carrot', 80, 'G', false),
('veg_hakka_noodles', 'capsicum', 80, 'G', false), ('veg_hakka_noodles', 'spring_onion', 30, 'G', false), ('veg_hakka_noodles', 'garlic', 10, 'G', false),
('veg_hakka_noodles', 'soy_sauce', 20, 'ML', false), ('veg_hakka_noodles', 'vinegar', 10, 'ML', false), ('veg_hakka_noodles', 'green_chilli_sauce', 15, 'ML', false),
('veg_hakka_noodles', 'black_pepper', 2, 'G', false), ('veg_hakka_noodles', 'cooking_oil', 30, 'ML', false), ('veg_hakka_noodles', 'salt', 4, 'G', false),

('veg_fried_rice', 'rice', 250, 'G', true), ('veg_fried_rice', 'carrot', 80, 'G', false), ('veg_fried_rice', 'french_beans', 60, 'G', false),
('veg_fried_rice', 'cabbage', 80, 'G', false), ('veg_fried_rice', 'spring_onion', 30, 'G', false), ('veg_fried_rice', 'garlic', 10, 'G', false),
('veg_fried_rice', 'soy_sauce', 15, 'ML', false), ('veg_fried_rice', 'vinegar', 5, 'ML', false), ('veg_fried_rice', 'black_pepper', 2, 'G', false),
('veg_fried_rice', 'cooking_oil', 30, 'ML', false), ('veg_fried_rice', 'salt', 4, 'G', false),

('chilli_paneer', 'paneer', 250, 'G', true), ('chilli_paneer', 'capsicum', 120, 'G', true), ('chilli_paneer', 'onion', 100, 'G', false),
('chilli_paneer', 'cornflour', 30, 'G', false), ('chilli_paneer', 'all_purpose_flour', 20, 'G', false), ('chilli_paneer', 'garlic', 15, 'G', false),
('chilli_paneer', 'ginger', 10, 'G', false), ('chilli_paneer', 'green_chilli', 10, 'G', false), ('chilli_paneer', 'soy_sauce', 15, 'ML', false),
('chilli_paneer', 'red_chilli_sauce', 15, 'ML', false), ('chilli_paneer', 'vinegar', 10, 'ML', false), ('chilli_paneer', 'tomato_ketchup', 15, 'G', false),
('chilli_paneer', 'spring_onion', 20, 'G', false), ('chilli_paneer', 'cooking_oil', 60, 'ML', false), ('chilli_paneer', 'salt', 3, 'G', false),

('gobi_manchurian', 'cauliflower', 400, 'G', true), ('gobi_manchurian', 'cornflour', 40, 'G', true), ('gobi_manchurian', 'all_purpose_flour', 40, 'G', false),
('gobi_manchurian', 'garlic', 15, 'G', false), ('gobi_manchurian', 'ginger', 10, 'G', false), ('gobi_manchurian', 'green_chilli', 10, 'G', false),
('gobi_manchurian', 'spring_onion', 30, 'G', false), ('gobi_manchurian', 'soy_sauce', 15, 'ML', false), ('gobi_manchurian', 'tomato_ketchup', 20, 'G', false),
('gobi_manchurian', 'red_chilli_sauce', 10, 'ML', false), ('gobi_manchurian', 'vinegar', 10, 'ML', false), ('gobi_manchurian', 'cooking_oil', 200, 'ML', false),
('gobi_manchurian', 'salt', 4, 'G', false),

('chicken_fried_rice', 'rice', 250, 'G', true), ('chicken_fried_rice', 'chicken_breast', 200, 'G', true), ('chicken_fried_rice', 'eggs', 2, 'PCS', false),
('chicken_fried_rice', 'carrot', 60, 'G', false), ('chicken_fried_rice', 'spring_onion', 30, 'G', false), ('chicken_fried_rice', 'garlic', 10, 'G', false),
('chicken_fried_rice', 'soy_sauce', 20, 'ML', false), ('chicken_fried_rice', 'black_pepper', 2, 'G', false), ('chicken_fried_rice', 'cooking_oil', 30, 'ML', false),
('chicken_fried_rice', 'salt', 4, 'G', false),

('schezwan_noodles', 'hakka_noodles', 200, 'G', true), ('schezwan_noodles', 'schezwan_sauce', 50, 'G', true), ('schezwan_noodles', 'cabbage', 100, 'G', false),
('schezwan_noodles', 'capsicum', 80, 'G', false), ('schezwan_noodles', 'carrot', 60, 'G', false), ('schezwan_noodles', 'spring_onion', 30, 'G', false),
('schezwan_noodles', 'garlic', 10, 'G', false), ('schezwan_noodles', 'soy_sauce', 10, 'ML', false), ('schezwan_noodles', 'vinegar', 5, 'ML', false),
('schezwan_noodles', 'cooking_oil', 30, 'ML', false), ('schezwan_noodles', 'salt', 3, 'G', false),

('hot_and_sour_soup', 'cornflour', 15, 'G', true), ('hot_and_sour_soup', 'vinegar', 15, 'ML', true), ('hot_and_sour_soup', 'cabbage', 80, 'G', false),
('hot_and_sour_soup', 'carrot', 60, 'G', false), ('hot_and_sour_soup', 'french_beans', 50, 'G', false), ('hot_and_sour_soup', 'mushroom', 80, 'G', false),
('hot_and_sour_soup', 'garlic', 10, 'G', false), ('hot_and_sour_soup', 'ginger', 5, 'G', false), ('hot_and_sour_soup', 'soy_sauce', 20, 'ML', false),
('hot_and_sour_soup', 'black_pepper', 2, 'G', false), ('hot_and_sour_soup', 'red_chilli_sauce', 10, 'ML', false), ('hot_and_sour_soup', 'water', 750, 'ML', false),
('hot_and_sour_soup', 'spring_onion', 20, 'G', false), ('hot_and_sour_soup', 'cooking_oil', 10, 'ML', false), ('hot_and_sour_soup', 'salt', 4, 'G', false),

('penne_arrabbiata', 'penne_pasta', 200, 'G', true), ('penne_arrabbiata', 'pasta_sauce', 250, 'G', true), ('penne_arrabbiata', 'garlic', 10, 'G', false),
('penne_arrabbiata', 'chilli_flakes', 2, 'G', false), ('penne_arrabbiata', 'olive_oil', 20, 'ML', false), ('penne_arrabbiata', 'basil_leaves', 5, 'G', false),
('penne_arrabbiata', 'salt', 5, 'G', false),

('white_sauce_pasta', 'macaroni', 200, 'G', true), ('white_sauce_pasta', 'milk', 400, 'ML', true), ('white_sauce_pasta', 'butter', 30, 'G', true),
('white_sauce_pasta', 'all_purpose_flour', 25, 'G', false), ('white_sauce_pasta', 'cheese', 50, 'G', false), ('white_sauce_pasta', 'sweet_corn', 80, 'G', false),
('white_sauce_pasta', 'capsicum', 80, 'G', false), ('white_sauce_pasta', 'mixed_herbs', 2, 'G', false), ('white_sauce_pasta', 'black_pepper', 2, 'G', false),
('white_sauce_pasta', 'salt', 4, 'G', false),

('margherita_pizza', 'pizza_base', 1, 'PCS', true), ('margherita_pizza', 'mozzarella', 150, 'G', true), ('margherita_pizza', 'pizza_sauce', 80, 'G', true),
('margherita_pizza', 'tomato', 80, 'G', false), ('margherita_pizza', 'basil_leaves', 5, 'G', false), ('margherita_pizza', 'olive_oil', 10, 'ML', false),
('margherita_pizza', 'oregano', 2, 'G', false),

('mushroom_risotto', 'arborio_rice', 250, 'G', true), ('mushroom_risotto', 'mushroom', 250, 'G', true), ('mushroom_risotto', 'onion', 80, 'G', false),
('mushroom_risotto', 'garlic', 10, 'G', false), ('mushroom_risotto', 'butter', 30, 'G', false), ('mushroom_risotto', 'parmesan', 40, 'G', false),
('mushroom_risotto', 'olive_oil', 20, 'ML', false), ('mushroom_risotto', 'black_pepper', 2, 'G', false), ('mushroom_risotto', 'salt', 4, 'G', false),
('mushroom_risotto', 'water', 900, 'ML', false),

('spaghetti_aglio_olio', 'spaghetti', 200, 'G', true), ('spaghetti_aglio_olio', 'garlic', 25, 'G', true), ('spaghetti_aglio_olio', 'olive_oil', 50, 'ML', true),
('spaghetti_aglio_olio', 'chilli_flakes', 2, 'G', false), ('spaghetti_aglio_olio', 'parsley', 5, 'G', false), ('spaghetti_aglio_olio', 'salt', 5, 'G', false),

('pesto_pasta', 'fusilli_pasta', 200, 'G', true), ('pesto_pasta', 'pesto', 80, 'G', true), ('pesto_pasta', 'cherry_tomato', 100, 'G', false),
('pesto_pasta', 'parmesan', 20, 'G', false), ('pesto_pasta', 'olive_oil', 10, 'ML', false), ('pesto_pasta', 'salt', 4, 'G', false),

('vegetable_lasagne', 'lasagne_sheets', 250, 'G', true), ('vegetable_lasagne', 'mozzarella', 200, 'G', true), ('vegetable_lasagne', 'pasta_sauce', 400, 'G', true),
('vegetable_lasagne', 'zucchini', 150, 'G', false), ('vegetable_lasagne', 'mushroom', 150, 'G', false), ('vegetable_lasagne', 'spinach', 150, 'G', false),
('vegetable_lasagne', 'milk', 400, 'ML', false), ('vegetable_lasagne', 'butter', 30, 'G', false), ('vegetable_lasagne', 'all_purpose_flour', 30, 'G', false),
('vegetable_lasagne', 'parmesan', 30, 'G', false), ('vegetable_lasagne', 'oregano', 2, 'G', false), ('vegetable_lasagne', 'salt', 5, 'G', false),

('veg_tacos', 'taco_shells', 6, 'PCS', true), ('veg_tacos', 'refried_beans', 200, 'G', true), ('veg_tacos', 'onion', 80, 'G', false),
('veg_tacos', 'tomato', 100, 'G', false), ('veg_tacos', 'lettuce', 60, 'G', false), ('veg_tacos', 'cheese', 60, 'G', false),
('veg_tacos', 'sour_cream', 60, 'G', false), ('veg_tacos', 'taco_seasoning', 10, 'G', false), ('veg_tacos', 'cooking_oil', 15, 'ML', false),
('veg_tacos', 'salt', 3, 'G', false),

('burrito_bowl', 'rice', 150, 'G', true), ('burrito_bowl', 'black_beans', 100, 'G', true), ('burrito_bowl', 'sweet_corn', 80, 'G', false),
('burrito_bowl', 'tomato', 100, 'G', false), ('burrito_bowl', 'onion', 50, 'G', false), ('burrito_bowl', 'avocado', 1, 'PCS', false),
('burrito_bowl', 'lemon', 1, 'PCS', false), ('burrito_bowl', 'salsa', 60, 'G', false), ('burrito_bowl', 'sour_cream', 50, 'G', false),
('burrito_bowl', 'cumin_powder', 2, 'G', false), ('burrito_bowl', 'coriander_leaves', 10, 'G', false), ('burrito_bowl', 'salt', 3, 'G', false),

('chicken_quesadilla', 'flour_tortillas', 4, 'PCS', true), ('chicken_quesadilla', 'chicken_breast', 200, 'G', true), ('chicken_quesadilla', 'cheese', 100, 'G', true),
('chicken_quesadilla', 'capsicum', 80, 'G', false), ('chicken_quesadilla', 'onion', 60, 'G', false), ('chicken_quesadilla', 'taco_seasoning', 8, 'G', false),
('chicken_quesadilla', 'butter', 15, 'G', false), ('chicken_quesadilla', 'salsa', 40, 'G', false), ('chicken_quesadilla', 'salt', 2, 'G', false),

('guacamole_nachos', 'avocado', 2, 'PCS', true), ('guacamole_nachos', 'nachos', 150, 'G', true), ('guacamole_nachos', 'onion', 40, 'G', false),
('guacamole_nachos', 'tomato', 60, 'G', false), ('guacamole_nachos', 'jalapeno', 15, 'G', false), ('guacamole_nachos', 'lemon', 1, 'PCS', false),
('guacamole_nachos', 'coriander_leaves', 5, 'G', false), ('guacamole_nachos', 'salt', 2, 'G', false),

('mexican_rice', 'rice', 250, 'G', true), ('mexican_rice', 'tomato_puree', 150, 'G', true), ('mexican_rice', 'onion', 60, 'G', false),
('mexican_rice', 'garlic', 10, 'G', false), ('mexican_rice', 'capsicum', 60, 'G', false), ('mexican_rice', 'sweet_corn', 60, 'G', false),
('mexican_rice', 'cumin_powder', 2, 'G', false), ('mexican_rice', 'paprika', 2, 'G', false), ('mexican_rice', 'cooking_oil', 20, 'ML', false),
('mexican_rice', 'salt', 5, 'G', false), ('mexican_rice', 'water', 400, 'ML', false),

('veg_cheese_sandwich', 'white_bread', 4, 'PCS', true), ('veg_cheese_sandwich', 'butter', 20, 'G', false), ('veg_cheese_sandwich', 'cucumber', 80, 'G', false),
('veg_cheese_sandwich', 'tomato', 80, 'G', false), ('veg_cheese_sandwich', 'onion', 40, 'G', false), ('veg_cheese_sandwich', 'potato', 100, 'G', false),
('veg_cheese_sandwich', 'cheese', 40, 'G', false), ('veg_cheese_sandwich', 'black_pepper', 1, 'G', false), ('veg_cheese_sandwich', 'salt', 1, 'G', false),

('french_toast', 'white_bread', 4, 'PCS', true), ('french_toast', 'eggs', 2, 'PCS', true), ('french_toast', 'milk', 100, 'ML', false),
('french_toast', 'sugar', 15, 'G', false), ('french_toast', 'cinnamon', 1, 'G', false), ('french_toast', 'butter', 20, 'G', false),
('french_toast', 'honey', 20, 'G', false),

('pancakes', 'all_purpose_flour', 200, 'G', true), ('pancakes', 'milk', 300, 'ML', true), ('pancakes', 'eggs', 1, 'PCS', false),
('pancakes', 'sugar', 25, 'G', false), ('pancakes', 'baking_powder', 8, 'G', false), ('pancakes', 'butter', 30, 'G', false),
('pancakes', 'honey', 40, 'G', false), ('pancakes', 'salt', 1, 'G', false),

('tomato_soup', 'tomato', 600, 'G', true), ('tomato_soup', 'onion', 60, 'G', false), ('tomato_soup', 'garlic', 10, 'G', false),
('tomato_soup', 'butter', 20, 'G', false), ('tomato_soup', 'fresh_cream', 40, 'ML', false), ('tomato_soup', 'sugar', 5, 'G', false),
('tomato_soup', 'black_pepper', 2, 'G', false), ('tomato_soup', 'salt', 4, 'G', false), ('tomato_soup', 'water', 300, 'ML', false),
('tomato_soup', 'basil_leaves', 3, 'G', false),

('grilled_chicken_salad', 'chicken_breast', 300, 'G', true), ('grilled_chicken_salad', 'lettuce', 150, 'G', true), ('grilled_chicken_salad', 'cucumber', 100, 'G', false),
('grilled_chicken_salad', 'cherry_tomato', 100, 'G', false), ('grilled_chicken_salad', 'olive_oil', 20, 'ML', false), ('grilled_chicken_salad', 'lemon', 1, 'PCS', false),
('grilled_chicken_salad', 'mixed_herbs', 2, 'G', false), ('grilled_chicken_salad', 'black_pepper', 2, 'G', false), ('grilled_chicken_salad', 'salt', 3, 'G', false),
('grilled_chicken_salad', 'honey', 10, 'G', false),

('overnight_oats', 'oats', 60, 'G', true), ('overnight_oats', 'milk', 150, 'ML', true), ('overnight_oats', 'curd', 50, 'G', false),
('overnight_oats', 'honey', 15, 'G', false), ('overnight_oats', 'banana', 1, 'PCS', false), ('overnight_oats', 'almonds', 10, 'G', false),

('kung_pao_chicken', 'chicken_breast', 400, 'G', true), ('kung_pao_chicken', 'soy_sauce', 40, 'ML', false), ('kung_pao_chicken', 'cornflour', 15, 'G', false),
('kung_pao_chicken', 'vinegar', 15, 'ML', false), ('kung_pao_chicken', 'sugar', 12, 'G', false), ('kung_pao_chicken', 'dry_red_chilli', 8, 'G', false),
('kung_pao_chicken', 'peanuts', 50, 'G', true), ('kung_pao_chicken', 'capsicum', 120, 'G', false), ('kung_pao_chicken', 'spring_onion', 50, 'G', false),
('kung_pao_chicken', 'garlic', 12, 'G', false), ('kung_pao_chicken', 'ginger', 10, 'G', false), ('kung_pao_chicken', 'cooking_oil', 30, 'ML', false),

('mapo_tofu', 'tofu', 400, 'G', true), ('mapo_tofu', 'gochujang', 30, 'G', false), ('mapo_tofu', 'red_chilli_powder', 4, 'G', false),
('mapo_tofu', 'soy_sauce', 25, 'ML', false), ('mapo_tofu', 'garlic', 15, 'G', false), ('mapo_tofu', 'ginger', 10, 'G', false),
('mapo_tofu', 'spring_onion', 40, 'G', false), ('mapo_tofu', 'mushroom', 120, 'G', false), ('mapo_tofu', 'cornflour', 10, 'G', false),
('mapo_tofu', 'sesame_oil', 10, 'ML', false), ('mapo_tofu', 'cooking_oil', 20, 'ML', false), ('mapo_tofu', 'vegetable_stock', 250, 'ML', false),
('mapo_tofu', 'black_pepper', 2, 'G', false),

('egg_drop_soup', 'eggs', 2, 'PCS', true), ('egg_drop_soup', 'vegetable_stock', 700, 'ML', true), ('egg_drop_soup', 'cornflour', 15, 'G', false),
('egg_drop_soup', 'ginger', 5, 'G', false), ('egg_drop_soup', 'soy_sauce', 10, 'ML', false), ('egg_drop_soup', 'white_pepper', 1, 'G', false),
('egg_drop_soup', 'spring_onion', 20, 'G', false), ('egg_drop_soup', 'sesame_oil', 5, 'ML', false), ('egg_drop_soup', 'sweet_corn', 60, 'G', false),
('egg_drop_soup', 'salt', 3, 'G', false),

('vegetable_spring_rolls', 'spring_roll_wrappers', 12, 'PCS', true), ('vegetable_spring_rolls', 'cabbage', 200, 'G', true), ('vegetable_spring_rolls', 'carrot', 120, 'G', false),
('vegetable_spring_rolls', 'french_beans', 60, 'G', false), ('vegetable_spring_rolls', 'glass_noodles', 40, 'G', false), ('vegetable_spring_rolls', 'spring_onion', 40, 'G', false),
('vegetable_spring_rolls', 'garlic', 8, 'G', false), ('vegetable_spring_rolls', 'soy_sauce', 20, 'ML', false), ('vegetable_spring_rolls', 'cornflour', 10, 'G', false),
('vegetable_spring_rolls', 'cooking_oil', 60, 'ML', false), ('vegetable_spring_rolls', 'red_chilli_sauce', 40, 'ML', false), ('vegetable_spring_rolls', 'black_pepper', 2, 'G', false),

('chicken_chow_mein', 'hakka_noodles', 250, 'G', true), ('chicken_chow_mein', 'chicken_breast', 250, 'G', true), ('chicken_chow_mein', 'cabbage', 120, 'G', false),
('chicken_chow_mein', 'carrot', 80, 'G', false), ('chicken_chow_mein', 'bean_sprouts', 100, 'G', false), ('chicken_chow_mein', 'spring_onion', 40, 'G', false),
('chicken_chow_mein', 'garlic', 10, 'G', false), ('chicken_chow_mein', 'soy_sauce', 35, 'ML', false), ('chicken_chow_mein', 'oyster_sauce', 20, 'ML', false),
('chicken_chow_mein', 'sesame_oil', 8, 'ML', false), ('chicken_chow_mein', 'cooking_oil', 25, 'ML', false), ('chicken_chow_mein', 'black_pepper', 2, 'G', false),

('sweet_and_sour_chicken', 'chicken_breast', 500, 'G', true), ('sweet_and_sour_chicken', 'cornflour', 60, 'G', false), ('sweet_and_sour_chicken', 'eggs', 1, 'PCS', false),
('sweet_and_sour_chicken', 'capsicum', 120, 'G', false), ('sweet_and_sour_chicken', 'red_bell_pepper', 100, 'G', false), ('sweet_and_sour_chicken', 'onion', 100, 'G', false),
('sweet_and_sour_chicken', 'pineapple', 0.25, 'PCS', false), ('sweet_and_sour_chicken', 'tomato_ketchup', 80, 'G', false), ('sweet_and_sour_chicken', 'vinegar', 40, 'ML', false),
('sweet_and_sour_chicken', 'sugar', 35, 'G', false), ('sweet_and_sour_chicken', 'soy_sauce', 20, 'ML', false), ('sweet_and_sour_chicken', 'cooking_oil', 60, 'ML', false),
('sweet_and_sour_chicken', 'garlic', 8, 'G', false),

('steamed_fish_ginger', 'fish', 400, 'G', true), ('steamed_fish_ginger', 'ginger', 25, 'G', true), ('steamed_fish_ginger', 'spring_onion', 50, 'G', false),
('steamed_fish_ginger', 'soy_sauce', 35, 'ML', false), ('steamed_fish_ginger', 'sesame_oil', 10, 'ML', false), ('steamed_fish_ginger', 'cooking_oil', 15, 'ML', false),
('steamed_fish_ginger', 'sugar', 4, 'G', false), ('steamed_fish_ginger', 'coriander_leaves', 10, 'G', false), ('steamed_fish_ginger', 'white_pepper', 1, 'G', false),

('tomato_egg_stir_fry', 'eggs', 4, 'PCS', true), ('tomato_egg_stir_fry', 'tomato', 350, 'G', true), ('tomato_egg_stir_fry', 'spring_onion', 30, 'G', false),
('tomato_egg_stir_fry', 'garlic', 6, 'G', false), ('tomato_egg_stir_fry', 'sugar', 8, 'G', false), ('tomato_egg_stir_fry', 'soy_sauce', 10, 'ML', false),
('tomato_egg_stir_fry', 'cornflour', 5, 'G', false), ('tomato_egg_stir_fry', 'cooking_oil', 25, 'ML', false), ('tomato_egg_stir_fry', 'salt', 3, 'G', false),
('tomato_egg_stir_fry', 'rice', 150, 'G', false),

('chicken_teriyaki', 'chicken_breast', 450, 'G', true), ('chicken_teriyaki', 'soy_sauce', 60, 'ML', true), ('chicken_teriyaki', 'honey', 30, 'G', false),
('chicken_teriyaki', 'vinegar', 15, 'ML', false), ('chicken_teriyaki', 'ginger', 10, 'G', false), ('chicken_teriyaki', 'garlic', 8, 'G', false),
('chicken_teriyaki', 'cornflour', 6, 'G', false), ('chicken_teriyaki', 'sesame_seeds', 6, 'G', false), ('chicken_teriyaki', 'spring_onion', 20, 'G', false),
('chicken_teriyaki', 'cooking_oil', 20, 'ML', false), ('chicken_teriyaki', 'sushi_rice', 240, 'G', false), ('chicken_teriyaki', 'broccoli', 200, 'G', false),

('miso_soup', 'miso_paste', 60, 'G', true), ('miso_soup', 'tofu', 200, 'G', true), ('miso_soup', 'nori', 2, 'PCS', false),
('miso_soup', 'spring_onion', 30, 'G', false), ('miso_soup', 'mushroom', 80, 'G', false), ('miso_soup', 'vegetable_stock', 900, 'ML', false),
('miso_soup', 'ginger', 5, 'G', false),

('vegetable_sushi_rolls', 'sushi_rice', 300, 'G', true), ('vegetable_sushi_rolls', 'nori', 5, 'PCS', true), ('vegetable_sushi_rolls', 'cucumber', 150, 'G', false),
('vegetable_sushi_rolls', 'carrot', 80, 'G', false), ('vegetable_sushi_rolls', 'avocado', 1, 'PCS', false), ('vegetable_sushi_rolls', 'vinegar', 40, 'ML', false),
('vegetable_sushi_rolls', 'sugar', 15, 'G', false), ('vegetable_sushi_rolls', 'salt', 4, 'G', false), ('vegetable_sushi_rolls', 'sesame_seeds', 10, 'G', false),
('vegetable_sushi_rolls', 'soy_sauce', 40, 'ML', false), ('vegetable_sushi_rolls', 'ginger', 15, 'G', false),

('chicken_katsu_curry', 'chicken_breast', 500, 'G', true), ('chicken_katsu_curry', 'breadcrumbs', 100, 'G', false), ('chicken_katsu_curry', 'eggs', 1, 'PCS', false),
('chicken_katsu_curry', 'all_purpose_flour', 60, 'G', false), ('chicken_katsu_curry', 'curry_powder', 15, 'G', true), ('chicken_katsu_curry', 'onion', 200, 'G', false),
('chicken_katsu_curry', 'carrot', 150, 'G', false), ('chicken_katsu_curry', 'potato', 200, 'G', false), ('chicken_katsu_curry', 'garlic', 10, 'G', false),
('chicken_katsu_curry', 'ginger', 10, 'G', false), ('chicken_katsu_curry', 'honey', 15, 'G', false), ('chicken_katsu_curry', 'soy_sauce', 20, 'ML', false),
('chicken_katsu_curry', 'vegetable_stock', 600, 'ML', false), ('chicken_katsu_curry', 'cooking_oil', 70, 'ML', false), ('chicken_katsu_curry', 'sushi_rice', 320, 'G', false),

('okonomiyaki', 'cabbage', 300, 'G', true), ('okonomiyaki', 'all_purpose_flour', 120, 'G', true), ('okonomiyaki', 'eggs', 2, 'PCS', true),
('okonomiyaki', 'spring_onion', 50, 'G', false), ('okonomiyaki', 'soy_sauce', 15, 'ML', false), ('okonomiyaki', 'tomato_ketchup', 40, 'G', false),
('okonomiyaki', 'honey', 8, 'G', false), ('okonomiyaki', 'mayonnaise', 30, 'G', false), ('okonomiyaki', 'nori', 1, 'PCS', false),
('okonomiyaki', 'cooking_oil', 25, 'ML', false), ('okonomiyaki', 'water', 120, 'ML', false),

('oyakodon', 'chicken_breast', 250, 'G', true), ('oyakodon', 'eggs', 3, 'PCS', true), ('oyakodon', 'onion', 150, 'G', false),
('oyakodon', 'soy_sauce', 40, 'ML', false), ('oyakodon', 'sugar', 12, 'G', false), ('oyakodon', 'vegetable_stock', 200, 'ML', false),
('oyakodon', 'spring_onion', 20, 'G', false), ('oyakodon', 'sushi_rice', 180, 'G', true), ('oyakodon', 'nori', 1, 'PCS', false),

('vegetable_tempura', 'sweet_potato', 200, 'G', true), ('vegetable_tempura', 'zucchini', 150, 'G', false), ('vegetable_tempura', 'brinjal', 150, 'G', false),
('vegetable_tempura', 'mushroom', 100, 'G', false), ('vegetable_tempura', 'all_purpose_flour', 130, 'G', true), ('vegetable_tempura', 'cornflour', 30, 'G', false),
('vegetable_tempura', 'eggs', 1, 'PCS', false), ('vegetable_tempura', 'soda_water', 180, 'ML', false), ('vegetable_tempura', 'soy_sauce', 40, 'ML', false),
('vegetable_tempura', 'ginger', 10, 'G', false), ('vegetable_tempura', 'radish', 80, 'G', false), ('vegetable_tempura', 'cooking_oil', 70, 'ML', false),

('bibimbap', 'sushi_rice', 200, 'G', true), ('bibimbap', 'eggs', 2, 'PCS', true), ('bibimbap', 'gochujang', 40, 'G', true),
('bibimbap', 'spinach', 150, 'G', false), ('bibimbap', 'carrot', 100, 'G', false), ('bibimbap', 'bean_sprouts', 120, 'G', false),
('bibimbap', 'mushroom', 120, 'G', false), ('bibimbap', 'cucumber', 80, 'G', false), ('bibimbap', 'garlic', 8, 'G', false),
('bibimbap', 'soy_sauce', 20, 'ML', false), ('bibimbap', 'sesame_oil', 15, 'ML', false), ('bibimbap', 'sesame_seeds', 6, 'G', false),
('bibimbap', 'cooking_oil', 15, 'ML', false), ('bibimbap', 'sugar', 5, 'G', false),

('kimchi_fried_rice', 'rice', 180, 'G', true), ('kimchi_fried_rice', 'kimchi', 200, 'G', true), ('kimchi_fried_rice', 'eggs', 2, 'PCS', false),
('kimchi_fried_rice', 'gochujang', 20, 'G', false), ('kimchi_fried_rice', 'spring_onion', 30, 'G', false), ('kimchi_fried_rice', 'garlic', 6, 'G', false),
('kimchi_fried_rice', 'soy_sauce', 10, 'ML', false), ('kimchi_fried_rice', 'sesame_oil', 8, 'ML', false), ('kimchi_fried_rice', 'cooking_oil', 15, 'ML', false),
('kimchi_fried_rice', 'nori', 1, 'PCS', false),

('japchae', 'glass_noodles', 200, 'G', true), ('japchae', 'spinach', 120, 'G', false), ('japchae', 'carrot', 100, 'G', false),
('japchae', 'mushroom', 150, 'G', false), ('japchae', 'red_bell_pepper', 80, 'G', false), ('japchae', 'onion', 100, 'G', false),
('japchae', 'soy_sauce', 50, 'ML', false), ('japchae', 'sugar', 18, 'G', false), ('japchae', 'sesame_oil', 20, 'ML', false),
('japchae', 'garlic', 8, 'G', false), ('japchae', 'sesame_seeds', 8, 'G', false), ('japchae', 'cooking_oil', 15, 'ML', false),

('korean_fried_chicken', 'chicken', 800, 'G', true), ('korean_fried_chicken', 'cornflour', 100, 'G', true), ('korean_fried_chicken', 'gochujang', 60, 'G', true),
('korean_fried_chicken', 'honey', 50, 'G', false), ('korean_fried_chicken', 'soy_sauce', 30, 'ML', false), ('korean_fried_chicken', 'garlic', 15, 'G', false),
('korean_fried_chicken', 'ginger', 10, 'G', false), ('korean_fried_chicken', 'vinegar', 15, 'ML', false), ('korean_fried_chicken', 'sesame_seeds', 10, 'G', false),
('korean_fried_chicken', 'cooking_oil', 80, 'ML', false), ('korean_fried_chicken', 'black_pepper', 3, 'G', false), ('korean_fried_chicken', 'salt', 6, 'G', false),

('kimchi_jjigae', 'kimchi', 300, 'G', true), ('kimchi_jjigae', 'tofu', 250, 'G', true), ('kimchi_jjigae', 'canned_tuna', 140, 'G', false),
('kimchi_jjigae', 'onion', 100, 'G', false), ('kimchi_jjigae', 'mushroom', 80, 'G', false), ('kimchi_jjigae', 'gochujang', 20, 'G', false),
('kimchi_jjigae', 'garlic', 10, 'G', false), ('kimchi_jjigae', 'spring_onion', 30, 'G', false), ('kimchi_jjigae', 'vegetable_stock', 600, 'ML', false),
('kimchi_jjigae', 'sesame_oil', 10, 'ML', false), ('kimchi_jjigae', 'soy_sauce', 10, 'ML', false),

('pad_thai', 'rice_noodles', 180, 'G', true), ('pad_thai', 'prawns', 200, 'G', true), ('pad_thai', 'eggs', 2, 'PCS', false),
('pad_thai', 'bean_sprouts', 120, 'G', false), ('pad_thai', 'tamarind', 20, 'G', true), ('pad_thai', 'fish_sauce', 25, 'ML', false),
('pad_thai', 'jaggery', 20, 'G', false), ('pad_thai', 'peanuts', 35, 'G', false), ('pad_thai', 'spring_onion', 40, 'G', false),
('pad_thai', 'garlic', 8, 'G', false), ('pad_thai', 'chilli_flakes', 3, 'G', false), ('pad_thai', 'lemon', 1, 'PCS', false),
('pad_thai', 'cooking_oil', 30, 'ML', false),

('thai_green_curry', 'chicken_breast', 450, 'G', true), ('thai_green_curry', 'thai_green_curry_paste', 60, 'G', true), ('thai_green_curry', 'coconut_milk', 400, 'ML', true),
('thai_green_curry', 'brinjal', 200, 'G', false), ('thai_green_curry', 'french_beans', 100, 'G', false), ('thai_green_curry', 'fish_sauce', 20, 'ML', false),
('thai_green_curry', 'jaggery', 10, 'G', false), ('thai_green_curry', 'basil_leaves', 15, 'G', false), ('thai_green_curry', 'lemon', 1, 'PCS', false),
('thai_green_curry', 'cooking_oil', 15, 'ML', false), ('thai_green_curry', 'rice', 280, 'G', false),

('tom_yum_soup', 'prawns', 300, 'G', true), ('tom_yum_soup', 'lemongrass', 30, 'G', true), ('tom_yum_soup', 'mushroom', 150, 'G', false),
('tom_yum_soup', 'tomato', 150, 'G', false), ('tom_yum_soup', 'ginger', 15, 'G', false), ('tom_yum_soup', 'green_chilli', 10, 'G', false),
('tom_yum_soup', 'fish_sauce', 30, 'ML', false), ('tom_yum_soup', 'lemon', 2, 'PCS', false), ('tom_yum_soup', 'coriander_leaves', 10, 'G', false),
('tom_yum_soup', 'vegetable_stock', 900, 'ML', false), ('tom_yum_soup', 'sugar', 5, 'G', false),

('thai_basil_chicken', 'chicken_keema', 350, 'G', true), ('thai_basil_chicken', 'basil_leaves', 30, 'G', true), ('thai_basil_chicken', 'green_chilli', 15, 'G', false),
('thai_basil_chicken', 'garlic', 15, 'G', false), ('thai_basil_chicken', 'soy_sauce', 15, 'ML', false), ('thai_basil_chicken', 'oyster_sauce', 20, 'ML', false),
('thai_basil_chicken', 'fish_sauce', 10, 'ML', false), ('thai_basil_chicken', 'sugar', 5, 'G', false), ('thai_basil_chicken', 'french_beans', 80, 'G', false),
('thai_basil_chicken', 'eggs', 2, 'PCS', false), ('thai_basil_chicken', 'rice', 160, 'G', false), ('thai_basil_chicken', 'cooking_oil', 25, 'ML', false),

('mango_sticky_rice', 'sushi_rice', 200, 'G', true), ('mango_sticky_rice', 'coconut_milk', 300, 'ML', true), ('mango_sticky_rice', 'mango', 2, 'PCS', true),
('mango_sticky_rice', 'sugar', 50, 'G', false), ('mango_sticky_rice', 'salt', 2, 'G', false), ('mango_sticky_rice', 'sesame_seeds', 5, 'G', false),

('thai_red_curry_tofu', 'tofu', 350, 'G', true), ('thai_red_curry_tofu', 'thai_red_curry_paste', 50, 'G', true), ('thai_red_curry_tofu', 'coconut_milk', 350, 'ML', true),
('thai_red_curry_tofu', 'red_bell_pepper', 120, 'G', false), ('thai_red_curry_tofu', 'baby_corn', 100, 'G', false), ('thai_red_curry_tofu', 'broccoli', 120, 'G', false),
('thai_red_curry_tofu', 'soy_sauce', 20, 'ML', false), ('thai_red_curry_tofu', 'jaggery', 10, 'G', false), ('thai_red_curry_tofu', 'basil_leaves', 10, 'G', false),
('thai_red_curry_tofu', 'lemon', 1, 'PCS', false), ('thai_red_curry_tofu', 'cooking_oil', 20, 'ML', false), ('thai_red_curry_tofu', 'rice', 210, 'G', false),

('chicken_pho', 'chicken', 700, 'G', true), ('chicken_pho', 'rice_noodles', 300, 'G', true), ('chicken_pho', 'onion', 150, 'G', false),
('chicken_pho', 'ginger', 30, 'G', false), ('chicken_pho', 'star_anise', 4, 'G', false), ('chicken_pho', 'cinnamon', 4, 'G', false),
('chicken_pho', 'cloves', 1, 'G', false), ('chicken_pho', 'fish_sauce', 40, 'ML', false), ('chicken_pho', 'bean_sprouts', 150, 'G', false),
('chicken_pho', 'basil_leaves', 15, 'G', false), ('chicken_pho', 'coriander_leaves', 20, 'G', false), ('chicken_pho', 'lemon', 2, 'PCS', false),
('chicken_pho', 'green_chilli', 10, 'G', false), ('chicken_pho', 'sugar', 8, 'G', false),

('banh_mi', 'baguette', 1, 'PCS', true), ('banh_mi', 'tofu', 250, 'G', true), ('banh_mi', 'carrot', 100, 'G', false),
('banh_mi', 'radish', 80, 'G', false), ('banh_mi', 'cucumber', 80, 'G', false), ('banh_mi', 'vinegar', 40, 'ML', false),
('banh_mi', 'sugar', 12, 'G', false), ('banh_mi', 'mayonnaise', 30, 'G', false), ('banh_mi', 'soy_sauce', 20, 'ML', false),
('banh_mi', 'lemongrass', 10, 'G', false), ('banh_mi', 'coriander_leaves', 15, 'G', false), ('banh_mi', 'green_chilli', 8, 'G', false),
('banh_mi', 'cooking_oil', 20, 'ML', false),

('summer_rolls', 'rice_paper', 9, 'PCS', true), ('summer_rolls', 'prawns', 200, 'G', true), ('summer_rolls', 'rice_noodles', 80, 'G', false),
('summer_rolls', 'lettuce', 80, 'G', false), ('summer_rolls', 'cucumber', 100, 'G', false), ('summer_rolls', 'carrot', 80, 'G', false),
('summer_rolls', 'mint_leaves', 15, 'G', false), ('summer_rolls', 'peanut_butter', 45, 'G', false), ('summer_rolls', 'soy_sauce', 15, 'ML', false),
('summer_rolls', 'lemon', 1, 'PCS', false), ('summer_rolls', 'honey', 8, 'G', false),

('lemongrass_chicken', 'chicken_breast', 450, 'G', true), ('lemongrass_chicken', 'lemongrass', 35, 'G', true), ('lemongrass_chicken', 'garlic', 15, 'G', false),
('lemongrass_chicken', 'shallots', 60, 'G', false), ('lemongrass_chicken', 'fish_sauce', 25, 'ML', false), ('lemongrass_chicken', 'sugar', 15, 'G', false),
('lemongrass_chicken', 'green_chilli', 10, 'G', false), ('lemongrass_chicken', 'cooking_oil', 25, 'ML', false), ('lemongrass_chicken', 'lemon', 1, 'PCS', false),
('lemongrass_chicken', 'rice', 210, 'G', false), ('lemongrass_chicken', 'cucumber', 100, 'G', false),

('nasi_goreng', 'rice', 270, 'G', true), ('nasi_goreng', 'prawns', 200, 'G', false), ('nasi_goreng', 'eggs', 3, 'PCS', true),
('nasi_goreng', 'shallots', 80, 'G', false), ('nasi_goreng', 'garlic', 12, 'G', false), ('nasi_goreng', 'red_chilli_sauce', 25, 'ML', false),
('nasi_goreng', 'soy_sauce', 30, 'ML', false), ('nasi_goreng', 'jaggery', 12, 'G', false), ('nasi_goreng', 'cucumber', 80, 'G', false),
('nasi_goreng', 'tomato', 80, 'G', false), ('nasi_goreng', 'spring_onion', 30, 'G', false), ('nasi_goreng', 'cooking_oil', 35, 'ML', false),

('gado_gado', 'potato', 250, 'G', true), ('gado_gado', 'tofu', 200, 'G', false), ('gado_gado', 'eggs', 3, 'PCS', false),
('gado_gado', 'cabbage', 120, 'G', false), ('gado_gado', 'french_beans', 120, 'G', false), ('gado_gado', 'bean_sprouts', 100, 'G', false),
('gado_gado', 'cucumber', 100, 'G', false), ('gado_gado', 'peanut_butter', 80, 'G', true), ('gado_gado', 'coconut_milk', 100, 'ML', false),
('gado_gado', 'tamarind', 8, 'G', false), ('gado_gado', 'jaggery', 12, 'G', false), ('gado_gado', 'soy_sauce', 15, 'ML', false),
('gado_gado', 'garlic', 6, 'G', false), ('gado_gado', 'red_chilli_powder', 2, 'G', false), ('gado_gado', 'cooking_oil', 15, 'ML', false),

('chicken_satay', 'chicken_breast', 550, 'G', true), ('chicken_satay', 'coconut_milk', 150, 'ML', false), ('chicken_satay', 'turmeric', 4, 'G', false),
('chicken_satay', 'coriander_powder', 6, 'G', false), ('chicken_satay', 'cumin_powder', 4, 'G', false), ('chicken_satay', 'lemongrass', 15, 'G', false),
('chicken_satay', 'peanut_butter', 90, 'G', true), ('chicken_satay', 'soy_sauce', 25, 'ML', false), ('chicken_satay', 'jaggery', 15, 'G', false),
('chicken_satay', 'lemon', 1, 'PCS', false), ('chicken_satay', 'red_chilli_powder', 3, 'G', false), ('chicken_satay', 'cooking_oil', 15, 'ML', false),
('chicken_satay', 'cucumber', 100, 'G', false),

('laksa', 'rice_noodles', 210, 'G', true), ('laksa', 'prawns', 250, 'G', true), ('laksa', 'tofu', 150, 'G', false),
('laksa', 'coconut_milk', 350, 'ML', true), ('laksa', 'thai_red_curry_paste', 60, 'G', false), ('laksa', 'vegetable_stock', 700, 'ML', false),
('laksa', 'bean_sprouts', 120, 'G', false), ('laksa', 'fish_sauce', 20, 'ML', false), ('laksa', 'turmeric', 2, 'G', false),
('laksa', 'eggs', 2, 'PCS', false), ('laksa', 'coriander_leaves', 10, 'G', false), ('laksa', 'lemon', 1, 'PCS', false),
('laksa', 'cooking_oil', 15, 'ML', false),

('hainanese_chicken_rice', 'chicken', 900, 'G', true), ('hainanese_chicken_rice', 'rice', 320, 'G', true), ('hainanese_chicken_rice', 'ginger', 40, 'G', false),
('hainanese_chicken_rice', 'garlic', 20, 'G', false), ('hainanese_chicken_rice', 'spring_onion', 40, 'G', false), ('hainanese_chicken_rice', 'cucumber', 150, 'G', false),
('hainanese_chicken_rice', 'soy_sauce', 30, 'ML', false), ('hainanese_chicken_rice', 'sesame_oil', 15, 'ML', false), ('hainanese_chicken_rice', 'red_chilli_sauce', 40, 'ML', false),
('hainanese_chicken_rice', 'lemon', 1, 'PCS', false), ('hainanese_chicken_rice', 'salt', 8, 'G', false), ('hainanese_chicken_rice', 'cooking_oil', 15, 'ML', false),

('chicken_adobo', 'chicken', 800, 'G', true), ('chicken_adobo', 'soy_sauce', 80, 'ML', true), ('chicken_adobo', 'vinegar', 80, 'ML', true),
('chicken_adobo', 'garlic', 30, 'G', false), ('chicken_adobo', 'bay_leaf', 2, 'G', false), ('chicken_adobo', 'black_pepper', 4, 'G', false),
('chicken_adobo', 'onion', 120, 'G', false), ('chicken_adobo', 'jaggery', 10, 'G', false), ('chicken_adobo', 'cooking_oil', 20, 'ML', false),
('chicken_adobo', 'rice', 280, 'G', false),

('chicken_rendang', 'chicken', 900, 'G', true), ('chicken_rendang', 'coconut_milk', 400, 'ML', true), ('chicken_rendang', 'grated_coconut', 50, 'G', false),
('chicken_rendang', 'lemongrass', 30, 'G', false), ('chicken_rendang', 'shallots', 150, 'G', false), ('chicken_rendang', 'garlic', 20, 'G', false),
('chicken_rendang', 'ginger', 25, 'G', false), ('chicken_rendang', 'dry_red_chilli', 12, 'G', false), ('chicken_rendang', 'coriander_powder', 10, 'G', false),
('chicken_rendang', 'cinnamon', 4, 'G', false), ('chicken_rendang', 'star_anise', 2, 'G', false), ('chicken_rendang', 'tamarind', 10, 'G', false),
('chicken_rendang', 'jaggery', 10, 'G', false), ('chicken_rendang', 'cooking_oil', 25, 'ML', false),

('vegetable_momos', 'all_purpose_flour', 300, 'G', true), ('vegetable_momos', 'cabbage', 250, 'G', true), ('vegetable_momos', 'carrot', 120, 'G', false),
('vegetable_momos', 'onion', 80, 'G', false), ('vegetable_momos', 'garlic', 15, 'G', false), ('vegetable_momos', 'ginger', 10, 'G', false),
('vegetable_momos', 'soy_sauce', 15, 'ML', false), ('vegetable_momos', 'tomato', 250, 'G', false), ('vegetable_momos', 'dry_red_chilli', 6, 'G', false),
('vegetable_momos', 'sesame_seeds', 10, 'G', false), ('vegetable_momos', 'cooking_oil', 20, 'ML', false), ('vegetable_momos', 'coriander_leaves', 10, 'G', false),
('vegetable_momos', 'salt', 6, 'G', false),

('chicken_karahi', 'chicken', 800, 'G', true), ('chicken_karahi', 'tomato', 500, 'G', true), ('chicken_karahi', 'ginger', 40, 'G', false),
('chicken_karahi', 'garlic', 20, 'G', false), ('chicken_karahi', 'green_chilli', 20, 'G', false), ('chicken_karahi', 'curd', 80, 'G', false),
('chicken_karahi', 'coriander_powder', 6, 'G', false), ('chicken_karahi', 'cumin_powder', 5, 'G', false), ('chicken_karahi', 'red_chilli_powder', 5, 'G', false),
('chicken_karahi', 'black_pepper', 3, 'G', false), ('chicken_karahi', 'garam_masala', 4, 'G', false), ('chicken_karahi', 'cooking_oil', 50, 'ML', false),
('chicken_karahi', 'coriander_leaves', 15, 'G', false), ('chicken_karahi', 'salt', 8, 'G', false),

('kothu_roti', 'frozen_paratha', 5, 'PCS', true), ('kothu_roti', 'eggs', 3, 'PCS', true), ('kothu_roti', 'cabbage', 150, 'G', false),
('kothu_roti', 'carrot', 100, 'G', false), ('kothu_roti', 'leek', 80, 'G', false), ('kothu_roti', 'onion', 100, 'G', false),
('kothu_roti', 'green_chilli', 12, 'G', false), ('kothu_roti', 'curry_leaves', 4, 'G', false), ('kothu_roti', 'curry_powder', 8, 'G', false),
('kothu_roti', 'garlic', 8, 'G', false), ('kothu_roti', 'ginger', 8, 'G', false), ('kothu_roti', 'cooking_oil', 20, 'ML', false),
('kothu_roti', 'soy_sauce', 10, 'ML', false),

('sri_lankan_dal_curry', 'masoor_dal', 250, 'G', true), ('sri_lankan_dal_curry', 'coconut_milk', 250, 'ML', true), ('sri_lankan_dal_curry', 'onion', 100, 'G', false),
('sri_lankan_dal_curry', 'tomato', 100, 'G', false), ('sri_lankan_dal_curry', 'garlic', 12, 'G', false), ('sri_lankan_dal_curry', 'green_chilli', 10, 'G', false),
('sri_lankan_dal_curry', 'turmeric', 3, 'G', false), ('sri_lankan_dal_curry', 'mustard_seeds', 4, 'G', false), ('sri_lankan_dal_curry', 'curry_leaves', 4, 'G', false),
('sri_lankan_dal_curry', 'dry_red_chilli', 4, 'G', false), ('sri_lankan_dal_curry', 'cinnamon', 2, 'G', false), ('sri_lankan_dal_curry', 'coconut_oil', 20, 'ML', false),
('sri_lankan_dal_curry', 'salt', 6, 'G', false),

('chapli_kebab', 'mutton_keema', 500, 'G', true), ('chapli_kebab', 'onion', 120, 'G', false), ('chapli_kebab', 'tomato', 120, 'G', false),
('chapli_kebab', 'cumin_seeds', 6, 'G', false), ('chapli_kebab', 'coriander_powder', 10, 'G', false), ('chapli_kebab', 'chilli_flakes', 6, 'G', false),
('chapli_kebab', 'cornmeal', 40, 'G', false), ('chapli_kebab', 'eggs', 1, 'PCS', false), ('chapli_kebab', 'ginger_garlic_paste', 15, 'G', false),
('chapli_kebab', 'coriander_leaves', 20, 'G', false), ('chapli_kebab', 'pomegranate', 0.25, 'PCS', false), ('chapli_kebab', 'cooking_oil', 40, 'ML', false),
('chapli_kebab', 'salt', 7, 'G', false),

('hummus', 'chickpeas', 200, 'G', true), ('hummus', 'tahini', 80, 'G', true), ('hummus', 'lemon', 2, 'PCS', false),
('hummus', 'garlic', 8, 'G', false), ('hummus', 'olive_oil', 30, 'ML', false), ('hummus', 'cumin_powder', 2, 'G', false),
('hummus', 'paprika', 1, 'G', false), ('hummus', 'parsley', 5, 'G', false), ('hummus', 'salt', 4, 'G', false),

('falafel', 'chickpeas', 250, 'G', true), ('falafel', 'parsley', 40, 'G', false), ('falafel', 'coriander_leaves', 30, 'G', false),
('falafel', 'onion', 100, 'G', false), ('falafel', 'garlic', 12, 'G', false), ('falafel', 'cumin_powder', 5, 'G', false),
('falafel', 'coriander_powder', 5, 'G', false), ('falafel', 'gram_flour', 25, 'G', false), ('falafel', 'baking_powder', 4, 'G', false),
('falafel', 'tahini', 50, 'G', false), ('falafel', 'lemon', 1, 'PCS', false), ('falafel', 'pita_bread', 4, 'PCS', false),
('falafel', 'cooking_oil', 60, 'ML', false), ('falafel', 'salt', 6, 'G', false),

('shakshuka', 'eggs', 4, 'PCS', true), ('shakshuka', 'tomato', 500, 'G', true), ('shakshuka', 'red_bell_pepper', 150, 'G', false),
('shakshuka', 'onion', 120, 'G', false), ('shakshuka', 'garlic', 10, 'G', false), ('shakshuka', 'cumin_seeds', 3, 'G', false),
('shakshuka', 'paprika', 4, 'G', false), ('shakshuka', 'chilli_flakes', 2, 'G', false), ('shakshuka', 'feta', 40, 'G', false),
('shakshuka', 'olive_oil', 25, 'ML', false), ('shakshuka', 'coriander_leaves', 10, 'G', false), ('shakshuka', 'pita_bread', 2, 'PCS', false),

('tabbouleh', 'bulgur', 80, 'G', true), ('tabbouleh', 'parsley', 120, 'G', true), ('tabbouleh', 'mint_leaves', 25, 'G', false),
('tabbouleh', 'tomato', 250, 'G', false), ('tabbouleh', 'spring_onion', 40, 'G', false), ('tabbouleh', 'lemon', 2, 'PCS', false),
('tabbouleh', 'olive_oil', 45, 'ML', false), ('tabbouleh', 'allspice', 1, 'G', false), ('tabbouleh', 'salt', 4, 'G', false),
('tabbouleh', 'cucumber', 100, 'G', false),

('baba_ganoush', 'brinjal', 600, 'G', true), ('baba_ganoush', 'tahini', 50, 'G', true), ('baba_ganoush', 'lemon', 1, 'PCS', false),
('baba_ganoush', 'garlic', 6, 'G', false), ('baba_ganoush', 'olive_oil', 25, 'ML', false), ('baba_ganoush', 'parsley', 8, 'G', false),
('baba_ganoush', 'pomegranate', 0.25, 'PCS', false), ('baba_ganoush', 'cumin_powder', 1, 'G', false), ('baba_ganoush', 'salt', 4, 'G', false),

('chicken_shawarma', 'chicken_breast', 600, 'G', true), ('chicken_shawarma', 'curd', 150, 'G', false), ('chicken_shawarma', 'garlic', 15, 'G', false),
('chicken_shawarma', 'lemon', 1, 'PCS', false), ('chicken_shawarma', 'cumin_powder', 5, 'G', false), ('chicken_shawarma', 'coriander_powder', 5, 'G', false),
('chicken_shawarma', 'paprika', 5, 'G', false), ('chicken_shawarma', 'cinnamon', 1, 'G', false), ('chicken_shawarma', 'allspice', 2, 'G', false),
('chicken_shawarma', 'pita_bread', 4, 'PCS', true), ('chicken_shawarma', 'cucumber', 120, 'G', false), ('chicken_shawarma', 'tomato', 150, 'G', false),
('chicken_shawarma', 'lettuce', 80, 'G', false), ('chicken_shawarma', 'olive_oil', 30, 'ML', false), ('chicken_shawarma', 'salt', 7, 'G', false),

('mujaddara', 'green_lentils', 200, 'G', true), ('mujaddara', 'rice', 200, 'G', true), ('mujaddara', 'onion', 500, 'G', true),
('mujaddara', 'cumin_seeds', 5, 'G', false), ('mujaddara', 'allspice', 2, 'G', false), ('mujaddara', 'cinnamon', 1, 'G', false),
('mujaddara', 'olive_oil', 50, 'ML', false), ('mujaddara', 'lemon', 1, 'PCS', false), ('mujaddara', 'parsley', 10, 'G', false),
('mujaddara', 'salt', 7, 'G', false),

('chicken_kabsa', 'chicken', 900, 'G', true), ('chicken_kabsa', 'basmati_rice', 400, 'G', true), ('chicken_kabsa', 'onion', 200, 'G', false),
('chicken_kabsa', 'tomato', 200, 'G', false), ('chicken_kabsa', 'carrot', 120, 'G', false), ('chicken_kabsa', 'garlic', 15, 'G', false),
('chicken_kabsa', 'cinnamon', 4, 'G', false), ('chicken_kabsa', 'green_cardamom', 2, 'G', false), ('chicken_kabsa', 'cloves', 1, 'G', false),
('chicken_kabsa', 'black_pepper', 3, 'G', false), ('chicken_kabsa', 'coriander_powder', 6, 'G', false), ('chicken_kabsa', 'raisins', 40, 'G', false),
('chicken_kabsa', 'almonds', 40, 'G', false), ('chicken_kabsa', 'ghee', 35, 'G', false), ('chicken_kabsa', 'lemon', 1, 'PCS', false),
('chicken_kabsa', 'salt', 10, 'G', false),

('menemen', 'eggs', 4, 'PCS', true), ('menemen', 'tomato', 300, 'G', true), ('menemen', 'capsicum', 150, 'G', false),
('menemen', 'onion', 60, 'G', false), ('menemen', 'butter', 20, 'G', false), ('menemen', 'chilli_flakes', 2, 'G', false),
('menemen', 'oregano', 1, 'G', false), ('menemen', 'parsley', 5, 'G', false), ('menemen', 'salt', 3, 'G', false),
('menemen', 'white_bread', 2, 'PCS', false),

('turkish_red_lentil_soup', 'masoor_dal', 220, 'G', true), ('turkish_red_lentil_soup', 'onion', 120, 'G', false), ('turkish_red_lentil_soup', 'carrot', 120, 'G', false),
('turkish_red_lentil_soup', 'potato', 120, 'G', false), ('turkish_red_lentil_soup', 'garlic', 8, 'G', false), ('turkish_red_lentil_soup', 'tomato_puree', 30, 'G', false),
('turkish_red_lentil_soup', 'cumin_powder', 4, 'G', false), ('turkish_red_lentil_soup', 'paprika', 4, 'G', false), ('turkish_red_lentil_soup', 'butter', 30, 'G', false),
('turkish_red_lentil_soup', 'mint_leaves', 4, 'G', false), ('turkish_red_lentil_soup', 'lemon', 1, 'PCS', false), ('turkish_red_lentil_soup', 'vegetable_stock', 1000, 'ML', false),
('turkish_red_lentil_soup', 'cooking_oil', 10, 'ML', false),

('adana_kebab', 'mutton_keema', 600, 'G', true), ('adana_kebab', 'red_bell_pepper', 150, 'G', false), ('adana_kebab', 'garlic', 12, 'G', false),
('adana_kebab', 'paprika', 6, 'G', false), ('adana_kebab', 'chilli_flakes', 5, 'G', false), ('adana_kebab', 'cumin_powder', 4, 'G', false),
('adana_kebab', 'sumac', 4, 'G', false), ('adana_kebab', 'onion', 120, 'G', false), ('adana_kebab', 'parsley', 15, 'G', false),
('adana_kebab', 'pita_bread', 4, 'PCS', false), ('adana_kebab', 'tomato', 150, 'G', false), ('adana_kebab', 'salt', 8, 'G', false),

('baklava', 'phyllo_pastry', 300, 'G', true), ('baklava', 'walnuts', 200, 'G', true), ('baklava', 'pistachios', 80, 'G', false),
('baklava', 'butter', 150, 'G', false), ('baklava', 'sugar', 150, 'G', false), ('baklava', 'honey', 80, 'G', false),
('baklava', 'cinnamon', 4, 'G', false), ('baklava', 'lemon', 1, 'PCS', false), ('baklava', 'water', 180, 'ML', false),

('jollof_rice', 'rice', 350, 'G', true), ('jollof_rice', 'tomato', 300, 'G', true), ('jollof_rice', 'red_bell_pepper', 200, 'G', true),
('jollof_rice', 'onion', 200, 'G', false), ('jollof_rice', 'tomato_puree', 80, 'G', false), ('jollof_rice', 'green_chilli', 12, 'G', false),
('jollof_rice', 'thyme', 2, 'G', false), ('jollof_rice', 'curry_powder', 4, 'G', false), ('jollof_rice', 'bay_leaf', 1, 'G', false),
('jollof_rice', 'vegetable_stock', 500, 'ML', false), ('jollof_rice', 'cooking_oil', 45, 'ML', false), ('jollof_rice', 'garlic', 10, 'G', false),
('jollof_rice', 'ginger', 8, 'G', false), ('jollof_rice', 'salt', 7, 'G', false),

('moroccan_chicken_tagine', 'chicken', 800, 'G', true), ('moroccan_chicken_tagine', 'onion', 250, 'G', false), ('moroccan_chicken_tagine', 'olives', 100, 'G', true),
('moroccan_chicken_tagine', 'lemon', 2, 'PCS', false), ('moroccan_chicken_tagine', 'garlic', 12, 'G', false), ('moroccan_chicken_tagine', 'ginger', 10, 'G', false),
('moroccan_chicken_tagine', 'turmeric', 3, 'G', false), ('moroccan_chicken_tagine', 'cumin_powder', 5, 'G', false), ('moroccan_chicken_tagine', 'cinnamon', 3, 'G', false),
('moroccan_chicken_tagine', 'saffron', 0.1, 'G', false), ('moroccan_chicken_tagine', 'coriander_leaves', 20, 'G', false), ('moroccan_chicken_tagine', 'olive_oil', 35, 'ML', false),
('moroccan_chicken_tagine', 'couscous', 250, 'G', false), ('moroccan_chicken_tagine', 'salt', 6, 'G', false),

('vegetable_couscous', 'couscous', 280, 'G', true), ('vegetable_couscous', 'chickpeas', 120, 'G', true), ('vegetable_couscous', 'carrot', 200, 'G', false),
('vegetable_couscous', 'zucchini', 200, 'G', false), ('vegetable_couscous', 'pumpkin', 250, 'G', false), ('vegetable_couscous', 'onion', 150, 'G', false),
('vegetable_couscous', 'tomato', 150, 'G', false), ('vegetable_couscous', 'raisins', 30, 'G', false), ('vegetable_couscous', 'cumin_powder', 5, 'G', false),
('vegetable_couscous', 'paprika', 4, 'G', false), ('vegetable_couscous', 'cinnamon', 2, 'G', false), ('vegetable_couscous', 'turmeric', 2, 'G', false),
('vegetable_couscous', 'olive_oil', 35, 'ML', false), ('vegetable_couscous', 'coriander_leaves', 15, 'G', false), ('vegetable_couscous', 'vegetable_stock', 800, 'ML', false),

('misir_wot', 'masoor_dal', 280, 'G', true), ('misir_wot', 'berbere', 20, 'G', true), ('misir_wot', 'onion', 300, 'G', false),
('misir_wot', 'garlic', 15, 'G', false), ('misir_wot', 'ginger', 12, 'G', false), ('misir_wot', 'tomato_puree', 50, 'G', false),
('misir_wot', 'cooking_oil', 45, 'ML', false), ('misir_wot', 'salt', 6, 'G', false), ('misir_wot', 'lemon', 1, 'PCS', false),

('doro_wat', 'chicken', 900, 'G', true), ('doro_wat', 'onion', 600, 'G', true), ('doro_wat', 'berbere', 30, 'G', true),
('doro_wat', 'eggs', 5, 'PCS', false), ('doro_wat', 'ghee', 60, 'G', false), ('doro_wat', 'garlic', 20, 'G', false),
('doro_wat', 'ginger', 15, 'G', false), ('doro_wat', 'tomato_puree', 40, 'G', false), ('doro_wat', 'lemon', 1, 'PCS', false),
('doro_wat', 'green_cardamom', 1, 'G', false), ('doro_wat', 'salt', 8, 'G', false),

('bobotie', 'mutton_keema', 500, 'G', true), ('bobotie', 'eggs', 2, 'PCS', true), ('bobotie', 'milk', 200, 'ML', true),
('bobotie', 'onion', 150, 'G', false), ('bobotie', 'white_bread', 2, 'PCS', false), ('bobotie', 'curry_powder', 12, 'G', false),
('bobotie', 'turmeric', 3, 'G', false), ('bobotie', 'raisins', 40, 'G', false), ('bobotie', 'jam', 30, 'G', false),
('bobotie', 'almonds', 25, 'G', false), ('bobotie', 'bay_leaf', 2, 'G', false), ('bobotie', 'lemon', 1, 'PCS', false),
('bobotie', 'cooking_oil', 20, 'ML', false), ('bobotie', 'salt', 7, 'G', false),

('west_african_peanut_stew', 'sweet_potato', 400, 'G', true), ('west_african_peanut_stew', 'peanut_butter', 120, 'G', true), ('west_african_peanut_stew', 'chickpeas', 100, 'G', false),
('west_african_peanut_stew', 'spinach', 200, 'G', false), ('west_african_peanut_stew', 'onion', 150, 'G', false), ('west_african_peanut_stew', 'tomato', 250, 'G', false),
('west_african_peanut_stew', 'ginger', 15, 'G', false), ('west_african_peanut_stew', 'garlic', 12, 'G', false), ('west_african_peanut_stew', 'green_chilli', 10, 'G', false),
('west_african_peanut_stew', 'vegetable_stock', 700, 'ML', false), ('west_african_peanut_stew', 'cooking_oil', 20, 'ML', false), ('west_african_peanut_stew', 'coriander_powder', 4, 'G', false),
('west_african_peanut_stew', 'salt', 6, 'G', false),

('koshari', 'rice', 200, 'G', true), ('koshari', 'green_lentils', 180, 'G', true), ('koshari', 'macaroni', 150, 'G', true),
('koshari', 'chickpeas', 80, 'G', false), ('koshari', 'onion', 300, 'G', false), ('koshari', 'tomato_puree', 250, 'G', false),
('koshari', 'garlic', 20, 'G', false), ('koshari', 'vinegar', 30, 'ML', false), ('koshari', 'cumin_powder', 5, 'G', false),
('koshari', 'chilli_flakes', 4, 'G', false), ('koshari', 'cooking_oil', 60, 'ML', false), ('koshari', 'salt', 8, 'G', false),

('harira', 'green_lentils', 120, 'G', true), ('harira', 'chickpeas', 120, 'G', true), ('harira', 'tomato', 500, 'G', true),
('harira', 'onion', 150, 'G', false), ('harira', 'celery', 80, 'G', false), ('harira', 'vermicelli', 40, 'G', false),
('harira', 'ginger', 10, 'G', false), ('harira', 'turmeric', 2, 'G', false), ('harira', 'cinnamon', 2, 'G', false),
('harira', 'coriander_leaves', 20, 'G', false), ('harira', 'parsley', 20, 'G', false), ('harira', 'lemon', 1, 'PCS', false),
('harira', 'olive_oil', 30, 'ML', false), ('harira', 'all_purpose_flour', 20, 'G', false), ('harira', 'salt', 7, 'G', false),

('chicken_yassa', 'chicken', 800, 'G', true), ('chicken_yassa', 'onion', 600, 'G', true), ('chicken_yassa', 'lemon', 4, 'PCS', true),
('chicken_yassa', 'mustard_sauce', 40, 'G', false), ('chicken_yassa', 'garlic', 15, 'G', false), ('chicken_yassa', 'green_chilli', 10, 'G', false),
('chicken_yassa', 'cooking_oil', 45, 'ML', false), ('chicken_yassa', 'bay_leaf', 1, 'G', false), ('chicken_yassa', 'black_pepper', 2, 'G', false),
('chicken_yassa', 'rice', 280, 'G', false), ('chicken_yassa', 'salt', 7, 'G', false),

('greek_salad', 'tomato', 400, 'G', true), ('greek_salad', 'cucumber', 250, 'G', true), ('greek_salad', 'feta', 150, 'G', true),
('greek_salad', 'olives', 80, 'G', false), ('greek_salad', 'onion', 80, 'G', false), ('greek_salad', 'capsicum', 100, 'G', false),
('greek_salad', 'olive_oil', 45, 'ML', false), ('greek_salad', 'oregano', 2, 'G', false), ('greek_salad', 'vinegar', 15, 'ML', false),
('greek_salad', 'salt', 3, 'G', false),

('moussaka', 'brinjal', 800, 'G', true), ('moussaka', 'mutton_keema', 500, 'G', true), ('moussaka', 'onion', 150, 'G', false),
('moussaka', 'tomato_puree', 250, 'G', false), ('moussaka', 'garlic', 12, 'G', false), ('moussaka', 'cinnamon', 2, 'G', false),
('moussaka', 'oregano', 2, 'G', false), ('moussaka', 'milk', 500, 'ML', true), ('moussaka', 'all_purpose_flour', 50, 'G', false),
('moussaka', 'butter', 50, 'G', false), ('moussaka', 'parmesan', 50, 'G', false), ('moussaka', 'eggs', 1, 'PCS', false),
('moussaka', 'olive_oil', 50, 'ML', false), ('moussaka', 'salt', 8, 'G', false),

('spanakopita', 'spinach', 700, 'G', true), ('spanakopita', 'feta', 250, 'G', true), ('spanakopita', 'phyllo_pastry', 250, 'G', true),
('spanakopita', 'eggs', 2, 'PCS', false), ('spanakopita', 'spring_onion', 80, 'G', false), ('spanakopita', 'dill', 20, 'G', false),
('spanakopita', 'olive_oil', 60, 'ML', false), ('spanakopita', 'nutmeg', 1, 'G', false), ('spanakopita', 'black_pepper', 2, 'G', false),

('chicken_souvlaki', 'chicken_breast', 600, 'G', true), ('chicken_souvlaki', 'lemon', 2, 'PCS', false), ('chicken_souvlaki', 'oregano', 4, 'G', false),
('chicken_souvlaki', 'garlic', 10, 'G', false), ('chicken_souvlaki', 'olive_oil', 40, 'ML', false), ('chicken_souvlaki', 'greek_yogurt', 200, 'G', false),
('chicken_souvlaki', 'cucumber', 150, 'G', false), ('chicken_souvlaki', 'pita_bread', 4, 'PCS', false), ('chicken_souvlaki', 'tomato', 150, 'G', false),
('chicken_souvlaki', 'onion', 80, 'G', false), ('chicken_souvlaki', 'paprika', 3, 'G', false), ('chicken_souvlaki', 'salt', 6, 'G', false),

('tzatziki', 'greek_yogurt', 400, 'G', true), ('tzatziki', 'cucumber', 250, 'G', true), ('tzatziki', 'garlic', 8, 'G', false),
('tzatziki', 'olive_oil', 20, 'ML', false), ('tzatziki', 'lemon', 1, 'PCS', false), ('tzatziki', 'dill', 10, 'G', false),
('tzatziki', 'salt', 4, 'G', false),

('prawn_paella', 'arborio_rice', 320, 'G', true), ('prawn_paella', 'prawns', 400, 'G', true), ('prawn_paella', 'saffron', 0.2, 'G', true),
('prawn_paella', 'red_bell_pepper', 150, 'G', false), ('prawn_paella', 'green_peas', 100, 'G', false), ('prawn_paella', 'tomato', 200, 'G', false),
('prawn_paella', 'onion', 120, 'G', false), ('prawn_paella', 'garlic', 12, 'G', false), ('prawn_paella', 'paprika', 5, 'G', false),
('prawn_paella', 'vegetable_stock', 900, 'ML', false), ('prawn_paella', 'olive_oil', 45, 'ML', false), ('prawn_paella', 'lemon', 1, 'PCS', false),
('prawn_paella', 'salt', 6, 'G', false),

('patatas_bravas', 'potato', 800, 'G', true), ('patatas_bravas', 'tomato_puree', 200, 'G', true), ('patatas_bravas', 'paprika', 6, 'G', false),
('patatas_bravas', 'chilli_flakes', 4, 'G', false), ('patatas_bravas', 'garlic', 10, 'G', false), ('patatas_bravas', 'onion', 80, 'G', false),
('patatas_bravas', 'vinegar', 10, 'ML', false), ('patatas_bravas', 'mayonnaise', 50, 'G', false), ('patatas_bravas', 'olive_oil', 60, 'ML', false),
('patatas_bravas', 'salt', 7, 'G', false),

('gazpacho', 'tomato', 900, 'G', true), ('gazpacho', 'cucumber', 200, 'G', true), ('gazpacho', 'red_bell_pepper', 150, 'G', false),
('gazpacho', 'onion', 50, 'G', false), ('gazpacho', 'garlic', 6, 'G', false), ('gazpacho', 'white_bread', 1, 'PCS', false),
('gazpacho', 'olive_oil', 50, 'ML', false), ('gazpacho', 'vinegar', 20, 'ML', false), ('gazpacho', 'salt', 5, 'G', false),

('spanish_omelette', 'potato', 600, 'G', true), ('spanish_omelette', 'eggs', 6, 'PCS', true), ('spanish_omelette', 'onion', 200, 'G', false),
('spanish_omelette', 'olive_oil', 60, 'ML', false), ('spanish_omelette', 'salt', 6, 'G', false),

('churros', 'all_purpose_flour', 200, 'G', true), ('churros', 'water', 250, 'ML', false), ('churros', 'butter', 30, 'G', false),
('churros', 'sugar', 50, 'G', false), ('churros', 'cinnamon', 3, 'G', false), ('churros', 'dark_chocolate', 120, 'G', true),
('churros', 'milk', 120, 'ML', false), ('churros', 'cooking_oil', 50, 'ML', false), ('churros', 'salt', 2, 'G', false),

('gambas_al_ajillo', 'prawns', 450, 'G', true), ('gambas_al_ajillo', 'garlic', 35, 'G', true), ('gambas_al_ajillo', 'olive_oil', 60, 'ML', false),
('gambas_al_ajillo', 'dry_red_chilli', 4, 'G', false), ('gambas_al_ajillo', 'paprika', 3, 'G', false), ('gambas_al_ajillo', 'parsley', 10, 'G', false),
('gambas_al_ajillo', 'lemon', 1, 'PCS', false), ('gambas_al_ajillo', 'baguette', 0.5, 'PCS', false), ('gambas_al_ajillo', 'salt', 4, 'G', false),

('ratatouille', 'brinjal', 300, 'G', true), ('ratatouille', 'zucchini', 300, 'G', true), ('ratatouille', 'tomato', 400, 'G', true),
('ratatouille', 'red_bell_pepper', 150, 'G', false), ('ratatouille', 'onion', 150, 'G', false), ('ratatouille', 'garlic', 12, 'G', false),
('ratatouille', 'olive_oil', 45, 'ML', false), ('ratatouille', 'thyme', 2, 'G', false), ('ratatouille', 'basil_leaves', 10, 'G', false),
('ratatouille', 'tomato_puree', 100, 'G', false), ('ratatouille', 'salt', 6, 'G', false),

('french_onion_soup', 'onion', 900, 'G', true), ('french_onion_soup', 'butter', 50, 'G', false), ('french_onion_soup', 'olive_oil', 15, 'ML', false),
('french_onion_soup', 'vegetable_stock', 1100, 'ML', false), ('french_onion_soup', 'thyme', 2, 'G', false), ('french_onion_soup', 'bay_leaf', 1, 'G', false),
('french_onion_soup', 'all_purpose_flour', 15, 'G', false), ('french_onion_soup', 'baguette', 0.5, 'PCS', true), ('french_onion_soup', 'cheese', 140, 'G', true),
('french_onion_soup', 'vinegar', 10, 'ML', false), ('french_onion_soup', 'salt', 5, 'G', false),

('quiche_lorraine', 'shortcrust_pastry', 300, 'G', true), ('quiche_lorraine', 'eggs', 4, 'PCS', true), ('quiche_lorraine', 'bacon', 180, 'G', true),
('quiche_lorraine', 'fresh_cream', 200, 'ML', true), ('quiche_lorraine', 'milk', 120, 'ML', false), ('quiche_lorraine', 'cheese', 80, 'G', false),
('quiche_lorraine', 'nutmeg', 1, 'G', false), ('quiche_lorraine', 'black_pepper', 2, 'G', false),

('crepes', 'all_purpose_flour', 180, 'G', true), ('crepes', 'milk', 400, 'ML', true), ('crepes', 'eggs', 3, 'PCS', true),
('crepes', 'butter', 40, 'G', false), ('crepes', 'sugar', 40, 'G', false), ('crepes', 'lemon', 1, 'PCS', false),
('crepes', 'strawberry', 200, 'G', false), ('crepes', 'salt', 1, 'G', false),

('coq_au_vin', 'chicken', 900, 'G', true), ('coq_au_vin', 'bacon', 100, 'G', false), ('coq_au_vin', 'mushroom', 250, 'G', true),
('coq_au_vin', 'shallots', 200, 'G', false), ('coq_au_vin', 'carrot', 150, 'G', false), ('coq_au_vin', 'garlic', 12, 'G', false),
('coq_au_vin', 'grapes', 200, 'G', false), ('coq_au_vin', 'vinegar', 30, 'ML', false), ('coq_au_vin', 'vegetable_stock', 500, 'ML', false),
('coq_au_vin', 'thyme', 3, 'G', false), ('coq_au_vin', 'bay_leaf', 2, 'G', false), ('coq_au_vin', 'butter', 30, 'G', false),
('coq_au_vin', 'all_purpose_flour', 25, 'G', false), ('coq_au_vin', 'olive_oil', 20, 'ML', false), ('coq_au_vin', 'salt', 6, 'G', false),

('salade_nicoise', 'canned_tuna', 240, 'G', true), ('salade_nicoise', 'eggs', 3, 'PCS', true), ('salade_nicoise', 'potato', 300, 'G', true),
('salade_nicoise', 'french_beans', 180, 'G', false), ('salade_nicoise', 'cherry_tomato', 180, 'G', false), ('salade_nicoise', 'olives', 70, 'G', false),
('salade_nicoise', 'lettuce', 120, 'G', false), ('salade_nicoise', 'olive_oil', 45, 'ML', false), ('salade_nicoise', 'mustard_sauce', 15, 'G', false),
('salade_nicoise', 'vinegar', 15, 'ML', false), ('salade_nicoise', 'shallots', 30, 'G', false), ('salade_nicoise', 'salt', 4, 'G', false),

('chocolate_mousse', 'dark_chocolate', 180, 'G', true), ('chocolate_mousse', 'eggs', 3, 'PCS', true), ('chocolate_mousse', 'fresh_cream', 150, 'ML', false),
('chocolate_mousse', 'sugar', 35, 'G', false), ('chocolate_mousse', 'coffee_powder', 1, 'G', false), ('chocolate_mousse', 'salt', 1, 'G', false),
('chocolate_mousse', 'strawberry', 100, 'G', false),

('fish_and_chips', 'fish', 600, 'G', true), ('fish_and_chips', 'potato', 900, 'G', true), ('fish_and_chips', 'all_purpose_flour', 180, 'G', true),
('fish_and_chips', 'baking_powder', 6, 'G', false), ('fish_and_chips', 'soda_water', 220, 'ML', false), ('fish_and_chips', 'green_peas', 200, 'G', false),
('fish_and_chips', 'cooking_oil', 90, 'ML', false), ('fish_and_chips', 'lemon', 1, 'PCS', false), ('fish_and_chips', 'vinegar', 20, 'ML', false),
('fish_and_chips', 'salt', 8, 'G', false),

('shepherds_pie', 'mutton_keema', 500, 'G', true), ('shepherds_pie', 'potato', 900, 'G', true), ('shepherds_pie', 'onion', 150, 'G', false),
('shepherds_pie', 'carrot', 180, 'G', false), ('shepherds_pie', 'green_peas', 120, 'G', false), ('shepherds_pie', 'celery', 60, 'G', false),
('shepherds_pie', 'tomato_puree', 60, 'G', false), ('shepherds_pie', 'rosemary', 2, 'G', false), ('shepherds_pie', 'vegetable_stock', 300, 'ML', false),
('shepherds_pie', 'butter', 50, 'G', false), ('shepherds_pie', 'milk', 100, 'ML', false), ('shepherds_pie', 'cheese', 50, 'G', false),
('shepherds_pie', 'all_purpose_flour', 15, 'G', false), ('shepherds_pie', 'cooking_oil', 10, 'ML', false), ('shepherds_pie', 'salt', 8, 'G', false),

('full_english_breakfast', 'eggs', 2, 'PCS', true), ('full_english_breakfast', 'chicken_sausages', 4, 'PCS', true), ('full_english_breakfast', 'bacon', 60, 'G', false),
('full_english_breakfast', 'white_beans', 80, 'G', false), ('full_english_breakfast', 'tomato_puree', 80, 'G', false), ('full_english_breakfast', 'mushroom', 150, 'G', false),
('full_english_breakfast', 'tomato', 200, 'G', false), ('full_english_breakfast', 'brown_bread', 2, 'PCS', false), ('full_english_breakfast', 'butter', 20, 'G', false),
('full_english_breakfast', 'cooking_oil', 10, 'ML', false), ('full_english_breakfast', 'sugar', 4, 'G', false), ('full_english_breakfast', 'salt', 3, 'G', false),

('scones', 'all_purpose_flour', 350, 'G', true), ('scones', 'butter', 85, 'G', true), ('scones', 'milk', 170, 'ML', true),
('scones', 'baking_powder', 14, 'G', false), ('scones', 'sugar', 45, 'G', false), ('scones', 'eggs', 1, 'PCS', false),
('scones', 'raisins', 60, 'G', false), ('scones', 'jam', 120, 'G', false), ('scones', 'fresh_cream', 120, 'ML', false),
('scones', 'salt', 2, 'G', false),

('leek_potato_soup', 'leek', 400, 'G', true), ('leek_potato_soup', 'potato', 450, 'G', true), ('leek_potato_soup', 'onion', 80, 'G', false),
('leek_potato_soup', 'butter', 35, 'G', false), ('leek_potato_soup', 'vegetable_stock', 900, 'ML', false), ('leek_potato_soup', 'fresh_cream', 60, 'ML', false),
('leek_potato_soup', 'nutmeg', 0.5, 'G', false), ('leek_potato_soup', 'parsley', 5, 'G', false), ('leek_potato_soup', 'salt', 5, 'G', false),
('leek_potato_soup', 'black_pepper', 1, 'G', false),

('borscht', 'beetroot', 500, 'G', true), ('borscht', 'cabbage', 250, 'G', true), ('borscht', 'potato', 250, 'G', false),
('borscht', 'carrot', 150, 'G', false), ('borscht', 'onion', 150, 'G', false), ('borscht', 'tomato_puree', 60, 'G', false),
('borscht', 'garlic', 10, 'G', false), ('borscht', 'vinegar', 20, 'ML', false), ('borscht', 'sour_cream', 120, 'G', false),
('borscht', 'dill', 15, 'G', false), ('borscht', 'cooking_oil', 25, 'ML', false), ('borscht', 'vegetable_stock', 1300, 'ML', false),
('borscht', 'sugar', 8, 'G', false), ('borscht', 'salt', 7, 'G', false),

('pierogi', 'all_purpose_flour', 400, 'G', true), ('pierogi', 'potato', 500, 'G', true), ('pierogi', 'paneer', 180, 'G', true),
('pierogi', 'eggs', 1, 'PCS', false), ('pierogi', 'onion', 250, 'G', false), ('pierogi', 'butter', 60, 'G', false),
('pierogi', 'sour_cream', 100, 'G', false), ('pierogi', 'black_pepper', 2, 'G', false), ('pierogi', 'salt', 8, 'G', false),

('mushroom_stroganoff', 'mushroom', 500, 'G', true), ('mushroom_stroganoff', 'sour_cream', 150, 'G', true), ('mushroom_stroganoff', 'fusilli_pasta', 240, 'G', false),
('mushroom_stroganoff', 'onion', 150, 'G', false), ('mushroom_stroganoff', 'garlic', 10, 'G', false), ('mushroom_stroganoff', 'paprika', 6, 'G', false),
('mushroom_stroganoff', 'mustard_sauce', 12, 'G', false), ('mushroom_stroganoff', 'vegetable_stock', 250, 'ML', false), ('mushroom_stroganoff', 'butter', 30, 'G', false),
('mushroom_stroganoff', 'all_purpose_flour', 12, 'G', false), ('mushroom_stroganoff', 'parsley', 10, 'G', false), ('mushroom_stroganoff', 'soy_sauce', 10, 'ML', false),

('chicken_paprikash', 'chicken', 800, 'G', true), ('chicken_paprikash', 'paprika', 20, 'G', true), ('chicken_paprikash', 'sour_cream', 180, 'G', true),
('chicken_paprikash', 'onion', 250, 'G', false), ('chicken_paprikash', 'red_bell_pepper', 120, 'G', false), ('chicken_paprikash', 'tomato', 150, 'G', false),
('chicken_paprikash', 'garlic', 10, 'G', false), ('chicken_paprikash', 'all_purpose_flour', 20, 'G', false), ('chicken_paprikash', 'vegetable_stock', 350, 'ML', false),
('chicken_paprikash', 'cooking_oil', 30, 'ML', false), ('chicken_paprikash', 'macaroni', 240, 'G', false), ('chicken_paprikash', 'salt', 7, 'G', false),

('syrniki', 'paneer', 350, 'G', true), ('syrniki', 'eggs', 1, 'PCS', true), ('syrniki', 'all_purpose_flour', 60, 'G', false),
('syrniki', 'sugar', 30, 'G', false), ('syrniki', 'vanilla_essence', 3, 'ML', false), ('syrniki', 'butter', 25, 'G', false),
('syrniki', 'sour_cream', 80, 'G', false), ('syrniki', 'blueberries', 120, 'G', false), ('syrniki', 'salt', 1, 'G', false),

('potato_pancakes', 'potato', 800, 'G', true), ('potato_pancakes', 'onion', 120, 'G', false), ('potato_pancakes', 'eggs', 1, 'PCS', true),
('potato_pancakes', 'all_purpose_flour', 40, 'G', false), ('potato_pancakes', 'sour_cream', 120, 'G', false), ('potato_pancakes', 'dill', 10, 'G', false),
('potato_pancakes', 'cooking_oil', 60, 'ML', false), ('potato_pancakes', 'black_pepper', 2, 'G', false), ('potato_pancakes', 'salt', 6, 'G', false),

('swedish_meatballs', 'chicken_keema', 500, 'G', true), ('swedish_meatballs', 'breadcrumbs', 50, 'G', false), ('swedish_meatballs', 'milk', 150, 'ML', false),
('swedish_meatballs', 'eggs', 1, 'PCS', false), ('swedish_meatballs', 'onion', 100, 'G', false), ('swedish_meatballs', 'allspice', 2, 'G', false),
('swedish_meatballs', 'butter', 40, 'G', false), ('swedish_meatballs', 'all_purpose_flour', 20, 'G', false), ('swedish_meatballs', 'vegetable_stock', 350, 'ML', false),
('swedish_meatballs', 'fresh_cream', 100, 'ML', false), ('swedish_meatballs', 'mustard_sauce', 8, 'G', false), ('swedish_meatballs', 'potato', 700, 'G', false),
('swedish_meatballs', 'jam', 40, 'G', false), ('swedish_meatballs', 'salt', 7, 'G', false),

('chicken_schnitzel', 'chicken_breast', 600, 'G', true), ('chicken_schnitzel', 'breadcrumbs', 120, 'G', true), ('chicken_schnitzel', 'eggs', 2, 'PCS', true),
('chicken_schnitzel', 'all_purpose_flour', 60, 'G', false), ('chicken_schnitzel', 'potato', 600, 'G', false), ('chicken_schnitzel', 'mustard_sauce', 15, 'G', false),
('chicken_schnitzel', 'vinegar', 20, 'ML', false), ('chicken_schnitzel', 'parsley', 10, 'G', false), ('chicken_schnitzel', 'lemon', 1, 'PCS', false),
('chicken_schnitzel', 'cooking_oil', 70, 'ML', false), ('chicken_schnitzel', 'salt', 7, 'G', false),

('mac_and_cheese', 'macaroni', 300, 'G', true), ('mac_and_cheese', 'cheese', 220, 'G', true), ('mac_and_cheese', 'milk', 500, 'ML', true),
('mac_and_cheese', 'butter', 40, 'G', false), ('mac_and_cheese', 'all_purpose_flour', 35, 'G', false), ('mac_and_cheese', 'mustard_sauce', 8, 'G', false),
('mac_and_cheese', 'breadcrumbs', 40, 'G', false), ('mac_and_cheese', 'paprika', 2, 'G', false), ('mac_and_cheese', 'salt', 5, 'G', false),

('chicken_burger', 'chicken_keema', 500, 'G', true), ('chicken_burger', 'burger_buns', 4, 'PCS', true), ('chicken_burger', 'cheese', 80, 'G', false),
('chicken_burger', 'lettuce', 60, 'G', false), ('chicken_burger', 'tomato', 120, 'G', false), ('chicken_burger', 'onion', 80, 'G', false),
('chicken_burger', 'breadcrumbs', 30, 'G', false), ('chicken_burger', 'mayonnaise', 40, 'G', false), ('chicken_burger', 'mustard_sauce', 15, 'G', false),
('chicken_burger', 'garlic', 6, 'G', false), ('chicken_burger', 'paprika', 3, 'G', false), ('chicken_burger', 'cooking_oil', 15, 'ML', false),
('chicken_burger', 'salt', 5, 'G', false),

('buffalo_wings', 'chicken', 900, 'G', true), ('buffalo_wings', 'red_chilli_sauce', 90, 'ML', true), ('buffalo_wings', 'butter', 50, 'G', false),
('buffalo_wings', 'baking_powder', 8, 'G', false), ('buffalo_wings', 'garlic', 6, 'G', false), ('buffalo_wings', 'vinegar', 10, 'ML', false),
('buffalo_wings', 'celery', 120, 'G', false), ('buffalo_wings', 'sour_cream', 100, 'G', false), ('buffalo_wings', 'salt', 6, 'G', false),

('caesar_salad', 'lettuce', 300, 'G', true), ('caesar_salad', 'chicken_breast', 350, 'G', true), ('caesar_salad', 'parmesan', 50, 'G', true),
('caesar_salad', 'white_bread', 3, 'PCS', false), ('caesar_salad', 'mayonnaise', 45, 'G', false), ('caesar_salad', 'greek_yogurt', 50, 'G', false),
('caesar_salad', 'mustard_sauce', 8, 'G', false), ('caesar_salad', 'lemon', 1, 'PCS', false), ('caesar_salad', 'garlic', 5, 'G', false),
('caesar_salad', 'olive_oil', 20, 'ML', false), ('caesar_salad', 'black_pepper', 2, 'G', false),

('corn_chowder', 'sweet_corn', 450, 'G', true), ('corn_chowder', 'potato', 300, 'G', true), ('corn_chowder', 'onion', 120, 'G', false),
('corn_chowder', 'celery', 80, 'G', false), ('corn_chowder', 'butter', 30, 'G', false), ('corn_chowder', 'all_purpose_flour', 20, 'G', false),
('corn_chowder', 'milk', 400, 'ML', true), ('corn_chowder', 'vegetable_stock', 500, 'ML', false), ('corn_chowder', 'thyme', 1, 'G', false),
('corn_chowder', 'paprika', 2, 'G', false), ('corn_chowder', 'spring_onion', 20, 'G', false), ('corn_chowder', 'salt', 6, 'G', false),

('jambalaya', 'rice', 320, 'G', true), ('jambalaya', 'chicken_breast', 250, 'G', true), ('jambalaya', 'chicken_sausages', 4, 'PCS', true),
('jambalaya', 'prawns', 200, 'G', false), ('jambalaya', 'capsicum', 150, 'G', false), ('jambalaya', 'celery', 100, 'G', false),
('jambalaya', 'onion', 150, 'G', false), ('jambalaya', 'tomato', 250, 'G', false), ('jambalaya', 'garlic', 12, 'G', false),
('jambalaya', 'paprika', 6, 'G', false), ('jambalaya', 'thyme', 2, 'G', false), ('jambalaya', 'red_chilli_powder', 3, 'G', false),
('jambalaya', 'vegetable_stock', 700, 'ML', false), ('jambalaya', 'cooking_oil', 25, 'ML', false), ('jambalaya', 'salt', 7, 'G', false),

('chocolate_brownies', 'dark_chocolate', 200, 'G', true), ('chocolate_brownies', 'butter', 150, 'G', true), ('chocolate_brownies', 'sugar', 220, 'G', false),
('chocolate_brownies', 'eggs', 3, 'PCS', true), ('chocolate_brownies', 'all_purpose_flour', 90, 'G', false), ('chocolate_brownies', 'cocoa_powder', 30, 'G', false),
('chocolate_brownies', 'walnuts', 80, 'G', false), ('chocolate_brownies', 'vanilla_essence', 5, 'ML', false), ('chocolate_brownies', 'salt', 2, 'G', false),

('avocado_toast', 'brown_bread', 4, 'PCS', true), ('avocado_toast', 'avocado', 1.5, 'PCS', true), ('avocado_toast', 'lemon', 0.5, 'PCS', false),
('avocado_toast', 'cherry_tomato', 120, 'G', false), ('avocado_toast', 'chilli_flakes', 1, 'G', false), ('avocado_toast', 'olive_oil', 10, 'ML', false),
('avocado_toast', 'sesame_seeds', 4, 'G', false), ('avocado_toast', 'salt', 2, 'G', false),

('banana_bread', 'banana', 4, 'PCS', true), ('banana_bread', 'all_purpose_flour', 250, 'G', true), ('banana_bread', 'butter', 100, 'G', false),
('banana_bread', 'sugar', 130, 'G', false), ('banana_bread', 'eggs', 2, 'PCS', false), ('banana_bread', 'baking_soda', 5, 'G', false),
('banana_bread', 'cinnamon', 2, 'G', false), ('banana_bread', 'walnuts', 70, 'G', false), ('banana_bread', 'vanilla_essence', 5, 'ML', false),
('banana_bread', 'salt', 2, 'G', false),

('chicken_fajitas', 'chicken_breast', 450, 'G', true), ('chicken_fajitas', 'flour_tortillas', 6, 'PCS', true), ('chicken_fajitas', 'capsicum', 150, 'G', false),
('chicken_fajitas', 'red_bell_pepper', 150, 'G', false), ('chicken_fajitas', 'onion', 150, 'G', false), ('chicken_fajitas', 'taco_seasoning', 15, 'G', false),
('chicken_fajitas', 'lemon', 1, 'PCS', false), ('chicken_fajitas', 'sour_cream', 60, 'G', false), ('chicken_fajitas', 'cooking_oil', 25, 'ML', false),
('chicken_fajitas', 'coriander_leaves', 10, 'G', false), ('chicken_fajitas', 'salt', 4, 'G', false),

('huevos_rancheros', 'eggs', 4, 'PCS', true), ('huevos_rancheros', 'corn_tortillas', 4, 'PCS', true), ('huevos_rancheros', 'tomato', 300, 'G', false),
('huevos_rancheros', 'onion', 80, 'G', false), ('huevos_rancheros', 'jalapeno', 15, 'G', false), ('huevos_rancheros', 'garlic', 6, 'G', false),
('huevos_rancheros', 'refried_beans', 200, 'G', false), ('huevos_rancheros', 'avocado', 0.5, 'PCS', false), ('huevos_rancheros', 'feta', 30, 'G', false),
('huevos_rancheros', 'coriander_leaves', 8, 'G', false), ('huevos_rancheros', 'cooking_oil', 20, 'ML', false), ('huevos_rancheros', 'salt', 3, 'G', false),

('chicken_enchiladas', 'chicken_breast', 450, 'G', true), ('chicken_enchiladas', 'corn_tortillas', 10, 'PCS', true), ('chicken_enchiladas', 'cheese', 150, 'G', true),
('chicken_enchiladas', 'tomato_puree', 300, 'G', false), ('chicken_enchiladas', 'onion', 150, 'G', false), ('chicken_enchiladas', 'garlic', 10, 'G', false),
('chicken_enchiladas', 'kashmiri_chilli_powder', 10, 'G', false), ('chicken_enchiladas', 'cumin_powder', 5, 'G', false), ('chicken_enchiladas', 'oregano', 2, 'G', false),
('chicken_enchiladas', 'black_beans', 80, 'G', false), ('chicken_enchiladas', 'sour_cream', 80, 'G', false), ('chicken_enchiladas', 'cooking_oil', 25, 'ML', false),
('chicken_enchiladas', 'salt', 6, 'G', false),

('elote', 'corn_cob', 4, 'PCS', true), ('elote', 'mayonnaise', 40, 'G', false), ('elote', 'sour_cream', 40, 'G', false),
('elote', 'feta', 60, 'G', true), ('elote', 'red_chilli_powder', 3, 'G', false), ('elote', 'lemon', 1, 'PCS', false),
('elote', 'coriander_leaves', 8, 'G', false),

('fish_tacos', 'fish', 450, 'G', true), ('fish_tacos', 'corn_tortillas', 9, 'PCS', true), ('fish_tacos', 'cabbage', 200, 'G', false),
('fish_tacos', 'carrot', 60, 'G', false), ('fish_tacos', 'lemon', 2, 'PCS', false), ('fish_tacos', 'sour_cream', 90, 'G', false),
('fish_tacos', 'taco_seasoning', 12, 'G', false), ('fish_tacos', 'red_chilli_sauce', 15, 'ML', false), ('fish_tacos', 'coriander_leaves', 15, 'G', false),
('fish_tacos', 'avocado', 1, 'PCS', false), ('fish_tacos', 'cooking_oil', 25, 'ML', false), ('fish_tacos', 'salt', 4, 'G', false),

('ceviche', 'fish', 450, 'G', true), ('ceviche', 'lemon', 7, 'PCS', true), ('ceviche', 'onion', 100, 'G', false),
('ceviche', 'green_chilli', 10, 'G', false), ('ceviche', 'coriander_leaves', 15, 'G', false), ('ceviche', 'sweet_potato', 300, 'G', false),
('ceviche', 'sweet_corn', 120, 'G', false), ('ceviche', 'garlic', 4, 'G', false), ('ceviche', 'salt', 6, 'G', false),

('pollo_saltado', 'chicken_breast', 400, 'G', true), ('pollo_saltado', 'potato', 450, 'G', true), ('pollo_saltado', 'onion', 200, 'G', false),
('pollo_saltado', 'tomato', 250, 'G', false), ('pollo_saltado', 'soy_sauce', 35, 'ML', false), ('pollo_saltado', 'vinegar', 20, 'ML', false),
('pollo_saltado', 'garlic', 10, 'G', false), ('pollo_saltado', 'cumin_powder', 3, 'G', false), ('pollo_saltado', 'jalapeno', 15, 'G', false),
('pollo_saltado', 'coriander_leaves', 10, 'G', false), ('pollo_saltado', 'cooking_oil', 50, 'ML', false), ('pollo_saltado', 'rice', 180, 'G', false),

('arepas', 'masarepa', 300, 'G', true), ('arepas', 'black_beans', 150, 'G', true), ('arepas', 'cheese', 120, 'G', false),
('arepas', 'onion', 80, 'G', false), ('arepas', 'garlic', 8, 'G', false), ('arepas', 'cumin_powder', 3, 'G', false),
('arepas', 'avocado', 1, 'PCS', false), ('arepas', 'cooking_oil', 25, 'ML', false), ('arepas', 'water', 400, 'ML', false),
('arepas', 'salt', 6, 'G', false),

('empanadas', 'shortcrust_pastry', 400, 'G', true), ('empanadas', 'chicken_keema', 350, 'G', true), ('empanadas', 'onion', 200, 'G', false),
('empanadas', 'olives', 50, 'G', false), ('empanadas', 'eggs', 3, 'PCS', false), ('empanadas', 'paprika', 6, 'G', false),
('empanadas', 'cumin_powder', 4, 'G', false), ('empanadas', 'chilli_flakes', 3, 'G', false), ('empanadas', 'spring_onion', 30, 'G', false),
('empanadas', 'cooking_oil', 20, 'ML', false), ('empanadas', 'salt', 5, 'G', false),

('black_bean_feijoada', 'black_beans', 350, 'G', true), ('black_bean_feijoada', 'mushroom', 200, 'G', false), ('black_bean_feijoada', 'sweet_potato', 200, 'G', false),
('black_bean_feijoada', 'onion', 200, 'G', false), ('black_bean_feijoada', 'garlic', 20, 'G', false), ('black_bean_feijoada', 'paprika', 8, 'G', false),
('black_bean_feijoada', 'cumin_powder', 4, 'G', false), ('black_bean_feijoada', 'bay_leaf', 2, 'G', false), ('black_bean_feijoada', 'orange', 1, 'PCS', false),
('black_bean_feijoada', 'spinach', 150, 'G', false), ('black_bean_feijoada', 'rice', 300, 'G', false), ('black_bean_feijoada', 'cooking_oil', 30, 'ML', false),
('black_bean_feijoada', 'salt', 8, 'G', false),

('gallo_pinto', 'rice', 200, 'G', true), ('gallo_pinto', 'black_beans', 130, 'G', true), ('gallo_pinto', 'eggs', 3, 'PCS', false),
('gallo_pinto', 'onion', 100, 'G', false), ('gallo_pinto', 'red_bell_pepper', 100, 'G', false), ('gallo_pinto', 'garlic', 8, 'G', false),
('gallo_pinto', 'coriander_leaves', 15, 'G', false), ('gallo_pinto', 'soy_sauce', 10, 'ML', false), ('gallo_pinto', 'cumin_powder', 2, 'G', false),
('gallo_pinto', 'cooking_oil', 25, 'ML', false), ('gallo_pinto', 'salt', 5, 'G', false),

('moqueca', 'fish', 600, 'G', true), ('moqueca', 'coconut_milk', 350, 'ML', true), ('moqueca', 'tomato', 300, 'G', false),
('moqueca', 'red_bell_pepper', 150, 'G', false), ('moqueca', 'yellow_bell_pepper', 120, 'G', false), ('moqueca', 'onion', 150, 'G', false),
('moqueca', 'garlic', 12, 'G', false), ('moqueca', 'lemon', 2, 'PCS', false), ('moqueca', 'paprika', 5, 'G', false),
('moqueca', 'coriander_leaves', 20, 'G', false), ('moqueca', 'olive_oil', 30, 'ML', false), ('moqueca', 'rice', 260, 'G', false),
('moqueca', 'green_chilli', 8, 'G', false), ('moqueca', 'salt', 7, 'G', false),

('jerk_chicken', 'chicken', 900, 'G', true), ('jerk_chicken', 'allspice', 8, 'G', true), ('jerk_chicken', 'green_chilli', 25, 'G', true),
('jerk_chicken', 'thyme', 4, 'G', false), ('jerk_chicken', 'spring_onion', 60, 'G', false), ('jerk_chicken', 'garlic', 15, 'G', false),
('jerk_chicken', 'ginger', 12, 'G', false), ('jerk_chicken', 'soy_sauce', 30, 'ML', false), ('jerk_chicken', 'brown_sugar', 15, 'G', false),
('jerk_chicken', 'lemon', 2, 'PCS', false), ('jerk_chicken', 'cinnamon', 1, 'G', false), ('jerk_chicken', 'nutmeg', 1, 'G', false),
('jerk_chicken', 'cooking_oil', 25, 'ML', false), ('jerk_chicken', 'salt', 5, 'G', false),

('rice_and_peas', 'rice', 350, 'G', true), ('rice_and_peas', 'rajma', 150, 'G', true), ('rice_and_peas', 'coconut_milk', 300, 'ML', true),
('rice_and_peas', 'spring_onion', 40, 'G', false), ('rice_and_peas', 'thyme', 2, 'G', false), ('rice_and_peas', 'garlic', 10, 'G', false),
('rice_and_peas', 'allspice', 2, 'G', false), ('rice_and_peas', 'green_chilli', 5, 'G', false), ('rice_and_peas', 'ginger', 5, 'G', false),
('rice_and_peas', 'salt', 7, 'G', false),

('fried_plantains', 'raw_banana', 3, 'PCS', true), ('fried_plantains', 'cooking_oil', 35, 'ML', false), ('fried_plantains', 'salt', 2, 'G', false),
('fried_plantains', 'lemon', 0.5, 'PCS', false),

('trinidad_doubles', 'all_purpose_flour', 300, 'G', true), ('trinidad_doubles', 'chickpeas', 200, 'G', true), ('trinidad_doubles', 'dry_yeast', 5, 'G', false),
('trinidad_doubles', 'curry_powder', 10, 'G', false), ('trinidad_doubles', 'turmeric', 3, 'G', false), ('trinidad_doubles', 'cumin_powder', 4, 'G', false),
('trinidad_doubles', 'onion', 120, 'G', false), ('trinidad_doubles', 'garlic', 10, 'G', false), ('trinidad_doubles', 'green_chilli', 8, 'G', false),
('trinidad_doubles', 'cucumber', 120, 'G', false), ('trinidad_doubles', 'tamarind', 15, 'G', false), ('trinidad_doubles', 'coriander_leaves', 10, 'G', false),
('trinidad_doubles', 'cooking_oil', 50, 'ML', false), ('trinidad_doubles', 'salt', 7, 'G', false),

('curry_goat', 'mutton', 900, 'G', true), ('curry_goat', 'curry_powder', 20, 'G', true), ('curry_goat', 'onion', 200, 'G', false),
('curry_goat', 'potato', 300, 'G', false), ('curry_goat', 'garlic', 18, 'G', false), ('curry_goat', 'ginger', 15, 'G', false),
('curry_goat', 'thyme', 3, 'G', false), ('curry_goat', 'allspice', 3, 'G', false), ('curry_goat', 'green_chilli', 15, 'G', false),
('curry_goat', 'spring_onion', 40, 'G', false), ('curry_goat', 'coconut_milk', 150, 'ML', false), ('curry_goat', 'cooking_oil', 35, 'ML', false),
('curry_goat', 'tomato', 150, 'G', false), ('curry_goat', 'salt', 9, 'G', false),

('minestrone', 'white_beans', 120, 'G', true), ('minestrone', 'macaroni', 80, 'G', false), ('minestrone', 'carrot', 120, 'G', false),
('minestrone', 'celery', 100, 'G', false), ('minestrone', 'zucchini', 150, 'G', false), ('minestrone', 'onion', 120, 'G', false),
('minestrone', 'tomato', 300, 'G', true), ('minestrone', 'spinach', 100, 'G', false), ('minestrone', 'garlic', 10, 'G', false),
('minestrone', 'parmesan', 40, 'G', false), ('minestrone', 'basil_leaves', 8, 'G', false), ('minestrone', 'olive_oil', 30, 'ML', false),
('minestrone', 'vegetable_stock', 1100, 'ML', false), ('minestrone', 'salt', 6, 'G', false),

('caprese_salad', 'tomato', 350, 'G', true), ('caprese_salad', 'mozzarella', 200, 'G', true), ('caprese_salad', 'basil_leaves', 10, 'G', true),
('caprese_salad', 'olive_oil', 25, 'ML', false), ('caprese_salad', 'vinegar', 8, 'ML', false), ('caprese_salad', 'black_pepper', 1, 'G', false),
('caprese_salad', 'salt', 2, 'G', false),

('spaghetti_carbonara', 'spaghetti', 200, 'G', true), ('spaghetti_carbonara', 'eggs', 3, 'PCS', true), ('spaghetti_carbonara', 'parmesan', 60, 'G', true),
('spaghetti_carbonara', 'bacon', 100, 'G', true), ('spaghetti_carbonara', 'black_pepper', 3, 'G', false), ('spaghetti_carbonara', 'salt', 3, 'G', false),

('tiramisu', 'mascarpone', 300, 'G', true), ('tiramisu', 'sponge_fingers', 180, 'G', true), ('tiramisu', 'eggs', 3, 'PCS', false),
('tiramisu', 'sugar', 80, 'G', false), ('tiramisu', 'coffee_powder', 10, 'G', true), ('tiramisu', 'cocoa_powder', 12, 'G', false),
('tiramisu', 'vanilla_essence', 3, 'ML', false),

('bruschetta', 'baguette', 0.75, 'PCS', true), ('bruschetta', 'tomato', 350, 'G', true), ('bruschetta', 'garlic', 8, 'G', false),
('bruschetta', 'basil_leaves', 10, 'G', false), ('bruschetta', 'olive_oil', 30, 'ML', false), ('bruschetta', 'vinegar', 8, 'ML', false),
('bruschetta', 'salt', 3, 'G', false),

('chicken_parmigiana', 'chicken_breast', 600, 'G', true), ('chicken_parmigiana', 'breadcrumbs', 90, 'G', true), ('chicken_parmigiana', 'pasta_sauce', 300, 'G', true),
('chicken_parmigiana', 'mozzarella', 160, 'G', true), ('chicken_parmigiana', 'parmesan', 40, 'G', false), ('chicken_parmigiana', 'eggs', 1, 'PCS', false),
('chicken_parmigiana', 'all_purpose_flour', 50, 'G', false), ('chicken_parmigiana', 'olive_oil', 45, 'ML', false), ('chicken_parmigiana', 'basil_leaves', 8, 'G', false),
('chicken_parmigiana', 'oregano', 2, 'G', false), ('chicken_parmigiana', 'salt', 5, 'G', false);

-- Sweet dishes and drinks get toppings instead of protein and vegetables, and no spice level (FR-COOK-13).
CREATE TEMP TABLE seed_sweet_recipes (seed_key text PRIMARY KEY) ON COMMIT DROP;
INSERT INTO seed_sweet_recipes (seed_key) VALUES
('rice_kheer'), ('suji_halwa'), ('masala_chai'), ('french_toast'), ('pancakes'),
('overnight_oats'), ('mango_sticky_rice'), ('baklava'), ('churros'), ('crepes'),
('chocolate_mousse'), ('scones'), ('syrniki'), ('chocolate_brownies'), ('banana_bread'),
('tiramisu');

-- Fail the migration on a typo instead of silently dropping an ingredient or recipe.
DO $$
DECLARE
    missing text;
BEGIN
    SELECT string_agg(DISTINCT s.ingredient_key, ', ') INTO missing
    FROM seed_recipe_ingredients s
    LEFT JOIN ingredients i ON i.seed_key = s.ingredient_key
    WHERE i.id IS NULL;
    IF missing IS NOT NULL THEN
        RAISE EXCEPTION 'R__seed_recipes: unknown ingredient seed keys: %', missing;
    END IF;

    SELECT string_agg(DISTINCT s.recipe_key, ', ') INTO missing
    FROM seed_recipe_ingredients s
    LEFT JOIN seed_recipes r ON r.seed_key = s.recipe_key
    WHERE r.seed_key IS NULL;
    IF missing IS NOT NULL THEN
        RAISE EXCEPTION 'R__seed_recipes: ingredients listed for unknown recipes: %', missing;
    END IF;

    SELECT string_agg(s.seed_key, ', ') INTO missing
    FROM seed_sweet_recipes s
    LEFT JOIN seed_recipes r ON r.seed_key = s.seed_key
    WHERE r.seed_key IS NULL;
    IF missing IS NOT NULL THEN
        RAISE EXCEPTION 'R__seed_recipes: unknown sweet recipes: %', missing;
    END IF;

    SELECT string_agg(r.seed_key, ', ') INTO missing
    FROM seed_recipes r
    WHERE NOT EXISTS (SELECT 1 FROM seed_recipe_ingredients s WHERE s.recipe_key = r.seed_key);
    IF missing IS NOT NULL THEN
        RAISE EXCEPTION 'R__seed_recipes: recipes without ingredients: %', missing;
    END IF;
END
$$;

INSERT INTO recipes (id, household_id, seed_key, name, description, cuisine, diet, meal_types,
                     prep_minutes, difficulty, servings, steps, is_sweet)
SELECT gen_random_uuid(), NULL, seed_key, name, description, cuisine, diet, meal_types,
       prep_minutes, difficulty, servings, steps,
       seed_key IN (SELECT s.seed_key FROM seed_sweet_recipes s)
FROM seed_recipes
ON CONFLICT (seed_key) DO UPDATE SET
    name         = EXCLUDED.name,
    description  = EXCLUDED.description,
    cuisine      = EXCLUDED.cuisine,
    diet         = EXCLUDED.diet,
    meal_types   = EXCLUDED.meal_types,
    prep_minutes = EXCLUDED.prep_minutes,
    difficulty   = EXCLUDED.difficulty,
    servings     = EXCLUDED.servings,
    steps        = EXCLUDED.steps,
    is_sweet     = EXCLUDED.is_sweet,
    updated_at   = now();

DELETE FROM recipe_ingredients ri
USING recipes r
WHERE ri.recipe_id = r.id
  AND r.seed_key IN (SELECT seed_key FROM seed_recipes);

INSERT INTO recipe_ingredients (recipe_id, ingredient_id, quantity, unit, is_essential)
SELECT r.id, i.id, s.quantity, s.unit, s.is_essential
FROM seed_recipe_ingredients s
JOIN recipes r ON r.seed_key = s.recipe_key
JOIN ingredients i ON i.seed_key = s.ingredient_key;
