package com.kuador.platodo.api.complexes.infrastructure.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.kuador.platodo.api.complexes.application.port.out.PhotoStore;
import com.kuador.platodo.api.tenancy.domain.event.TenantPurged;

/**
 * «Borrar todo» (ADR-016) includes the photos of a purged complex: its schema, and with it the rows of the photos, is
 * already gone, so the files are deleted only after the purge commits; a purge that rolls back keeps them. Files are
 * not transactional: if deleting fails, the error is logged with the tenant so a person can remove the directory,
 * and the purge is not undone.
 */
public final class PurgedPhotosListener {

    private static final Logger log = LoggerFactory.getLogger(PurgedPhotosListener.class);

    private final PhotoStore photos;

    public PurgedPhotosListener(PhotoStore photos) {
        this.photos = photos;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(TenantPurged purged) {
        try {
            photos.deleteAllOf(purged.tenantId());
        } catch (RuntimeException error) {
            log.error("Could not delete the photos of purged tenant {}", purged.tenantId().value(), error);
        }
    }
}
