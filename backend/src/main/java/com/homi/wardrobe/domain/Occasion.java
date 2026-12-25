package com.homi.wardrobe.domain;

import java.util.Set;

/** DATABASE.md §2.5 {@code occasion} (FR-WARD-01). */
public enum Occasion {
    COLLEGE_OFFICE, CASUAL, PARTY, FORMAL, ETHNIC_FESTIVE, GYM;

    /** Occasions close enough to lend one piece when there are too few outfits (ADR 0032). */
    Set<Occasion> related() {
        return switch (this) {
            case COLLEGE_OFFICE -> Set.of(FORMAL, CASUAL);
            case CASUAL -> Set.of(COLLEGE_OFFICE, PARTY);
            case PARTY -> Set.of(CASUAL, FORMAL, ETHNIC_FESTIVE);
            case FORMAL -> Set.of(COLLEGE_OFFICE);
            case ETHNIC_FESTIVE -> Set.of(PARTY);
            case GYM -> Set.of(CASUAL);
        };
    }
}
