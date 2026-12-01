package com.kuador.platodo.api.complexes.infrastructure.persistence.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;
import com.kuador.platodo.api.complexes.domain.photo.PhotoAlbum;
import com.kuador.platodo.api.complexes.domain.photo.PhotoFormat;
import com.kuador.platodo.api.complexes.domain.profile.ComplexProfile;
import com.kuador.platodo.api.support.CoversTenantEntity;
import com.kuador.platodo.api.support.TenantDatabase;
import com.kuador.platodo.api.support.TestTenants;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;
import com.kuador.platodo.api.tenancy.application.port.in.TenantScope;
import com.kuador.platodo.api.tenancy.infrastructure.persistence.ScopedTenantDataSource;
import com.kuador.platodo.api.tenancy.infrastructure.persistence.TenantMigrations;

/**
 * The profile and photo adapters on the production tenant data source (ADR-010): what complex A saves is neither read
 * nor changed from complex B.
 */
@SpringBootTest
@ContextConfiguration(initializers = TenantDatabase.SpringConnection.class)
@CoversTenantEntity({"complex_profile", "complex_photo"})
class PublicProfileTenantIsolationIT {

    private static final TenantId A = new TenantId("0c143000-0000-4000-8000-0000000000a1");
    private static final TenantId B = new TenantId("0c143000-0000-4000-8000-0000000000b1");
    private static final Instant NOW = Instant.parse("2026-12-01T15:00:00Z");

    @Autowired
    private ScopedTenantDataSource tenantData;
    @Autowired
    private TenantMigrations migrations;
    @Autowired
    private PlatformTransactionManager tenantTransactions;

    private JdbcProfileStore profiles;
    private JdbcPhotoRecords photos;

    @BeforeEach
    void provisionTwoComplexesWithoutProfileNorPhotos() {
        TestTenants.provision(migrations, A);
        TestTenants.provision(migrations, B);
        for (TenantId tenant : new TenantId[] {A, B}) {
            TenantDatabase.admin().sql("DELETE FROM \"%s\".complex_profile".formatted(TestTenants.schemaOf(tenant)))
                    .update();
            TenantDatabase.admin().sql("DELETE FROM \"%s\".complex_photo".formatted(TestTenants.schemaOf(tenant)))
                    .update();
        }
        profiles = new JdbcProfileStore(JdbcClient.create(tenantData));
        photos = new JdbcPhotoRecords(JdbcClient.create(tenantData));
    }

    @Test
    void theProfileOfComplexAIsNotReadFromComplexB() {
        ComplexProfile profile = new ComplexProfile("Canchas El Sol", "Av. Amazonas N34-120", "El Batán",
                new GeoPoint(new BigDecimal("-0.176500"), new BigDecimal("-78.480200")), UUID.randomUUID(),
                UUID.randomUUID());

        TenantScope.run(A, () -> profiles.save(profile, NOW));

        assertThat(TenantScope.call(A, profiles::find)).contains(profile);
        assertThat(TenantScope.call(B, profiles::find)).isEmpty();
    }

    @Test
    void savingTwiceKeepsOneProfileWithTheLastData() {
        GeoPoint point = new GeoPoint(new BigDecimal("-2.170998"), new BigDecimal("-79.922359"));
        UUID city = UUID.randomUUID();
        UUID zone = UUID.randomUUID();

        TenantScope.run(A, () -> profiles.save(new ComplexProfile("Antes", "Dirección", null, point, city, zone), NOW));
        TenantScope.run(A, () -> profiles.save(new ComplexProfile("Después", "Dirección", null, point, city, zone),
                NOW));

        assertThat(TenantScope.call(A, profiles::find)).get().extracting(ComplexProfile::name).isEqualTo("Después");
    }

    @Test
    void aPhotoOfComplexAIsNeitherFoundNorChangedFromComplexB() {
        UUID photo = UUID.randomUUID();
        TenantScope.run(A, () -> photos.add(photo, PhotoFormat.PNG, NOW));

        assertThat(TenantScope.call(B, photos::album).isEmpty()).isTrue();
        assertThat(TenantScope.call(B, () -> photos.formatOf(photo))).isEmpty();
        TenantScope.run(B, () -> photos.remove(photo));

        assertThat(TenantScope.call(A, photos::album).photoIds()).containsExactly(photo);
        assertThat(TenantScope.call(A, () -> photos.formatOf(photo))).contains(PhotoFormat.PNG);
    }

    @Test
    void photosKeepTheirOrderAndAReorderSwapsPositionsInOneTransaction() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        UUID third = UUID.randomUUID();
        TenantScope.run(A, () -> {
            photos.add(first, PhotoFormat.JPEG, NOW);
            photos.add(second, PhotoFormat.PNG, NOW);
            photos.add(third, PhotoFormat.WEBP, NOW);
        });

        TenantScope.run(A, () -> new TransactionTemplate(tenantTransactions).executeWithoutResult(transaction -> {
            photos.lockAlbum();
            photos.reorder(new PhotoAlbum(List.of(third, first, second)));
        }));

        assertThat(TenantScope.call(A, photos::album).photoIds()).containsExactly(third, first, second);
    }
}
