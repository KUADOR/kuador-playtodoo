package com.kuador.platodo.api.complexes.infrastructure.failclosed;

import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.port.out.PublicPhotos;

/** Used until the photo store (PLATODO-143) exists: no complex has photos, so every photo is reported as not found. */
public class UnstoredPublicPhotos implements PublicPhotos {

    @Override
    public Optional<PhotoContent> find(UUID photoId) {
        return Optional.empty();
    }
}
