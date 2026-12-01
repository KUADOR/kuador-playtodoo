package com.kuador.platodo.api.complexes.support;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.kuador.platodo.api.complexes.application.port.out.PublicPhotos;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;

/** Photos stored by the test, per tenant. */
public final class StubPublicPhotos implements PublicPhotos {

    private final TenantKeyed<Map<UUID, PhotoContent>> photos = new TenantKeyed<>(tenant -> new ConcurrentHashMap<>());

    public UUID store(TenantId tenant, PhotoContent photo) {
        UUID id = UUID.randomUUID();
        photos.of(tenant).put(id, photo);
        return id;
    }

    public UUID store(PhotoContent photo) {
        return store(TenantKeyed.UNSCOPED, photo);
    }

    /** Forgets everything given so far, for a test context shared by several tests. */
    public void clear() {
        photos.clear();
    }

    @Override
    public Optional<PhotoContent> find(UUID photoId) {
        return Optional.ofNullable(photos.ofCurrentScope().get(photoId));
    }
}
