package com.homi.wardrobe.domain;

/** What a piece is within its {@link ClothingCategory} (ADR 0032). The categories without types need none. */
public enum ClothingType {
    CASUAL_TEE(ClothingCategory.TOP, "casual tee"),
    CROP_TOP(ClothingCategory.TOP, "crop top"),
    FITTED_TOP(ClothingCategory.TOP, "fitted top"),
    SHORT_KURTI(ClothingCategory.TOP, "short kurti"),
    LONG_KURTI(ClothingCategory.TOP, "long kurti"),
    KURTA(ClothingCategory.TOP, "kurta"),
    HOODIE(ClothingCategory.TOP, "hoodie"),
    OTHER_TOP(ClothingCategory.TOP, "top"),

    JACKET(ClothingCategory.OUTERWEAR, "jacket"),
    BLAZER(ClothingCategory.OUTERWEAR, "blazer"),
    PULLOVER(ClothingCategory.OUTERWEAR, "pullover"),
    SWEATER_HOODIE(ClothingCategory.OUTERWEAR, "sweater or hoodie"),
    COAT(ClothingCategory.OUTERWEAR, "coat"),

    EARRINGS(ClothingCategory.ACCESSORY, "earrings"),
    BRACELET(ClothingCategory.ACCESSORY, "bracelet"),
    RING(ClothingCategory.ACCESSORY, "ring"),
    NECKLACE(ClothingCategory.ACCESSORY, "necklace"),
    OTHER_JEWELLERY(ClothingCategory.ACCESSORY, "jewellery"),
    BAG(ClothingCategory.ACCESSORY, "bag"),
    SCARF(ClothingCategory.ACCESSORY, "scarf"),
    CAP(ClothingCategory.ACCESSORY, "cap"),
    GLOVES(ClothingCategory.ACCESSORY, "gloves"),
    OTHER_ACCESSORY(ClothingCategory.ACCESSORY, "accessory");

    private final ClothingCategory category;
    private final String words;

    ClothingType(ClothingCategory category, String words) {
        this.category = category;
        this.words = words;
    }

    public ClothingCategory category() {
        return category;
    }

    /** As it reads inside a sentence. */
    public String words() {
        return words;
    }

    public boolean isJewellery() {
        return switch (this) {
            case EARRINGS, BRACELET, RING, NECKLACE, OTHER_JEWELLERY -> true;
            default -> false;
        };
    }
}
