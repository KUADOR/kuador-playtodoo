package com.kuador.platodo.api.complexes.infrastructure.config;

import java.time.Clock;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.kuador.platodo.api.bookings.application.port.in.CourtOccupancyQuery;
import com.kuador.platodo.api.complexes.application.GetPublicComplex;
import com.kuador.platodo.api.complexes.application.GetPublicComplexPhoto;
import com.kuador.platodo.api.complexes.application.GetPublicCourtAvailability;
import com.kuador.platodo.api.complexes.application.port.out.PublicCourts;
import com.kuador.platodo.api.complexes.application.port.out.PublicPhotos;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles;
import com.kuador.platodo.api.complexes.application.port.out.ResolvedComplex;
import com.kuador.platodo.api.complexes.infrastructure.bookings.BookingsCourtOccupancy;
import com.kuador.platodo.api.complexes.infrastructure.failclosed.UnconfiguredPublicCourts;
import com.kuador.platodo.api.complexes.infrastructure.failclosed.UnsavedPublicProfiles;
import com.kuador.platodo.api.complexes.infrastructure.failclosed.UnstoredPublicPhotos;
import com.kuador.platodo.api.complexes.infrastructure.tenancy.TenantDirectoryResolvedComplex;
import com.kuador.platodo.api.tenancy.application.port.in.TenantDirectory;

/**
 * Public detail, photos and availability of the complex resolved from the subdomain (ADR-008). Courts, profile and
 * photos belong to other tasks: until their module registers a {@link PublicCourts}, {@link PublicProfiles} or
 * {@link PublicPhotos} bean, a fail-closed default shows no court, no profile and no photo, and never invents a
 * schedule. The occupancy always comes from Bookings.
 */
@Configuration(proxyBeanMethods = false)
class PublicComplexConfiguration {

    private final ResolvedComplex complex;
    private final PublicCourts courts;

    PublicComplexConfiguration(TenantDirectory directory, ObjectProvider<PublicCourts> courts) {
        this.complex = new TenantDirectoryResolvedComplex(directory);
        this.courts = courts.getIfAvailable(UnconfiguredPublicCourts::new);
    }

    @Bean
    GetPublicComplex getPublicComplex(ObjectProvider<PublicProfiles> profiles) {
        return new GetPublicComplex(complex, profiles.getIfAvailable(UnsavedPublicProfiles::new), courts);
    }

    @Bean
    GetPublicComplexPhoto getPublicComplexPhoto(ObjectProvider<PublicPhotos> photos) {
        return new GetPublicComplexPhoto(complex, photos.getIfAvailable(UnstoredPublicPhotos::new));
    }

    @Bean
    GetPublicCourtAvailability getPublicCourtAvailability(CourtOccupancyQuery occupancy, ObjectProvider<Clock> clock) {
        return new GetPublicCourtAvailability(
                complex, courts, new BookingsCourtOccupancy(occupancy), clock.getIfAvailable(Clock::systemUTC));
    }
}
