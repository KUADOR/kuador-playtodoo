package com.kuador.platodo.api.tenancy.infrastructure.web;

import org.springframework.http.HttpHeaders;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * CORS of the api (ADR-011): besides same-origin calls of the host itself, only the {@code backoffice} origin may
 * call it from a browser, with its bearer token and the support session header.
 *
 * <p>The exception are the public reads ({@value #PUBLIC_PATHS}: search of complexes, location lists, public
 * detail and availability of a complex). They need no session and answer only public data, so any origin may read
 * them without credentials; the web of a complex, on its own subdomain, reads the location lists of the global host
 * this way (PLATODO-149). The mapping is registered first because the first matching pattern wins.
 */
final class BackofficeCors implements WebMvcConfigurer {

    static final String PUBLIC_PATHS = TenancyApiPaths.V1 + "/public/**";
    private static final String API_PATHS = TenancyApiPaths.API + "/**";
    private static final String[] ALLOWED_METHODS = {"GET", "POST", "PUT", "PATCH", "DELETE"};
    private static final String[] PUBLIC_METHODS = {"GET", "HEAD"};
    private static final String ANY_ORIGIN = "*";

    private final String backofficeOrigin;

    BackofficeCors(String backofficeOrigin) {
        this.backofficeOrigin = backofficeOrigin;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping(PUBLIC_PATHS)
                .allowedOrigins(ANY_ORIGIN)
                .allowedMethods(PUBLIC_METHODS)
                .allowCredentials(false);
        registry.addMapping(API_PATHS)
                .allowedOrigins(backofficeOrigin)
                .allowedMethods(ALLOWED_METHODS)
                .allowedHeaders(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE,
                        SupportRequests.SESSION_HEADER);
    }
}
