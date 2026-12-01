package com.kuador.platodo.api.bookings.infrastructure.config;

import java.time.Clock;

import javax.sql.DataSource;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.kuador.platodo.api.bookings.application.ReadCourtOccupancy;
import com.kuador.platodo.api.bookings.application.port.in.CourtOccupancyQuery;
import com.kuador.platodo.api.bookings.infrastructure.persistence.PostgresBookingRepository;

/**
 * The occupancy that Bookings offers to other modules. Unlike the booking APIs it is always registered: reading the
 * occupancy changes nothing, and the public availability must never show a taken slot as free. Needs a
 * {@link DataSource} whose connections use the search_path of the resolved tenant (Tenancy).
 */
@Configuration(proxyBeanMethods = false)
class CourtOccupancyQueryConfiguration {

    @Bean
    CourtOccupancyQuery courtOccupancyQuery(DataSource dataSource, ObjectProvider<Clock> clock) {
        return new ReadCourtOccupancy(
                new PostgresBookingRepository(JdbcClient.create(dataSource)), clock.getIfAvailable(Clock::systemUTC));
    }
}
