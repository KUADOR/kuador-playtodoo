package com.kuador.platodo.api.complexes.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.complexes.domain.photo.PhotoAlbum;
import com.kuador.platodo.api.complexes.domain.photo.PhotoFormat;

/**
 * The photos of the active tenant as rows of its own schema: id, format and position. The bytes live in the
 * {@link PhotoStore}. Writes join the transaction of the caller.
 */
public interface PhotoRecords {

    /**
     * Serializes the changes of the photos of the active tenant until the end of the transaction, so two concurrent
     * uploads never take the album past its limit. Tenants never wait for each other.
     */
    void lockAlbum();

    /** The photos in display order, cover first. */
    PhotoAlbum album();

    Optional<PhotoFormat> formatOf(UUID photoId);

    /** Adds the photo at the end of the album. */
    void add(UUID photoId, PhotoFormat format, Instant at);

    void remove(UUID photoId);

    /** Stores the order of {@code album}, which holds exactly the current photos. */
    void reorder(PhotoAlbum album);
}
