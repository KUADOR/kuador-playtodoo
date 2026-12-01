package com.kuador.platodo.api.locations.application.port.in;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Lets other modules check and name a city and zone of the location catalog (the {@code UbicacionesCatalogo} port of
 * ADR-008), for example when the owner of a complex saves its public profile. Reads only the reference tables of the
 * global schema, which hold no data of any complex.
 */
public interface LocationLookup {

    /**
     * The city and the zone, in any state, when the zone belongs to the city; empty when either does not exist or the
     * zone belongs to another city.
     */
    Optional<CityAndZone> find(UUID cityId, UUID zoneId);

    /** A city and one of its zones with their current names. */
    record CityAndZone(UUID cityId, String cityName, boolean cityActive, UUID zoneId, String zoneName,
            boolean zoneActive) {

        public CityAndZone {
            Objects.requireNonNull(cityId, "cityId");
            Objects.requireNonNull(cityName, "cityName");
            Objects.requireNonNull(zoneId, "zoneId");
            Objects.requireNonNull(zoneName, "zoneName");
        }

        /** Both are active, so a profile may choose them now (D20: inactive ones are never offered). */
        public boolean selectable() {
            return cityActive && zoneActive;
        }
    }
}
