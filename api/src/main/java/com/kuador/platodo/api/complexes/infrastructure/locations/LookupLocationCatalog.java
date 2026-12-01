package com.kuador.platodo.api.complexes.infrastructure.locations;

import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.port.out.LocationCatalog;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles.LocationName;
import com.kuador.platodo.api.locations.application.port.in.LocationLookup;
import com.kuador.platodo.api.locations.application.port.in.LocationLookup.CityAndZone;

/** Adapter of {@link LocationCatalog} on the public port of the Locations module. */
public final class LookupLocationCatalog implements LocationCatalog {

    private final LocationLookup lookup;

    public LookupLocationCatalog(LocationLookup lookup) {
        this.lookup = lookup;
    }

    @Override
    public Optional<Placement> find(UUID cityId, UUID zoneId) {
        return lookup.find(cityId, zoneId).map(LookupLocationCatalog::placementOf);
    }

    private static Placement placementOf(CityAndZone found) {
        return new Placement(new LocationName(found.cityId(), found.cityName()),
                new LocationName(found.zoneId(), found.zoneName()), found.selectable());
    }
}
