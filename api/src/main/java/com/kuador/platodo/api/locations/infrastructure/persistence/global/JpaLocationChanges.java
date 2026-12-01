package com.kuador.platodo.api.locations.infrastructure.persistence.global;

import com.kuador.platodo.api.locations.application.port.out.LocationChanges;
import com.kuador.platodo.api.locations.domain.LocationChange;

import jakarta.persistence.EntityManager;

/** Audit of the catalog through the global persistence unit. */
public final class JpaLocationChanges implements LocationChanges {

    private final EntityManager global;

    /** {@code global} must be an entity manager of the global persistence unit. */
    public JpaLocationChanges(EntityManager global) {
        this.global = global;
    }

    @Override
    public void record(LocationChange change) {
        global.persist(new LocationChangeEntity(change));
        global.flush();
    }
}
