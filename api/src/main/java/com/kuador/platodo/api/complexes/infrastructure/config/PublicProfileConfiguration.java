package com.kuador.platodo.api.complexes.infrastructure.config;

import java.nio.file.Path;
import java.time.Clock;

import javax.sql.DataSource;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.kuador.platodo.api.complexes.application.GetPublicProfile;
import com.kuador.platodo.api.complexes.application.ManageProfilePhotos;
import com.kuador.platodo.api.complexes.application.ProfileChangePublisher;
import com.kuador.platodo.api.complexes.application.PublicProfileReader;
import com.kuador.platodo.api.complexes.application.StoredPublicPhotos;
import com.kuador.platodo.api.complexes.application.UpdatePublicProfile;
import com.kuador.platodo.api.complexes.application.port.out.ComplexIdentity;
import com.kuador.platodo.api.complexes.application.port.out.LocationCatalog;
import com.kuador.platodo.api.complexes.application.port.out.PhotoRecords;
import com.kuador.platodo.api.complexes.application.port.out.PhotoStore;
import com.kuador.platodo.api.complexes.application.port.out.ProfileEditors;
import com.kuador.platodo.api.complexes.application.port.out.ProfileStore;
import com.kuador.platodo.api.complexes.application.port.out.PublicCourts;
import com.kuador.platodo.api.complexes.application.port.out.PublicPhotos;
import com.kuador.platodo.api.complexes.application.port.out.ResolvedComplex;
import com.kuador.platodo.api.complexes.infrastructure.events.PurgedPhotosListener;
import com.kuador.platodo.api.complexes.infrastructure.events.SpringProfileEvents;
import com.kuador.platodo.api.complexes.infrastructure.failclosed.UnconfiguredPublicCourts;
import com.kuador.platodo.api.complexes.infrastructure.identity.PrincipalProfileEditors;
import com.kuador.platodo.api.complexes.infrastructure.locations.LookupLocationCatalog;
import com.kuador.platodo.api.complexes.infrastructure.persistence.tenant.JdbcPhotoRecords;
import com.kuador.platodo.api.complexes.infrastructure.persistence.tenant.JdbcProfileStore;
import com.kuador.platodo.api.complexes.infrastructure.photos.VolumePhotoStore;
import com.kuador.platodo.api.complexes.infrastructure.tenancy.TenantDirectoryComplexIdentity;
import com.kuador.platodo.api.complexes.infrastructure.tenancy.TenantDirectoryResolvedComplex;
import com.kuador.platodo.api.complexes.infrastructure.web.PhotoLinks;
import com.kuador.platodo.api.locations.application.port.in.LocationLookup;
import com.kuador.platodo.api.tenancy.application.port.in.TenantDirectory;

/**
 * Public profile and photos of the complex resolved from the subdomain (ADR-008, PLATODO-143): stored in its own
 * schema and, the bytes, in the photo volume ({@code playtodoo.photos.storage-path}). Every change publishes
 * {@code PublicProfileChanged} for the catalog. The editor of each request comes from the access token; a
 * {@link ProfileEditors} bean, if one is registered (tests), replaces it.
 */
@Configuration(proxyBeanMethods = false)
class PublicProfileConfiguration {

    private final ResolvedComplex complex;
    private final ComplexIdentity identity;
    private final ProfileEditors editors;
    private final Clock clock;

    PublicProfileConfiguration(TenantDirectory directory, ObjectProvider<ProfileEditors> editors,
            ObjectProvider<Clock> clock) {
        this.complex = new TenantDirectoryResolvedComplex(directory);
        this.identity = new TenantDirectoryComplexIdentity(directory);
        this.editors = editors.getIfAvailable(PrincipalProfileEditors::new);
        this.clock = clock.getIfAvailable(Clock::systemUTC);
    }

    @Bean
    ProfileStore profileStore(DataSource tenantData) {
        return new JdbcProfileStore(JdbcClient.create(tenantData));
    }

    @Bean
    PhotoRecords photoRecords(DataSource tenantData) {
        return new JdbcPhotoRecords(JdbcClient.create(tenantData));
    }

    @Bean
    PhotoStore photoStore(@Value("${playtodoo.photos.storage-path}") Path storagePath) {
        return new VolumePhotoStore(storagePath);
    }

    @Bean
    LocationCatalog profileLocationCatalog(LocationLookup lookup) {
        return new LookupLocationCatalog(lookup);
    }

    /** Also the {@code PublicProfiles} of the public detail. */
    @Bean
    PublicProfileReader publicProfileReader(ProfileStore profiles, PhotoRecords photos, LocationCatalog locations) {
        return new PublicProfileReader(complex, profiles, photos, locations);
    }

    @Bean
    PublicPhotos storedPublicPhotos(PhotoRecords records, PhotoStore store) {
        return new StoredPublicPhotos(identity, records, store);
    }

    @Bean
    ProfileChangePublisher profileChangePublisher(ProfileStore profiles, PhotoRecords photos,
            ObjectProvider<PublicCourts> courts, ApplicationEventPublisher events,
            @Value("${playtodoo.tenant-url-pattern}") String tenantUrlPattern) {
        return new ProfileChangePublisher(profiles, photos, courts.getIfAvailable(UnconfiguredPublicCourts::new),
                identity, new PhotoLinks(tenantUrlPattern), new SpringProfileEvents(events), clock);
    }

    @Bean
    GetPublicProfile getPublicProfile(PublicProfileReader reader) {
        return new GetPublicProfile(editors, reader);
    }

    @Bean
    UpdatePublicProfile updatePublicProfile(LocationCatalog locations, ProfileStore profiles,
            ProfileChangePublisher publisher, PublicProfileReader reader, PlatformTransactionManager transactions) {
        return new UpdatePublicProfile(editors, locations, profiles, publisher, reader,
                new TransactionTemplate(transactions), clock);
    }

    @Bean
    ManageProfilePhotos manageProfilePhotos(PhotoRecords records, PhotoStore store, ProfileChangePublisher publisher,
            PlatformTransactionManager transactions) {
        return new ManageProfilePhotos(editors, identity, records, store, publisher,
                new TransactionTemplate(transactions), clock);
    }

    @Bean
    PurgedPhotosListener purgedPhotosListener(PhotoStore photos) {
        return new PurgedPhotosListener(photos);
    }
}
