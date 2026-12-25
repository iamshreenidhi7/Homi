package com.homi.wardrobe.domain;

import com.homi.wardrobe.domain.DayWeather.Band;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The layers and accessories a user could add to an outfit (ADR 0032): for each kind, what they own
 * that suits the occasion and colours, or an idea of what would. Pure.
 */
public final class OutfitExtras {

    static final int MAX_OWNED_PER_KIND = 4;

    private OutfitExtras() {
    }

    /** How well a kind of extra suits the day. */
    public enum Fit {
        RECOMMENDED, OPTIONAL, NOT_TODAY
    }

    /**
     * @param type  empty for layers saved before types existed
     * @param owned what can be added, best first; pieces already in the outfit are included
     * @param idea  what to look for, only when nothing is owned
     */
    public record Extra(ClothingCategory category, Optional<ClothingType> type, Fit fit, String reason,
                        List<Garment> owned, Optional<String> idea) {
    }

    /** Layers first, then accessories; in each, what suits the day best comes first. */
    public static List<Extra> of(List<Garment> outfit, Collection<Garment> wardrobe, Occasion occasion,
                                 Optional<DayWeather> weather) {
        List<Garment> body = Stylist.body(outfit);
        Set<UUID> chosen = Set.copyOf(outfit.stream().map(garment -> garment.piece().id()).toList());
        List<Garment> usable = Stylist.matching(body, wardrobe.stream()
                .filter(Stylist::isExtra)
                .filter(garment -> garment.piece().occasions().contains(occasion)).toList())
                .sorted(Comparator.comparing((Garment garment) -> !chosen.contains(garment.piece().id()))
                        .thenComparing(garment -> !(isWet(weather) && garment.rainReady()))
                        .thenComparing(garment -> garment.piece().id().toString()))
                .toList();
        List<Extra> extras = new ArrayList<>();
        for (ClothingType type : ClothingType.values()) {
            if (type.category() == ClothingCategory.TOP) {
                continue;
            }
            List<Garment> owned = usable.stream().filter(garment -> isKind(garment, type))
                    .limit(MAX_OWNED_PER_KIND).toList();
            Fit fit = fit(type, occasion, weather, owned);
            if (!owned.isEmpty()) {
                extras.add(new Extra(type.category(), Optional.of(type), fit, reason(type, fit, occasion, weather,
                        owned), owned, Optional.empty()));
            } else if (fit != Fit.NOT_TODAY && suits(type, occasion)) {
                extras.add(new Extra(type.category(), Optional.of(type), fit, reason(type, fit, occasion, weather,
                        owned), List.of(), Optional.of(idea(type, occasion, weather))));
            }
        }
        List<Garment> untyped = usable.stream().filter(garment -> garment.category() == ClothingCategory.OUTERWEAR
                && garment.type().isEmpty()).limit(MAX_OWNED_PER_KIND).toList();
        if (!untyped.isEmpty()) {
            Fit fit = isWet(weather) && untyped.stream().anyMatch(Garment::rainReady) || isBand(weather, Band.COLD)
                    ? Fit.RECOMMENDED : isBand(weather, Band.HOT) ? Fit.NOT_TODAY : Fit.OPTIONAL;
            extras.add(new Extra(ClothingCategory.OUTERWEAR, Optional.empty(), fit,
                    reason(ClothingType.JACKET, fit, occasion, weather, untyped), untyped, Optional.empty()));
        }
        return extras.stream().sorted(Comparator.comparing(Extra::category).thenComparing(Extra::fit)).toList();
    }

    private static boolean isKind(Garment garment, ClothingType type) {
        return garment.type().map(value -> value == type).orElse(garment.category() == ClothingCategory.ACCESSORY
                && type == ClothingType.OTHER_ACCESSORY);
    }

    private static Fit fit(ClothingType type, Occasion occasion, Optional<DayWeather> weather, List<Garment> owned) {
        if (isWet(weather) && (owned.stream().anyMatch(Garment::rainReady)
                || owned.isEmpty() && (type == ClothingType.JACKET || type == ClothingType.OTHER_ACCESSORY))) {
            return Fit.RECOMMENDED;
        }
        boolean cold = isBand(weather, Band.COLD);
        boolean warm = isBand(weather, Band.WARM) || isBand(weather, Band.HOT);
        return switch (type) {
            case COAT, PULLOVER, SWEATER_HOODIE, GLOVES -> cold ? Fit.RECOMMENDED : warm ? Fit.NOT_TODAY : Fit.OPTIONAL;
            case SCARF -> cold ? Fit.RECOMMENDED
                    : warm && occasion != Occasion.ETHNIC_FESTIVE ? Fit.NOT_TODAY : Fit.OPTIONAL;
            case JACKET, BLAZER -> cold || isBand(weather, Band.MILD) ? Fit.RECOMMENDED
                    : isBand(weather, Band.HOT) && type == ClothingType.JACKET ? Fit.NOT_TODAY : Fit.OPTIONAL;
            case CAP -> warm ? Fit.RECOMMENDED : Fit.OPTIONAL;
            default -> type.isJewellery() && Stylist.isDressy(occasion) ? Fit.RECOMMENDED : Fit.OPTIONAL;
        };
    }

