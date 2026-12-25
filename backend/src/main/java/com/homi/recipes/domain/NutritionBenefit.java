package com.homi.recipes.domain;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What one serving is good for (FR-COOK-12). The nutrient thresholds are about 20% of an adult's
 * daily value (fibre 28 g, iron 18 mg, calcium 1300 mg); vitamin C needs 30% of 90 mg, because
 * cooking destroys part of it.
 */
public enum NutritionBenefit {
    HIGH_PROTEIN(facts -> facts.proteinG() >= 20),
    HIGH_FIBRE(facts -> facts.fibreG() >= 5.6),
    IRON_RICH(facts -> facts.ironMg() >= 3.6),
    CALCIUM_RICH(facts -> facts.calciumMg() >= 260),
    VITAMIN_C_RICH(facts -> facts.vitaminCMg() >= 27),
    LOW_CARB(facts -> facts.carbsG() <= 15),
    LOW_FAT(facts -> facts.fatG() <= 5),
    LIGHT(facts -> facts.calories() <= 300);

    private static final Set<NutritionBenefit> UPPER_LIMITS = Set.of(LOW_CARB, LOW_FAT, LIGHT);

    private final Predicate<NutritionFacts> test;

    NutritionBenefit(Predicate<NutritionFacts> test) {
        this.test = test;
    }

    public boolean appliesTo(NutritionFacts perServing) {
        return test.test(perServing);
    }

    /** Claims "not more than", which cannot be made when an ingredient's nutrition is unknown. */
    public boolean isUpperLimit() {
        return UPPER_LIMITS.contains(this);
    }

    /** In order of importance, so a card can show the first ones. */
    public static List<NutritionBenefit> of(NutritionFacts perServing) {
        return Arrays.stream(values()).filter(benefit -> benefit.appliesTo(perServing)).toList();
    }
}
