package com.kuador.platodo.api.complexes.application.port.out;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Stored photos of the active tenant, owned by the photo store of PLATODO-143. The public detail only reads them. */
public interface PublicPhotos {

    /** The photo with this id in the active tenant; empty when it has none. */
    Optional<PhotoContent> find(UUID photoId);

    /** @param mediaType {@code image/jpeg}, {@code image/png} or {@code image/webp}, detected from the file signature */
    record PhotoContent(byte[] bytes, String mediaType) {

        public PhotoContent {
            Objects.requireNonNull(bytes, "bytes");
            Objects.requireNonNull(mediaType, "mediaType");
        }
    }
}
