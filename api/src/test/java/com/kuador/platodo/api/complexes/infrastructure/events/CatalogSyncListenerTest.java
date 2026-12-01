package com.kuador.platodo.api.complexes.infrastructure.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.transaction.support.TransactionOperations;

import com.kuador.platodo.api.complexes.application.SyncPublicProfile;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfileCatalog;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;

/** D2: the sync after the commit retries a failing write and never propagates its failure to the publisher. */
class CatalogSyncListenerTest {

    private static final int RETRIES = 3;
    private static final Instant AT = Instant.parse("2026-12-01T14:00:00Z");
    private static final PublicProfileChanged PROFILE = new PublicProfileChanged(
            new TenantId("5f1c2a3b-4d5e-4f6a-8b7c-9d0e1f2a3b4c"), "canchas-el-sol", "Canchas El Sol", null, null, null,
            null, null, null, false, AT);

    @Test
    void aTransientFailureIsRetried() {
        FailingCatalog catalog = new FailingCatalog(2);

        listenerOver(catalog).on(PROFILE);

        assertThat(catalog.attempts).isEqualTo(3);
        assertThat(catalog.applied).containsExactly(PROFILE);
    }

    @Test
    void aPersistentFailureIsSwallowedAfterTheRetries() {
        FailingCatalog catalog = new FailingCatalog(Integer.MAX_VALUE);

        assertThatNoException().isThrownBy(() -> listenerOver(catalog).on(PROFILE));
        assertThat(catalog.attempts).isEqualTo(1 + RETRIES);
        assertThat(catalog.applied).isEmpty();
    }

    private static CatalogSyncListener listenerOver(PublicProfileCatalog catalog) {
        RetryTemplate retry = new RetryTemplate(RetryPolicy.builder()
                .maxRetries(RETRIES)
                .delay(Duration.ZERO)
                .build());
        return new CatalogSyncListener(new SyncPublicProfile(catalog, Clock.fixed(AT, ZoneOffset.UTC)),
                TransactionOperations.withoutTransaction(), retry);
    }

    /** Fails the first {@code failures} writes. */
    private static final class FailingCatalog implements PublicProfileCatalog {

        private final int failures;
        private final List<PublicProfileChanged> applied = new ArrayList<>();
        private int attempts;

        private FailingCatalog(int failures) {
            this.failures = failures;
        }

        @Override
        public void upsert(PublicProfileChanged profile, Instant at) {
            attempts++;
            if (attempts <= failures) {
                throw new IllegalStateException("Simulated failure of the catalog");
            }
            applied.add(profile);
        }
    }
}
