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
import com.kuador.platodo.api.locations.application.port.out.Zones;
import com.kuador.platodo.api.locations.domain.InvalidLocationException;
import com.kuador.platodo.api.locations.domain.LocationChange;
import com.kuador.platodo.api.locations.domain.Zone;
import com.kuador.platodo.api.locations.domain.ZoneType;

/**
 * Zones of the tag «Location catalog»: the SUPER_ADMIN, or an operator with {@code LOCATION_CATALOG_MANAGE} (D23),
 * lists, adds, renames, deactivates and reactivates them from the backoffice. Every effective change is audited in
 * the same transaction. A zone is never deleted (D20); complexes that use an inactive zone keep it.
 */
public final class ManageZones {

    private final CapabilityGuard guard;
    private final Cities cities;
    private final Zones zones;
    private final LocationChanges changes;
    private final TransactionOperations globalTransaction;
    private final Clock clock;

    public ManageZones(CapabilityGuard guard, Cities cities, Zones zones, LocationChanges changes,
            TransactionOperations globalTransaction, Clock clock) {
        this.guard = guard;
        this.cities = cities;
        this.zones = zones;
        this.changes = changes;
        this.globalTransaction = globalTransaction;
        this.clock = clock;
    }

    /** @throws CityNotFoundException if there is no such city */
    public List<Zone> list(UUID cityId, Optional<Boolean> active) {
        guard.require(Capability.LOCATION_CATALOG_MANAGE);
        cities.find(cityId).orElseThrow(CityNotFoundException::new);
        return zones.ofCity(cityId, active);
    }

    /**
     * Adds a zone to a city, active or not.
     *
     * @throws InvalidLocationException   if a field breaks a rule of the catalog
     * @throws CityNotFoundException      if there is no such city
     * @throws LocationNameTakenException if another zone of the city has the name
     * @throws DpaCodeTakenException      if another zone has the DPA code
     */
    public Zone create(UUID cityId, String name, ZoneType type, String dpaCode) {
        PlatformCaller caller = guard.require(Capability.LOCATION_CATALOG_MANAGE);
        Zone zone = Zone.create(UUID.randomUUID(), cityId, name, type, dpaCode);
        globalTransaction.executeWithoutResult(status -> {
            cities.lock(cityId).orElseThrow(CityNotFoundException::new);
            zones.insert(zone);
            changes.record(LocationChange.of(null, zone, caller.id(), clock.instant()));
        });
        return zone;
    }

    /**
     * @throws ZoneNotFoundException      if there is no such zone
     * @throws InvalidLocationException   if the name breaks a rule of the catalog
     * @throws LocationNameTakenException if another zone of the city has the name
     */
    public Zone update(UUID zoneId, String name, boolean active) {
        PlatformCaller caller = guard.require(Capability.LOCATION_CATALOG_MANAGE);
        return globalTransaction.execute(status -> {
            Zone current = zones.lock(zoneId).orElseThrow(ZoneNotFoundException::new);
            Zone changed = current.change(name, active);
            if (!changed.equals(current)) {
                zones.update(changed);
                changes.record(LocationChange.of(current, changed, caller.id(), clock.instant()));
            }
            return changed;
        });
    }
}
