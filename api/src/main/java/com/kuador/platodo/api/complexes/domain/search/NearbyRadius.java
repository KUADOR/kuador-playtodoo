package com.kuador.platodo.api.complexes.domain.search;

/**
 * Radius rule of the search of nearby complexes (ADR-008, D4; answered by the Equipo Kuador): search at 10 km and, when
 * fewer than 10 visible complexes are found, widen to 15 km. No complex farther than 15 km is ever listed.
 */
public enum NearbyRadius {

    DEFAULT(10),
    EXPANDED(15);

    /** Fewer complexes than this within the default radius widen the search. */
    public static final int MIN_RESULTS = 10;

    private final int km;

    NearbyRadius(int km) {
        this.km = km;
    }

    public int km() {
        return km;
    }

    /** The radius to list, given how many visible complexes the default radius holds. */
    public static NearbyRadius forFoundWithinDefault(long found) {
        return found < MIN_RESULTS ? EXPANDED : DEFAULT;
    }

    public boolean expanded() {
        return this == EXPANDED;
    }
}
