package com.kuador.platodo.api.locations.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.locations.application.DpaCodeTakenException;
import com.kuador.platodo.api.locations.application.LocationNameTakenException;
import com.kuador.platodo.api.locations.domain.Zone;

/**
 * Zones of the location catalog ({@code global.location_zone}). Writes join the global transaction of the caller.
 * Name (within the city) and DPA code uniqueness are enforced by unique indexes.
 */
public interface Zones {

    /** Zones of {@code cityId} ordered by name; only active or only inactive ones when {@code active} is present. */
    List<Zone> ofCity(UUID cityId, Optional<Boolean> active);

    Optional<Zone> find(UUID id);

    /** The zone locked until the end of the transaction, so concurrent changes of it are applied one at a time. */
    Optional<Zone> lock(UUID id);

    /**
     * @throws LocationNameTakenException if another zone of the city has the same normalized name
     * @throws DpaCodeTakenException      if another zone has the DPA code
     */
    void insert(Zone zone);

    /** @throws LocationNameTakenException if another zone of the city has the same normalized name */
    void update(Zone zone);
}
