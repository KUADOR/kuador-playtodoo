package com.kuador.platodo.api.complexes.infrastructure.persistence.global;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.port.out.PublicProfileCatalog;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

/**
 * The public profile columns of the catalog through the global persistence unit. It locks the row before writing, as
 * {@link JpaComplexCatalog} does, so a lifecycle change and a profile change never overwrite each other. Two snapshots
 * that race to create the same row fail on its primary key; the sync retries and then finds it.
 */
public final class JpaPublicProfileCatalog implements PublicProfileCatalog {

    private final EntityManager global;

    /** {@code global} must be an entity manager of the global persistence unit. */
    public JpaPublicProfileCatalog(EntityManager global) {
        this.global = global;
    }

    @Override
    public void upsert(PublicProfileChanged profile, Instant at) {
        UUID tenantId = UUID.fromString(profile.tenantId().value());
        Optional.ofNullable(global.find(ComplexCatalogEntity.class, tenantId, LockModeType.PESSIMISTIC_WRITE))
                .ifPresentOrElse(
                        row -> row.applyProfile(profile, at),
                        () -> global.persist(ComplexCatalogEntity.fromProfile(profile, at)));
        global.flush();
    }
}
