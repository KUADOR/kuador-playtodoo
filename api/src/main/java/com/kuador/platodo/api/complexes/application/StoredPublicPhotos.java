package com.kuador.platodo.api.complexes.application;

import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.port.out.ComplexIdentity;
import com.kuador.platodo.api.complexes.application.port.out.PhotoRecords;
import com.kuador.platodo.api.complexes.application.port.out.PhotoStore;
import com.kuador.platodo.api.complexes.application.port.out.PublicPhotos;

/**
 * The photos of the resolved complex for the public detail: the row of its own schema says the photo exists and its
 * format, and the {@link PhotoStore} of that complex holds its bytes. A photo id of another complex finds no row.
 */
public final class StoredPublicPhotos implements PublicPhotos {

    private final ComplexIdentity complex;
    private final PhotoRecords records;
    private final PhotoStore store;

    public StoredPublicPhotos(ComplexIdentity complex, PhotoRecords records, PhotoStore store) {
        this.complex = complex;
        this.records = records;
        this.store = store;
    }

    @Override
    public Optional<PhotoContent> find(UUID photoId) {
        return records.formatOf(photoId).flatMap(format -> store.load(complex.tenant(), photoId, format)
                .map(bytes -> new PhotoContent(bytes, format.mediaType())));
    }
}
