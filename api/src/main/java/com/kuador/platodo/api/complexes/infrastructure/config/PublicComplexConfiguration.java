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
import com.kuador.platodo.api.complexes.infrastructure.tenancy.TenantDirectoryResolvedComplex;
import com.kuador.platodo.api.tenancy.application.port.in.TenantDirectory;

/**
 * Public detail, photos and availability of the complex resolved from the subdomain (ADR-008). Profile and photos come
 * from {@link PublicProfileConfiguration}. Courts belong to the module that registers them: until it registers a
 * {@link PublicCourts} bean, a fail-closed default shows no court and never invents a schedule. The occupancy always
 * comes from Bookings.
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
    GetPublicComplex getPublicComplex(PublicProfiles profiles) {
        return new GetPublicComplex(complex, profiles, courts);
    }

    @Bean
    GetPublicComplexPhoto getPublicComplexPhoto(PublicPhotos photos) {
        return new GetPublicComplexPhoto(complex, photos);
    }

    @Bean
    GetPublicCourtAvailability getPublicCourtAvailability(CourtOccupancyQuery occupancy, ObjectProvider<Clock> clock) {
        return new GetPublicCourtAvailability(
                complex, courts, new BookingsCourtOccupancy(occupancy), clock.getIfAvailable(Clock::systemUTC));
    }
}
