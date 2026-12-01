package com.kuador.platodo.api.tenancy.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

class BackofficeCorsTest {

    private static final String BACKOFFICE_ORIGIN = "http://admin.localhost:8000";
    private static final String COMPLEX_ORIGIN = "http://canchaselsol.localhost:8000";

    private final Map<String, CorsConfiguration> mappings = mappingsOf(new BackofficeCors(BACKOFFICE_ORIGIN));

    @Test
    void publicReadsAreRegisteredBeforeTheRestOfTheApiBecauseTheFirstMatchWins() {
        assertThat(mappings.keySet()).containsExactly("/api/v1/public/**", "/api/**");
    }

    @Test
    void anyOriginMayReadThePublicEndpointsWithoutCredentials() {
        CorsConfiguration publicReads = mappings.get("/api/v1/public/**");

        assertThat(publicReads.checkOrigin(COMPLEX_ORIGIN)).isEqualTo("*");
        assertThat(publicReads.checkHttpMethod(HttpMethod.GET)).isNotNull();
        assertThat(publicReads.checkHttpMethod(HttpMethod.POST)).isNull();
        assertThat(publicReads.getAllowCredentials()).isFalse();
    }

    @Test
    void theRestOfTheApiAdmitsOnlyTheBackofficeOrigin() {
        CorsConfiguration api = mappings.get("/api/**");

        assertThat(api.checkOrigin(BACKOFFICE_ORIGIN)).isEqualTo(BACKOFFICE_ORIGIN);
        assertThat(api.checkOrigin(COMPLEX_ORIGIN)).isNull();
        assertThat(api.getAllowedHeaders()).contains(SupportRequests.SESSION_HEADER);
    }

    private static Map<String, CorsConfiguration> mappingsOf(BackofficeCors cors) {
        ExposedCorsRegistry registry = new ExposedCorsRegistry();
        cors.addCorsMappings(registry);
        return registry.configurations();
    }

    /** Reads the mappings in the order Spring MVC matches them. */
    private static final class ExposedCorsRegistry extends CorsRegistry {
        Map<String, CorsConfiguration> configurations() {
            return getCorsConfigurations();
        }
    }

}
