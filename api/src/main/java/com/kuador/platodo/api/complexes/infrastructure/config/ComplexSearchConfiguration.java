package com.kuador.platodo.api.complexes.infrastructure.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.orm.jpa.SharedEntityManagerCreator;

import com.kuador.platodo.api.complexes.application.search.ListComplexesByZone;
import com.kuador.platodo.api.complexes.application.search.SearchNearbyComplexes;
import com.kuador.platodo.api.complexes.application.search.SuggestZones;
import com.kuador.platodo.api.complexes.infrastructure.persistence.global.SqlComplexSearchCatalog;

import jakarta.persistence.EntityManagerFactory;

/**
 * Search of complexes on the global host (ADR-008): nearby, by zone and zone suggestions, over the global catalog
 * only. Reads run without a transaction, each statement on its own connection of the shared pool.
 */
@Configuration(proxyBeanMethods = false)
class ComplexSearchConfiguration {

    private static final String GLOBAL_ENTITY_MANAGER_FACTORY = "globalEntityManagerFactory";

    private final SqlComplexSearchCatalog catalog;

    ComplexSearchConfiguration(@Qualifier(GLOBAL_ENTITY_MANAGER_FACTORY) EntityManagerFactory global) {
        this.catalog = new SqlComplexSearchCatalog(SharedEntityManagerCreator.createSharedEntityManager(global));
    }

    @Bean
    SearchNearbyComplexes searchNearbyComplexes() {
        return new SearchNearbyComplexes(catalog);
    }

    @Bean
    ListComplexesByZone listComplexesByZone() {
        return new ListComplexesByZone(catalog);
    }

    @Bean
    SuggestZones suggestZones() {
        return new SuggestZones(catalog);
    }
}