    private static String reason(ClothingType type, Fit fit, Occasion occasion, Optional<DayWeather> weather,
                                 List<Garment> owned) {
        if (fit == Fit.NOT_TODAY) {
            return "Better for a colder day";
        }
        boolean sheds = owned.stream().anyMatch(Garment::rainReady)
                || owned.isEmpty() && (type == ClothingType.JACKET || type == ClothingType.OTHER_ACCESSORY);
        if (isWet(weather) && sheds) {
            return "Rain or snow is likely";
        }
        boolean cold = isBand(weather, Band.COLD);
        return switch (type) {
            case JACKET, BLAZER, PULLOVER, SWEATER_HOODIE, COAT, GLOVES -> cold
                    ? "Adds warmth when it feels like " + weather.orElseThrow().feelsLikeC() + "°C"
                    : "An optional layer if it turns cooler";
            case SCARF -> cold ? "Adds warmth when it feels like " + weather.orElseThrow().feelsLikeC() + "°C"
                    : "Adds colour or texture";
            case CAP -> fit == Fit.RECOMMENDED ? "Shade on a warm day" : "A relaxed touch";
            case BAG -> "Carries your things";
            default -> type.isJewellery() && Stylist.isDressy(occasion) ? "Dresses it up" : "A small finishing touch";
        };
    }

    /** Whether to suggest getting one for the occasion. What the user owns is judged by its own tags. */
    private static boolean suits(ClothingType type, Occasion occasion) {
        return switch (type) {
            case JACKET -> occasion != Occasion.FORMAL;
            case BLAZER -> Set.of(Occasion.COLLEGE_OFFICE, Occasion.FORMAL, Occasion.PARTY).contains(occasion);
            case PULLOVER -> Set.of(Occasion.COLLEGE_OFFICE, Occasion.CASUAL).contains(occasion);
            case SWEATER_HOODIE, CAP -> Set.of(Occasion.CASUAL, Occasion.GYM).contains(occasion);
            case BAG, OTHER_ACCESSORY -> true;
            default -> occasion != Occasion.GYM;
        };
    }

    private static String idea(ClothingType type, Occasion occasion, Optional<DayWeather> weather) {
        boolean festive = occasion == Occasion.ETHNIC_FESTIVE;
        boolean party = occasion == Occasion.PARTY;
        boolean gym = occasion == Occasion.GYM;
        boolean cold = isBand(weather, Band.COLD);
        return switch (type) {
            case JACKET -> isWet(weather) ? "a rain jacket" : festive ? "a Nehru jacket or an embroidered shrug"
                    : gym ? "a light track jacket" : party ? "a leather or satin jacket" : "a denim or bomber jacket";
            case BLAZER -> party ? "a velvet or fitted blazer" : "a tailored blazer";
            case PULLOVER -> "a fine-knit pullover";
            case SWEATER_HOODIE -> gym ? "a zip-up hoodie" : "a soft sweater or hoodie";
            case COAT -> "a long wool coat";
            case EARRINGS -> festive ? "jhumkas or chandbalis" : party ? "statement earrings" : "small studs or hoops";
            case BRACELET -> festive ? "bangles or a kada" : "a slim bracelet";
            case RING -> festive || party ? "a cocktail ring" : "a simple band";
            case NECKLACE -> festive ? "a choker or layered necklace" : party ? "a statement necklace"
                    : "a fine chain or pendant";
            case OTHER_JEWELLERY -> festive ? "a maang tikka, brooch or anklet" : "a brooch or an anklet";
            case BAG -> switch (occasion) {
                case ETHNIC_FESTIVE -> "a potli or an embroidered clutch";
                case PARTY -> "a clutch or small sling";
                case COLLEGE_OFFICE -> "a structured tote or laptop bag";
                case FORMAL -> "a sleek handbag or briefcase";
                case GYM -> "a duffel bag";
                case CASUAL -> "a sling or tote bag";
            };
            case SCARF -> festive ? "a silk or embroidered dupatta" : cold ? "a warm wool scarf"
                    : "a light printed scarf";
            case CAP -> cold ? "a knitted beanie" : gym ? "a sweat-wicking cap" : "a baseball cap or sun hat";
            case GLOVES -> "knitted or leather gloves";
            default -> isWet(weather) ? "an umbrella" : gym ? "a sweatband or sports watch" : "a watch or a belt";
        };
    }

    private static boolean isBand(Optional<DayWeather> weather, Band band) {
        return weather.filter(value -> value.band() == band).isPresent();
    }

    private static boolean isWet(Optional<DayWeather> weather) {
        return weather.map(DayWeather::isWet).orElse(false);
    }
}
