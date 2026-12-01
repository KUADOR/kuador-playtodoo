package com.kuador.platodo.api.complexes.application.port.out;

import java.time.Instant;

import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged;

/**
 * The public profile columns of the global catalog of complexes ({@code global.complex_catalog}, ADR-008). Writes
 * join the global transaction of the caller.
 */
public interface PublicProfileCatalog {

    /**
     * Writes the snapshot into the row of its complex, creating the row (not active) when it has none. Idempotent: the
     * same snapshot twice leaves the same row, and a snapshot older than the one already applied changes nothing. Never
     * changes whether the complex is active nor its subdomain: the lifecycle of Tenancy owns both.
     */
    void upsert(PublicProfileChanged profile, Instant at);
}
