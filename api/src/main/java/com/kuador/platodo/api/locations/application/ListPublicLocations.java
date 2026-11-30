package com.kuador.platodo.api.locations.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.locations.application.port.out.Cities;
import com.kuador.platodo.api.locations.application.port.out.Zones;
import com.kuador.platodo.api.locations.domain.City;
import com.kuador.platodo.api.locations.domain.Zone;

/**
 * Tag «Public locations» (without session): the chained lists of active cities and zones of the public profile in
 * {@code app}. Inactive ones are never offered (D20).
 */
public final class ListPublicLocations {

    private static final Optional<Boolean> ONLY_ACTIVE = Optional.of(true);

    private final Cities cities;
    private final Zones zones;

    public ListPublicLocations(Cities cities, Zones zones) {
        this.cities = cities;
        this.zones = zones;
    }

    public List<City> activeCities() {
        return cities.list(ONLY_ACTIVE);
    }

    /** @throws CityNotFoundException if the city does not exist or is inactive */
    public List<Zone> activeZonesOf(UUID cityId) {
        cities.find(cityId).filter(City::active).orElseThrow(CityNotFoundException::new);
        return zones.ofCity(cityId, ONLY_ACTIVE);
    }
}
