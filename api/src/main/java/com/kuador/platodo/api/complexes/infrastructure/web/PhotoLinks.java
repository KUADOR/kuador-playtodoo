package com.kuador.platodo.api.complexes.infrastructure.web;

import java.net.URI;
import java.util.UUID;

import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.kuador.platodo.api.complexes.application.port.out.PhotoUrls;

/**
 * Public URLs of the photos, served by {@code GET /public/complex/photos/{photoId}} on the host of their complex, so
 * the complex is resolved from the URL itself.
 */
public final class PhotoLinks implements PhotoUrls {

    static final String SUBDOMAIN_PLACEHOLDER = "{subdomain}";

    private final String tenantUrlPattern;

    /** @param tenantUrlPattern base URL of a complex, like {@code https://{subdomain}.playtodoo.com} */
    public PhotoLinks(String tenantUrlPattern) {
        if (!tenantUrlPattern.contains(SUBDOMAIN_PLACEHOLDER)) {
            throw new IllegalArgumentException("The tenant URL pattern must contain " + SUBDOMAIN_PLACEHOLDER);
        }
        this.tenantUrlPattern = tenantUrlPattern;
    }

    /** For the catalog, which is read on another host: from the configured base URL of the complex. */
    @Override
    public URI of(String subdomain, UUID photoId) {
        return URI.create(tenantUrlPattern.replace(SUBDOMAIN_PLACEHOLDER, subdomain)
                + PublicComplexPaths.PHOTO.replace("{photoId}", photoId.toString()));
    }

    /** For a response on the host of the complex: from the host of the request. */
    static String onCurrentHost(UUID photoId) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path(PublicComplexPaths.PHOTO)
                .buildAndExpand(photoId)
                .toUriString();
    }
}
