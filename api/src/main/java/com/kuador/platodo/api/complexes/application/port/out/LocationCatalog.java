package com.kuador.platodo.api.complexes.application.port.out;

import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles.LocationName;

/**
 * The city and zone catalog of the Locations module, as the public profile needs it (the {@code UbicacionesCatalogo}
 * port of ADR-008). Reads only reference tables of the global schema.
 */
public interface LocationCatalog {

    /**
     * The city and zone with their current names, when the zone belongs to the city, in any state: a profile keeps
     * showing a city or zone that Kuador deactivated later (D20).
     */
    Optional<Placement> find(UUID cityId, UUID zoneId);

    /** @param selectable both city and zone are active, so a profile may choose them now */
    record Placement(LocationName city, LocationName zone, boolean selectable) {
    }
}
