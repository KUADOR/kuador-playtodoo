package com.kuador.platodo.api.complexes.infrastructure.persistence.global;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.port.out.ComplexCatalog;
import com.kuador.platodo.api.complexes.domain.CatalogEntry;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

/**
 * The lifecycle columns of the catalog through the global persistence unit. The lifecycle (inside the transaction of
 * the change) and {@link JpaPublicProfileCatalog} (after the commit of the complex) write the same row from different
 * transactions, so every write locks the row first: neither overwrites the columns the other just committed.
 */
public final class JpaComplexCatalog implements ComplexCatalog {

    private final EntityManager global;

    /** {@code global} must be an entity manager of the global persistence unit. */
    public JpaComplexCatalog(EntityManager global) {
        this.global = global;
    }

    @Override
    public void show(CatalogEntry entry, Instant at) {
        lockedRowOf(entry.tenantId()).ifPresentOrElse(
                row -> row.show(entry, at),
                () -> global.persist(ComplexCatalogEntity.listed(entry, at)));
        global.flush();
    }

    @Override
    public void hide(UUID tenantId, Instant at) {
        lockedRowOf(tenantId).ifPresent(row -> row.hide(at));
        global.flush();
    }

    @Override
    public void changeSubdomain(UUID tenantId, String subdomain, Instant at) {
        lockedRowOf(tenantId).ifPresent(row -> row.changeSubdomain(subdomain, at));
        global.flush();
    }

    @Override
    public void remove(UUID tenantId) {
        lockedRowOf(tenantId).ifPresent(global::remove);
        global.flush();
    }

    private Optional<ComplexCatalogEntity> lockedRowOf(UUID tenantId) {
        return Optional.ofNullable(global.find(ComplexCatalogEntity.class, tenantId, LockModeType.PESSIMISTIC_WRITE));
    }
}
