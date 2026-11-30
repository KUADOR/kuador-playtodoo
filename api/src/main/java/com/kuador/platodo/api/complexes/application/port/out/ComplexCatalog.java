package com.kuador.platodo.api.complexes.application.port.out;

import java.time.Instant;
import java.util.UUID;

import com.kuador.platodo.api.complexes.domain.CatalogEntry;

/**
 * The global catalog of complexes ({@code global.complex_catalog}). Writes join the global transaction of the caller,
 * so they commit or roll back with the lifecycle change that triggers them.
 */
public interface ComplexCatalog {

    /**
     * Marks the complex active at the subdomain of {@code entry}, creating its row if it had none. It is visible in the
     * search only while its public profile is complete as well (D13).
     */
    void show(CatalogEntry entry, Instant at);

    /** Marks the complex not active, so it is not visible; a complex without a row stays without one. */
    void hide(UUID tenantId, Instant at);

    /** Moves a listed complex to its new subdomain; a complex without a row stays without one. */
    void changeSubdomain(UUID tenantId, String subdomain, Instant at);

    /** Deletes the row of a purged complex (ADR-016); a complex without a row stays without one. */
    void remove(UUID tenantId);
}
