package com.kuador.platodo.api.complexes.infrastructure.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionOperations;

import com.kuador.platodo.api.complexes.application.SyncPublicProfile;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged;

/**
 * Upserts the public profile of a complex into the global catalog after the commit of the change in its tenant schema
 * (ADR-008, D2), so the catalog never shows a change that was rolled back. The write runs in a new global transaction
 * and is retried; if it still fails, the error is logged and swallowed: the change of the complex is already committed
 * and its owner must not see it fail. The catalog stays stale until the next change of the profile (full
 * reconciliation per tenant is technical debt of ADR-008). A snapshot published outside a transaction is applied at
 * once. The log names only the tenant: the profile carries no personal data, but it is not needed to diagnose.
 */
public final class CatalogSyncListener {

    private static final Logger log = LoggerFactory.getLogger(CatalogSyncListener.class);

    private final SyncPublicProfile sync;
    private final TransactionOperations newGlobalTransaction;
    private final RetryTemplate retry;

    /** {@code newGlobalTransaction} must open a new transaction of the global unit (REQUIRES_NEW). */
    public CatalogSyncListener(SyncPublicProfile sync, TransactionOperations newGlobalTransaction,
            RetryTemplate retry) {
        this.sync = sync;
        this.newGlobalTransaction = newGlobalTransaction;
        this.retry = retry;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(PublicProfileChanged changed) {
        try {
            retry.execute(() -> {
                newGlobalTransaction.executeWithoutResult(status -> sync.apply(changed));
                return null;
            });
        } catch (RetryException exhausted) {
            log.error("Could not sync the public profile of tenant {} into the catalog after {} retries",
                    changed.tenantId().value(), exhausted.getRetryCount(), exhausted.getLastException());
        }
    }
}
