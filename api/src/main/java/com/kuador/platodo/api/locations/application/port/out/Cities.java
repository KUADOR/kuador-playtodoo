package com.kuador.platodo.api.locations.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.locations.application.DpaCodeTakenException;
import com.kuador.platodo.api.locations.application.LocationNameTakenException;
import com.kuador.platodo.api.locations.domain.City;

/**
 * Cities of the location catalog ({@code global.location_city}). Writes join the global transaction of the caller.
 * Name and DPA code uniqueness are enforced by unique indexes, so two concurrent requests never create duplicates.
 */
public interface Cities {

    /** Ordered by name; only active or only inactive ones when {@code active} is present. */
    List<City> list(Optional<Boolean> active);

    Optional<City> find(UUID id);

    /** The city locked until the end of the transaction, so concurrent changes of it are applied one at a time. */
    Optional<City> lock(UUID id);

    /**
     * @throws LocationNameTakenException if another city of the country has the same normalized name
     * @throws DpaCodeTakenException      if another city has the DPA code
     */
    void insert(City city);

    /** @throws LocationNameTakenException if another city of the country has the same normalized name */
    void update(City city);
}
