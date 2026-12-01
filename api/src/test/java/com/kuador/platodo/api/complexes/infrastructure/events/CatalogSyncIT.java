package com.kuador.platodo.api.complexes.infrastructure.events;

import static com.kuador.platodo.api.support.TestTenants.FLYWAY_INITIALIZER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.HourlyPriceRange;
import com.kuador.platodo.api.support.TenantDatabase;
import com.kuador.platodo.api.support.TestTenants;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;
import com.kuador.platodo.api.tenancy.application.port.in.TenantScope;
import com.kuador.platodo.api.tenancy.domain.TenantStatus;
import com.kuador.platodo.api.tenancy.domain.event.TenantStatusChanged;
import com.kuador.platodo.api.tenancy.infrastructure.persistence.TenantMigrations;

/**
 * ADR-008 (D2, D13): {@link CatalogSyncListener} upserts the public profile into {@code global.complex_catalog} after
 * the commit of the change in the tenant schema, idempotently by {@code tenant_id}, and a failure of the sync never
 * rolls the change of the complex back. The lifecycle keeps owning {@code active}; {@code visible} is active and
 * complete.
 */
@SpringBootTest
@Import(CatalogSyncIT.ProvisionedTenant.class)
@ContextConfiguration(initializers = TenantDatabase.SpringConnection.class)
class CatalogSyncIT {

    private static final TenantId A = TestTenants.A;
    private static final Instant FIRST = Instant.parse("2026-12-01T14:00:00Z");
    private static final Instant SECOND = FIRST.plusSeconds(60);
    private static final String SIMULATED_FAILURE = "Simulated failure after publishing";

    @Autowired
    private ApplicationEventPublisher events;
    @Autowired
    private PlatformTransactionManager tenantTransactions;
    @Autowired
    @Qualifier("global")
    private PlatformTransactionManager globalTransactions;
    @Autowired
    private DataSource tenantData;
    @Autowired
    private TenantCatalogListener lifecycle;

    private UUID quito;
    private UUID inaquito;

    @BeforeEach
    void startWithoutCatalogRow() {
        TenantDatabase.admin().sql("DELETE FROM global.complex_catalog WHERE tenant_id = :id::uuid")
                .param("id", A.value()).update();
        quito = idOf("location_city", "1701");
        inaquito = idOf("location_zone", "170112");
    }

    @Test
    void theSameSnapshotTwiceLeavesOneRowWithIt() {
        PublicProfileChanged profile = completeProfile("Canchas El Sol", FIRST);

        publishInTenantTransaction(profile);
        publishInTenantTransaction(profile);

        assertThat(rowsOf(A)).isEqualTo(1);
        assertThat(catalogRow()).containsAllEntriesOf(Map.of(
                "subdomain", TestTenants.subdomainOf(A),
                "display_name", "Canchas El Sol",
                "address", "Av. Amazonas N34-120 y Av. Atahualpa",
                "latitude", new BigDecimal("-0.176500"),
                "longitude", new BigDecimal("-78.480600"),
                "city_id", quito,
                "zone_id", inaquito,
                "min_price_cents", 2500L,
                "max_price_cents", 4000L,
                "profile_complete", true));
        assertThat(catalogRow()).containsEntry("cover_photo_url", coverPhoto().toString());
    }

    /** The profile alone does not list a complex: Tenancy decides whether it is active (ADR-014). */
    @Test
    void aCompleteProfileIsVisibleOnlyWhileTheComplexIsActive() {
        publishInTenantTransaction(completeProfile("Canchas El Sol", FIRST));
        assertThat(catalogRow()).containsEntry("active", false).containsEntry("visible", false);

        lifecycleChange(TenantStatus.ACTIVE);
        assertThat(catalogRow()).containsEntry("active", true).containsEntry("visible", true)
                .containsEntry("display_name", "Canchas El Sol");

        lifecycleChange(TenantStatus.SUSPENDED);
        assertThat(catalogRow()).containsEntry("visible", false).containsEntry("profile_complete", true);
    }

    /** D13: an incomplete profile keeps an active complex out of the search. */
    @Test
    void anIncompleteProfileIsNotVisible() {
        lifecycleChange(TenantStatus.ACTIVE);
        assertThat(catalogRow()).containsEntry("display_name", TestTenants.DISPLAY_NAME)
                .containsEntry("visible", false);

        publishInTenantTransaction(new PublicProfileChanged(A, TestTenants.subdomainOf(A), "Canchas El Sol", null,
                null, quito, null, null, null, false, FIRST));

        assertThat(catalogRow()).containsEntry("active", true).containsEntry("visible", false)
                .containsEntry("display_name", "Canchas El Sol");
    }

