package com.kuador.platodo.api.locations.infrastructure.web;

/** Paths of {@code contracts/locations.openapi.yaml}, all on the global host. */
final class LocationsApiPaths {

    static final String PUBLIC_CITIES = "/api/v1/public/locations/cities";
    static final String PUBLIC_CITY_ZONES = PUBLIC_CITIES + "/{cityId}/zones";
    static final String CITIES = "/api/v1/locations/cities";
    static final String CITY = CITIES + "/{cityId}";
    static final String ZONES = "/api/v1/locations/zones";
    static final String ZONE = ZONES + "/{zoneId}";

    private LocationsApiPaths() {
    }
}
