package com.kuador.platodo.api.locations.infrastructure.web;

import java.util.UUID;

import com.kuador.platodo.api.locations.domain.City;
import com.kuador.platodo.api.locations.domain.Zone;
import com.kuador.platodo.api.locations.domain.ZoneType;

/** Schemas {@code PublicCity} and {@code PublicZone} of {@code contracts/locations.openapi.yaml}. */
final class PublicLocationResponses {

    private PublicLocationResponses() {
    }

    record PublicCity(UUID id, String name) {

        static PublicCity of(City city) {
            return new PublicCity(city.id(), city.name());
        }
    }

    record PublicZone(UUID id, String name, ZoneType type) {

        static PublicZone of(Zone zone) {
            return new PublicZone(zone.id(), zone.name(), zone.type());
        }
    }
}
