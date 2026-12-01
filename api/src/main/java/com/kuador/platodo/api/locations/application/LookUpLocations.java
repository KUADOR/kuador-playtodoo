package com.kuador.platodo.api.locations.application;

import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.locations.application.port.in.LocationLookup;
import com.kuador.platodo.api.locations.application.port.out.Cities;
import com.kuador.platodo.api.locations.application.port.out.Zones;
import com.kuador.platodo.api.locations.domain.City;
import com.kuador.platodo.api.locations.domain.Zone;

/** {@link LocationLookup} on the catalog of cities and zones. */
public final class LookUpLocations implements LocationLookup {

    private final Cities cities;
    private final Zones zones;

    public LookUpLocations(Cities cities, Zones zones) {
        this.cities = cities;
        this.zones = zones;
    }

    @Override
    public Optional<CityAndZone> find(UUID cityId, UUID zoneId) {
        return zones.find(zoneId)
                .filter(zone -> zone.cityId().equals(cityId))
                .flatMap(zone -> cities.find(cityId).map(city -> pair(city, zone)));
    }

    private static CityAndZone pair(City city, Zone zone) {
        return new CityAndZone(city.id(), city.name(), city.active(), zone.id(), zone.name(), zone.active());
    }
}
