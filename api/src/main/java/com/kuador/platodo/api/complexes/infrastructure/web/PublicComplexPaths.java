package com.kuador.platodo.api.complexes.infrastructure.web;

/**
 * Tenant-host paths of the «Public complex» and «Public profile» operations of
 * {@code contracts/public-complexes.openapi.yaml}.
 */
final class PublicComplexPaths {

    static final String V1 = "/api/v1";
    static final String COMPLEX = V1 + "/public/complex";
    static final String PHOTO = COMPLEX + "/photos/{photoId}";
    static final String COURT_AVAILABILITY = V1 + "/public/courts/{courtId}/availability";
    static final String PUBLIC_PROFILE = V1 + "/public-profile";
    static final String PROFILE_PHOTOS = PUBLIC_PROFILE + "/photos";
    static final String PROFILE_PHOTO = PROFILE_PHOTOS + "/{photoId}";
    static final String PROFILE_PHOTO_ORDER = PROFILE_PHOTOS + "/order";
    static final String PROFILE_PHOTO_COVER = PROFILE_PHOTO + "/cover";

    private PublicComplexPaths() {
    }
}
