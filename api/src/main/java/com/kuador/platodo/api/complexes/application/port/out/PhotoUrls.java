package com.kuador.platodo.api.complexes.application.port.out;

import java.net.URI;
import java.util.UUID;

/** Public URLs of the photos of a complex, on its own host, so the complex is resolved from the URL itself. */
public interface PhotoUrls {

    URI of(String subdomain, UUID photoId);
}
