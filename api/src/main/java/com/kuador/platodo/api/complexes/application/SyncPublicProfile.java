package com.kuador.platodo.api.complexes.application;

import java.time.Clock;

import com.kuador.platodo.api.complexes.application.port.out.PublicProfileCatalog;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged;

/**
 * Keeps the public profile of each complex in the global catalog (ADR-008, D2): the snapshot of
 * {@link PublicProfileChanged} replaces the profile columns of its row. Reads and writes only the global schema; the
 * complex is visible in the search only while it is active and its profile is complete (D13).
 */
public final class SyncPublicProfile {

    private final PublicProfileCatalog catalog;
    private final Clock clock;

    public SyncPublicProfile(PublicProfileCatalog catalog, Clock clock) {
        this.catalog = catalog;
        this.clock = clock;
    }

    public void apply(PublicProfileChanged changed) {
        catalog.upsert(changed, clock.instant());
    }
}
