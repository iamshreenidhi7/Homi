package com.homi.recipes.domain;

/** Energy and nutrients of an amount of food. Pure. */
public record NutritionFacts(double calories, double proteinG, double carbsG, double fatG, double fibreG,
        double ironMg, double calciumMg, double vitaminCMg) {

    public static final NutritionFacts ZERO = new NutritionFacts(0, 0, 0, 0, 0, 0, 0, 0);

    public NutritionFacts plus(NutritionFacts other) {
        return new NutritionFacts(calories + other.calories, proteinG + other.proteinG, carbsG + other.carbsG,
                fatG + other.fatG, fibreG + other.fibreG, ironMg + other.ironMg, calciumMg + other.calciumMg,
                vitaminCMg + other.vitaminCMg);
    }

    public NutritionFacts times(double factor) {
        return new NutritionFacts(calories * factor, proteinG * factor, carbsG * factor, fatG * factor,
                fibreG * factor, ironMg * factor, calciumMg * factor, vitaminCMg * factor);
    }
}
