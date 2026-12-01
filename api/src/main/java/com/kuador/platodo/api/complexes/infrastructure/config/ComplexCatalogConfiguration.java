package com.kuador.platodo.api.complexes.infrastructure.config;

import java.time.Clock;
import java.time.Duration;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionalEventListenerFactory;
import org.springframework.transaction.support.TransactionTemplate;

import com.kuador.platodo.api.complexes.application.SyncComplexCatalog;
import com.kuador.platodo.api.complexes.application.SyncPublicProfile;
import com.kuador.platodo.api.complexes.application.port.out.ComplexCatalog;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfileCatalog;
import com.kuador.platodo.api.complexes.infrastructure.events.CatalogSyncListener;
import com.kuador.platodo.api.complexes.infrastructure.events.TenantCatalogListener;
import com.kuador.platodo.api.complexes.infrastructure.persistence.global.JpaComplexCatalog;
import com.kuador.platodo.api.complexes.infrastructure.persistence.global.JpaPublicProfileCatalog;
import com.kuador.platodo.api.tenancy.application.port.in.TenantDirectory;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

/**
 * Global catalog of complexes (ADR-008, ADR-014), kept aligned with the lifecycle of Tenancy and with the public
 * profile of each complex.
 */
@Configuration(proxyBeanMethods = false)
class ComplexCatalogConfiguration {

    private static final String GLOBAL_ENTITY_MANAGER_FACTORY = "globalEntityManagerFactory";
    private static final String GLOBAL_TRANSACTIONS = "global";
    /**
     * The sync runs on the thread of the request that changed the profile, after its commit: three quick retries
     * (0.1 s, 0.2 s, 0.4 s) absorb a lock timeout or a lost connection without holding that request for long.
     */
    private static final long SYNC_RETRIES = 3;
    private static final Duration SYNC_FIRST_DELAY = Duration.ofMillis(100);
    private static final double SYNC_DELAY_MULTIPLIER = 2;

    private final EntityManager global;

    ComplexCatalogConfiguration(@Qualifier(GLOBAL_ENTITY_MANAGER_FACTORY) EntityManagerFactory global) {
        this.global = SharedEntityManagerCreator.createSharedEntityManager(global);
    }

    /**
     * Without it nothing registers {@code @TransactionalEventListener}: there is no transaction auto-configuration.
     */
    @Bean
    static TransactionalEventListenerFactory catalogTransactionalEventListenerFactory() {
        return new TransactionalEventListenerFactory();
    }

    @Bean
    ComplexCatalog complexCatalog() {
        return new JpaComplexCatalog(global);
    }

    @Bean
    PublicProfileCatalog publicProfileCatalog() {
        return new JpaPublicProfileCatalog(global);
    }

    @Bean
    TenantCatalogListener tenantCatalogListener(ComplexCatalog catalog, TenantDirectory directory) {
        return new TenantCatalogListener(new SyncComplexCatalog(catalog, directory));
    }

    @Bean
    CatalogSyncListener catalogSyncListener(PublicProfileCatalog catalog,
            @Qualifier(GLOBAL_TRANSACTIONS) PlatformTransactionManager globalTx, ObjectProvider<Clock> clock) {
        TransactionTemplate newGlobalTransaction = new TransactionTemplate(globalTx);
        newGlobalTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        RetryTemplate retry = new RetryTemplate(RetryPolicy.builder()
                .maxRetries(SYNC_RETRIES)
                .delay(SYNC_FIRST_DELAY)
                .multiplier(SYNC_DELAY_MULTIPLIER)
                .build());
        return new CatalogSyncListener(new SyncPublicProfile(catalog, clock.getIfAvailable(Clock::systemUTC)),
                newGlobalTransaction, retry);
    }
}
