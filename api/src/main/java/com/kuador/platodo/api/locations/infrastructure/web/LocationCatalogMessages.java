package com.kuador.platodo.api.locations.infrastructure.web;

import java.util.UUID;

import com.kuador.platodo.api.locations.domain.City;
import com.kuador.platodo.api.locations.domain.Zone;
import com.kuador.platodo.api.locations.domain.ZoneType;

/** Request and response schemas of the tag «Location catalog» of {@code contracts/locations.openapi.yaml}. */
final class LocationCatalogMessages {

    private LocationCatalogMessages() {
    }

    record CreateCityRequest(String name, String countryCode, String dpaCode) {
    }

    record CreateZoneRequest(UUID cityId, String name, ZoneType type, String dpaCode) {
    }

    /** {@code UpdateCityRequest} and {@code UpdateZoneRequest}: both fields are required. */
    record UpdateLocationRequest(String name, Boolean active) {

        boolean requiredActive() {
            if (active == null) {
                throw new InvalidLocationsRequestException("active is required");
            }
            return active;
        }
    }

    record CityResponse(UUID id, String name, String countryCode, String dpaCode, boolean active) {

        static CityResponse of(City city) {
            return new CityResponse(city.id(), city.name(), city.countryCode(), city.dpaCode(), city.active());
        }
    }

    record ZoneResponse(UUID id, UUID cityId, String name, ZoneType type, String dpaCode, boolean active) {

        static ZoneResponse of(Zone zone) {
            return new ZoneResponse(zone.id(), zone.cityId(), zone.name(), zone.type(), zone.dpaCode(),
                    zone.active());
        }
    }
}
