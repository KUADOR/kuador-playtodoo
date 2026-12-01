package com.kuador.platodo.api.complexes.application.port.out;

import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.complexes.domain.photo.PhotoFormat;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;

/**
 * Where the bytes of the photos live (the {@code AlmacenDeFotos} port of ADR-008, D9): a volume today, an object
 * store later with the same port. Each photo is stored under its tenant, so a photo is only reachable with the id of
 * the complex it belongs to. The storage path is never exposed.
 */
public interface PhotoStore {

    /** Stores the photo, replacing a previous one with the same id. */
    void save(TenantId tenant, UUID photoId, PhotoFormat format, byte[] content);

    /** Empty when the photo is not stored. */
    Optional<byte[]> load(TenantId tenant, UUID photoId, PhotoFormat format);

    /** Deletes the photo; nothing happens when it is not stored. */
    void delete(TenantId tenant, UUID photoId, PhotoFormat format);

    /** Deletes every photo of a complex, when it is purged (ADR-016); nothing happens when it has none. */
    void deleteAllOf(TenantId tenant);
}
