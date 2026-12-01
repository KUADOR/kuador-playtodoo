package com.kuador.platodo.api.locations.application;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.transaction.support.TransactionOperations;

import com.kuador.platodo.api.identity.application.port.in.CapabilityGuard;
import com.kuador.platodo.api.identity.application.port.in.PlatformCaller;
import com.kuador.platodo.api.identity.domain.Capability;
import com.kuador.platodo.api.locations.application.port.out.Cities;
import com.kuador.platodo.api.locations.application.port.out.LocationChanges;
import com.kuador.platodo.api.locations.domain.City;
import com.kuador.platodo.api.locations.domain.InvalidLocationException;
import com.kuador.platodo.api.locations.domain.LocationChange;

/**
 * Cities of the tag «Location catalog»: the SUPER_ADMIN, or an operator with {@code LOCATION_CATALOG_MANAGE} (D23),
 * lists, adds, renames, deactivates and reactivates them from the backoffice. Every effective change is audited in
 * the same transaction. A city is never deleted (D20).
 */
public final class ManageCities {

    private final CapabilityGuard guard;
    private final Cities cities;
    private final LocationChanges changes;
    private final TransactionOperations globalTransaction;
    private final Clock clock;

    public ManageCities(CapabilityGuard guard, Cities cities, LocationChanges changes,
            TransactionOperations globalTransaction, Clock clock) {
        this.guard = guard;
        this.cities = cities;
        this.changes = changes;
        this.globalTransaction = globalTransaction;
        this.clock = clock;
    }

    public List<City> list(Optional<Boolean> active) {
        guard.require(Capability.LOCATION_CATALOG_MANAGE);
        return cities.list(active);
    }

    /**
     * @throws InvalidLocationException   if a field breaks a rule of the catalog
     * @throws LocationNameTakenException if another city of the country has the name
     * @throws DpaCodeTakenException      if another city has the DPA code
     */
    public City create(String name, String countryCode, String dpaCode) {
        PlatformCaller caller = guard.require(Capability.LOCATION_CATALOG_MANAGE);
        City city = City.create(UUID.randomUUID(), name, countryCode, dpaCode);
        globalTransaction.executeWithoutResult(status -> {
            cities.insert(city);
            changes.record(LocationChange.of(null, city, caller.id(), clock.instant()));
        });
        return city;
    }

    /**
     * @throws CityNotFoundException      if there is no such city
     * @throws InvalidLocationException   if the name breaks a rule of the catalog
     * @throws LocationNameTakenException if another city of the country has the name
     */
    public City update(UUID cityId, String name, boolean active) {
        PlatformCaller caller = guard.require(Capability.LOCATION_CATALOG_MANAGE);
        return globalTransaction.execute(status -> {
            City current = cities.lock(cityId).orElseThrow(CityNotFoundException::new);
            City changed = current.change(name, active);
            if (!changed.equals(current)) {
                cities.update(changed);
                changes.record(LocationChange.of(current, changed, caller.id(), clock.instant()));
            }
            return changed;
        });
    }
}