    /** A retried or late delivery of an older snapshot never overwrites a newer one. */
    @Test
    void anOlderSnapshotChangesNothing() {
        publishInTenantTransaction(completeProfile("Nombre nuevo", SECOND));
        publishInTenantTransaction(completeProfile("Nombre viejo", FIRST));

        assertThat(catalogRow()).containsEntry("display_name", "Nombre nuevo");
    }

    /** Criterion of PLATODO-140: a failing sync does not roll back the write of the complex nor fail its request. */
    @Test
    void aFailingSyncDoesNotRollBackTheWriteOfTheComplex() {
        publishInTenantTransaction(completeProfile("Canchas El Sol", FIRST));
        UUID unknownZone = UUID.randomUUID();
        PublicProfileChanged broken = new PublicProfileChanged(A, TestTenants.subdomainOf(A), "Otro nombre",
                "Otra dirección", point(), quito, unknownZone, null, coverPhoto(), true, SECOND);
        UUID staffId = UUID.randomUUID();

        TenantScope.run(A, () -> new TransactionTemplate(tenantTransactions).executeWithoutResult(status -> {
            insertStaff(staffId);
            events.publishEvent(broken);
        }));

        assertThat(staffExists(staffId)).isTrue();
        assertThat(catalogRow()).containsEntry("display_name", "Canchas El Sol").containsEntry("zone_id", inaquito);
    }

    /** AFTER_COMMIT: the catalog never shows a change of the complex that was rolled back. */
    @Test
    void aRolledBackChangeIsNotSynced() {
        UUID staffId = UUID.randomUUID();

        assertThatThrownBy(() -> TenantScope.run(A, () -> new TransactionTemplate(tenantTransactions)
                .executeWithoutResult(status -> {
                    insertStaff(staffId);
                    events.publishEvent(completeProfile("Canchas El Sol", FIRST));
                    throw new IllegalStateException(SIMULATED_FAILURE);
                })))
                .hasMessage(SIMULATED_FAILURE);

        assertThat(staffExists(staffId)).isFalse();
        assertThat(rowsOf(A)).isZero();
    }

    private void publishInTenantTransaction(PublicProfileChanged profile) {
        TenantScope.run(A, () -> new TransactionTemplate(tenantTransactions)
                .executeWithoutResult(status -> events.publishEvent(profile)));
    }

    private void lifecycleChange(TenantStatus status) {
        new TransactionTemplate(globalTransactions).executeWithoutResult(transaction ->
                lifecycle.on(new TenantStatusChanged(A, status, null, Instant.now())));
    }

    private PublicProfileChanged completeProfile(String name, Instant at) {
        return new PublicProfileChanged(A, TestTenants.subdomainOf(A), name, "Av. Amazonas N34-120 y Av. Atahualpa",
                point(), quito, inaquito, new HourlyPriceRange(2500, 4000), coverPhoto(), true, at);
    }

    private static GeoPoint point() {
        return new GeoPoint(new BigDecimal("-0.176500"), new BigDecimal("-78.480600"));
    }

    private static URI coverPhoto() {
        return URI.create("https://" + TestTenants.hostOf(A) + "/api/v1/public/complex/photos/"
                + "3f2b8c1d-5e6f-4a7b-8c9d-0e1f2a3b4c5d");
    }

    private void insertStaff(UUID staffId) {
        JdbcClient.create(tenantData).sql("""
                        INSERT INTO staff_user (id, email, password_hash, role, status, created_at)
                        VALUES (:id, :email, 'hash', 'STAFF', 'ACTIVE', now())
                        """)
                .param("id", staffId)
                .param("email", staffId + "@example.com")
                .update();
    }

    private static boolean staffExists(UUID staffId) {
        return TenantDatabase.admin()
                .sql("SELECT EXISTS (SELECT 1 FROM \"%s\".staff_user WHERE id = :id)"
                        .formatted(TestTenants.schemaOf(A)))
                .param("id", staffId)
                .query(Boolean.class).single();
    }

    private static Map<String, Object> catalogRow() {
        return TenantDatabase.admin().sql("SELECT * FROM global.complex_catalog WHERE tenant_id = :id::uuid")
                .param("id", A.value())
                .query().singleRow();
    }

    private static long rowsOf(TenantId tenant) {
        return TenantDatabase.admin().sql("SELECT count(*) FROM global.complex_catalog WHERE tenant_id = :id::uuid")
                .param("id", tenant.value())
                .query(Long.class).single();
    }

    private static UUID idOf(String table, String dpaCode) {
        return TenantDatabase.admin().sql("SELECT id FROM global.%s WHERE dpa_code = :code".formatted(table))
                .param("code", dpaCode)
                .query(UUID.class).single();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ProvisionedTenant {

        @Bean
        @DependsOn(FLYWAY_INITIALIZER)
        TenantId provisionedTenant(TenantMigrations migrations) {
            return TestTenants.provision(migrations, A);
        }
    }
}
