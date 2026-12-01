package com.kuador.platodo.api.complexes.infrastructure.web;

import java.util.List;
import java.util.UUID;

/** {@code ReorderPhotosRequest} schema. */
record ReorderPhotosRequest(List<UUID> photoIds) {

    /** @throws InvalidPublicProfileRequestException if the list is missing */
    List<UUID> requiredPhotoIds() {
        if (photoIds == null) {
            throw new InvalidPublicProfileRequestException("`photoIds` is required.");
        }
        return photoIds;
    }
}
