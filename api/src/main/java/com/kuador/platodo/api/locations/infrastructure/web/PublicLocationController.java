package com.kuador.platodo.api.locations.infrastructure.web;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.kuador.platodo.api.locations.application.ListPublicLocations;
import com.kuador.platodo.api.locations.infrastructure.web.PublicLocationResponses.PublicCity;
import com.kuador.platodo.api.locations.infrastructure.web.PublicLocationResponses.PublicZone;

/**
 * Chained lists of the tag «Public locations» of {@code contracts/locations.openapi.yaml}; global host, no session.
 * The zone suggestions of the same tag belong to the search of complexes.
 */
@RestController
class PublicLocationController {

    private final ListPublicLocations listPublicLocations;

    PublicLocationController(ListPublicLocations listPublicLocations) {
        this.listPublicLocations = listPublicLocations;
    }

    @GetMapping(LocationsApiPaths.PUBLIC_CITIES)
    List<PublicCity> cities() {
        return listPublicLocations.activeCities().stream().map(PublicCity::of).toList();
    }

    @GetMapping(LocationsApiPaths.PUBLIC_CITY_ZONES)
    List<PublicZone> zones(@PathVariable UUID cityId) {
        return listPublicLocations.activeZonesOf(cityId).stream().map(PublicZone::of).toList();
    }
}
