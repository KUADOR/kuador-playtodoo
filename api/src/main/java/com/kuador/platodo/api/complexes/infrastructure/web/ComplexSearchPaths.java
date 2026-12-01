package com.kuador.platodo.api.complexes.infrastructure.web;

/**
 * Global-host paths of the search: tag «Search» of {@code contracts/public-complexes.openapi.yaml} and the zone
 * suggestions of tag «Public locations» of {@code contracts/locations.openapi.yaml}.
 */
final class ComplexSearchPaths {

    static final String NEARBY = PublicComplexPaths.V1 + "/public/complexes/nearby";
    static final String BY_ZONE = PublicComplexPaths.V1 + "/public/complexes/by-zone";
    static final String ZONE_SUGGESTIONS = PublicComplexPaths.V1 + "/public/locations/zones/suggestions";

    private ComplexSearchPaths() {
    }
}
