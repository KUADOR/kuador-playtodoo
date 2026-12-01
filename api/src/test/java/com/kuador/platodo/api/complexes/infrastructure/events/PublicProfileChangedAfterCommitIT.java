package com.kuador.platodo.api.complexes.infrastructure.events;

import static com.kuador.platodo.api.support.TestTenants.FLYWAY_INITIALIZER;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.kuador.platodo.api.complexes.application.ProfileChangePublisher;
import com.kuador.platodo.api.complexes.application.port.out.ProfileStore;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;
import com.kuador.platodo.api.complexes.domain.profile.ComplexProfile;
import com.kuador.platodo.api.support.TenantDatabase;
import com.kuador.platodo.api.support.TestTenants;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;
import com.kuador.platodo.api.tenancy.application.port.in.TenantScope;
import com.kuador.platodo.api.tenancy.infrastructure.persistence.TenantMigrations;

/**
 * Criterion of PLATODO-143: the public profile reaches the global catalog only after the commit of its change in the
 * tenant schema. While the transaction is open the catalog does not have it, and a change that rolls back never gets
 * there.
 */
@SpringBootTest
@Import(PublicProfileChangedAfterCommitIT.ProvisionedTenant.class)
@ContextConfiguration(initializers = TenantDatabase.SpringConnection.class)
class PublicProfileChangedAfterCommitIT {

    private static final TenantId A = new TenantId("0c143000-0000-4000-8000-0000000000a3");
    private static final Instant NOW = Instant.parse("2026-12-01T15:00:00Z");

    @Autowired
    private ProfileStore profiles;
    @Autowired
    private ProfileChangePublisher publisher;
    @Autowired
    private PlatformTransactionManager tenantTransactions;

    private UUID quito;
    private UUID inaquito;

    @BeforeEach
    void startWithoutProfileNorCatalogRow() {
        quito = idOf("location_city", "1701");
        inaquito = idOf("location_zone", "170112");
        TenantDatabase.admin().sql("DELETE FROM \"%s\".complex_profile".formatted(TestTenants.schemaOf(A))).update();
        TenantDatabase.admin().sql("DELETE FROM global.complex_catalog WHERE tenant_id = :id::uuid")
                .param("id", A.value()).update();
    }

    @Test
    void theCatalogGetsTheProfileOnlyOnceTheTransactionCommitted() {
        TenantScope.run(A, () -> new TransactionTemplate(tenantTransactions).executeWithoutResult(transaction -> {
            profiles.save(profileNamed("Canchas El Sol"), NOW);
            publisher.publishCurrent();

            assertThat(catalogRows()).as("catalog rows before the commit").isZero();
        }));

        assertThat(catalogRows()).isEqualTo(1);
        assertThat(catalogName()).isEqualTo("Canchas El Sol");
    }

    @Test
    void aChangeThatRollsBackNeverReachesTheCatalog() {
        TenantScope.run(A, () -> new TransactionTemplate(tenantTransactions).executeWithoutResult(transaction -> {
            profiles.save(profileNamed("Nunca confirmado"), NOW);
            publisher.publishCurrent();
            transaction.setRollbackOnly();
        }));

        assertThat(catalogRows()).isZero();
        assertThat(TenantScope.call(A, profiles::find)).isEmpty();
    }

    /** City and zone of the location catalog of V15: the catalog row references them. */
    private ComplexProfile profileNamed(String name) {
        return new ComplexProfile(name, "Av. Amazonas N34-120", null,
                new GeoPoint(new BigDecimal("-0.176500"), new BigDecimal("-78.480200")), quito, inaquito);
    }

    private static UUID idOf(String table, String dpaCode) {
        return TenantDatabase.admin().sql("SELECT id FROM global.%s WHERE dpa_code = :code".formatted(table))
                .param("code", dpaCode)
                .query(UUID.class).single();
    }

    private static long catalogRows() {
        return TenantDatabase.admin().sql("SELECT count(*) FROM global.complex_catalog WHERE tenant_id = :id::uuid")
                .param("id", A.value())
                .query(Long.class).single();
    }

    private static String catalogName() {
        return TenantDatabase.admin().sql("SELECT display_name FROM global.complex_catalog WHERE tenant_id = :id::uuid")
                .param("id", A.value())
                .query(String.class).single();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ProvisionedTenant {

        @Bean
        @DependsOn(FLYWAY_INITIALIZER)
        TenantId afterCommitTenant(TenantMigrations migrations) {
            return TestTenants.provision(migrations, A);
        }
    }
}
