package com.kuador.platodo.api.complexes.infrastructure.web;

/** Tenant-host paths of the «Public complex» operations of {@code contracts/public-complexes.openapi.yaml}. */
final class PublicComplexPaths {

    static final String V1 = "/api/v1";
    static final String COMPLEX = V1 + "/public/complex";
    static final String PHOTO = COMPLEX + "/photos/{photoId}";
    static final String COURT_AVAILABILITY = V1 + "/public/courts/{courtId}/availability";

    private PublicComplexPaths() {
    }
}
