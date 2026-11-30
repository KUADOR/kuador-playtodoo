package com.kuador.platodo.api.locations.infrastructure.web;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.kuador.platodo.api.locations.application.ManageCities;
import com.kuador.platodo.api.locations.application.ManageZones;
import com.kuador.platodo.api.locations.domain.City;
import com.kuador.platodo.api.locations.domain.Zone;
import com.kuador.platodo.api.locations.infrastructure.web.LocationCatalogMessages.CityResponse;
import com.kuador.platodo.api.locations.infrastructure.web.LocationCatalogMessages.CreateCityRequest;
import com.kuador.platodo.api.locations.infrastructure.web.LocationCatalogMessages.CreateZoneRequest;
import com.kuador.platodo.api.locations.infrastructure.web.LocationCatalogMessages.UpdateLocationRequest;
import com.kuador.platodo.api.locations.infrastructure.web.LocationCatalogMessages.ZoneResponse;

/**
 * Tag «Location catalog» of {@code contracts/locations.openapi.yaml}; global host, platform token. There is no DELETE:
 * cities and zones are only deactivated (D20).
 */
@RestController
class LocationCatalogController {

    private final ManageCities manageCities;
    private final ManageZones manageZones;

    LocationCatalogController(ManageCities manageCities, ManageZones manageZones) {
        this.manageCities = manageCities;
        this.manageZones = manageZones;
    }

    @GetMapping(LocationsApiPaths.CITIES)
    List<CityResponse> cities(@RequestParam(required = false) Boolean active) {
        return manageCities.list(Optional.ofNullable(active)).stream().map(CityResponse::of).toList();
    }

    @PostMapping(LocationsApiPaths.CITIES)
    ResponseEntity<CityResponse> createCity(@RequestBody CreateCityRequest request) {
        City city = manageCities.create(request.name(), request.countryCode(), request.dpaCode());
        URI location = URI.create(LocationsApiPaths.CITIES + "/" + city.id());
        return ResponseEntity.created(location).body(CityResponse.of(city));
    }

    @PutMapping(LocationsApiPaths.CITY)
    CityResponse updateCity(@PathVariable UUID cityId, @RequestBody UpdateLocationRequest request) {
        return CityResponse.of(manageCities.update(cityId, request.name(), request.requiredActive()));
    }

    @GetMapping(LocationsApiPaths.ZONES)
    List<ZoneResponse> zones(@RequestParam UUID cityId, @RequestParam(required = false) Boolean active) {
        return manageZones.list(cityId, Optional.ofNullable(active)).stream().map(ZoneResponse::of).toList();
    }

    @PostMapping(LocationsApiPaths.ZONES)
    ResponseEntity<ZoneResponse> createZone(@RequestBody CreateZoneRequest request) {
        Zone zone = manageZones.create(request.cityId(), request.name(), request.type(), request.dpaCode());
        URI location = URI.create(LocationsApiPaths.ZONES + "/" + zone.id());
        return ResponseEntity.created(location).body(ZoneResponse.of(zone));
    }

    @PutMapping(LocationsApiPaths.ZONE)
    ZoneResponse updateZone(@PathVariable UUID zoneId, @RequestBody UpdateLocationRequest request) {
        return ZoneResponse.of(manageZones.update(zoneId, request.name(), request.requiredActive()));
    }
}
