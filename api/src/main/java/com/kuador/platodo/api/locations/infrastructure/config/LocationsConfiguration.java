package com.kuador.platodo.api.locations.infrastructure.config;

import java.time.Clock;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

import com.kuador.platodo.api.identity.application.port.in.CapabilityGuard;
import com.kuador.platodo.api.locations.application.ListPublicLocations;
import com.kuador.platodo.api.locations.application.LookUpLocations;
import com.kuador.platodo.api.locations.application.ManageCities;
import com.kuador.platodo.api.locations.application.ManageZones;
import com.kuador.platodo.api.locations.application.port.in.LocationLookup;
import com.kuador.platodo.api.locations.application.port.out.Cities;
import com.kuador.platodo.api.locations.application.port.out.LocationChanges;
import com.kuador.platodo.api.locations.application.port.out.Zones;
import com.kuador.platodo.api.locations.infrastructure.persistence.global.JpaCities;
import com.kuador.platodo.api.locations.infrastructure.persistence.global.JpaLocationChanges;
import com.kuador.platodo.api.locations.infrastructure.persistence.global.JpaZones;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

/** Locations (ADR-008, D12, D19 to D24): catalog of cities and zones of Ecuador in the global schema. */
@Configuration(proxyBeanMethods = false)
class LocationsConfiguration {

    private static final String GLOBAL_ENTITY_MANAGER_FACTORY = "globalEntityManagerFactory";
    private static final String GLOBAL_TRANSACTIONS = "global";

    private final EntityManager global;
    private final TransactionOperations globalTransaction;
    private final Clock clock;

    LocationsConfiguration(@Qualifier(GLOBAL_ENTITY_MANAGER_FACTORY) EntityManagerFactory global,
            @Qualifier(GLOBAL_TRANSACTIONS) PlatformTransactionManager globalTx, ObjectProvider<Clock> clock) {
        this.global = SharedEntityManagerCreator.createSharedEntityManager(global);
        this.globalTransaction = new TransactionTemplate(globalTx);
        this.clock = clock.getIfAvailable(Clock::systemUTC);
    }

    @Bean
    Cities cities() {
        return new JpaCities(global);
    }

    @Bean
    Zones zones() {
        return new JpaZones(global);
    }

    @Bean
    LocationChanges locationChanges() {
        return new JpaLocationChanges(global);
    }

    @Bean
    ListPublicLocations listPublicLocations(Cities cities, Zones zones) {
        return new ListPublicLocations(cities, zones);
    }

    @Bean
    LocationLookup locationLookup(Cities cities, Zones zones) {
        return new LookUpLocations(cities, zones);
    }

    @Bean
    ManageCities manageCities(CapabilityGuard guard, Cities cities, LocationChanges changes) {
        return new ManageCities(guard, cities, changes, globalTransaction, clock);
    }

    @Bean
    ManageZones manageZones(CapabilityGuard guard, Cities cities, Zones zones, LocationChanges changes) {
        return new ManageZones(guard, cities, zones, changes, globalTransaction, clock);
    }
}
