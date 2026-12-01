package com.kuador.platodo.api.complexes.infrastructure.photos;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import com.kuador.platodo.api.complexes.application.port.out.PhotoStore;
import com.kuador.platodo.api.complexes.domain.photo.PhotoFormat;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;

/**
 * {@link PhotoStore} on a directory, the volume mounted at {@code playtodoo.photos.storage-path} (D9 of ADR-008,
 * PLATODO-144): each photo is {@code {tenant id}/{photo id}.{extension}}. A photo is written to a temporary file of
 * the same directory and then moved into place, so a reader never sees half a photo. The volume ties the api to a
 * single instance until an object store implements this same port.
 */
public final class VolumePhotoStore implements PhotoStore {

    private static final String TEMPORARY_SUFFIX = ".uploading";

    private final Path root;

    public VolumePhotoStore(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    @Override
    public void save(TenantId tenant, UUID photoId, PhotoFormat format, byte[] content) {
        Path target = pathOf(tenant, photoId, format);
        try {
            Files.createDirectories(target.getParent());
            Path temporary = Files.createTempFile(target.getParent(), photoId.toString(), TEMPORARY_SUFFIX);
            try {
                Files.write(temporary, content);
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException error) {
            throw new UncheckedIOException("Could not store photo " + photoId + " of tenant " + tenant.value(), error);
        }
    }

    @Override
    public Optional<byte[]> load(TenantId tenant, UUID photoId, PhotoFormat format) {
        try {
            return Optional.of(Files.readAllBytes(pathOf(tenant, photoId, format)));
        } catch (NoSuchFileException missing) {
            return Optional.empty();
        } catch (IOException error) {
            throw new UncheckedIOException("Could not read photo " + photoId + " of tenant " + tenant.value(), error);
        }
    }

    @Override
    public void delete(TenantId tenant, UUID photoId, PhotoFormat format) {
        try {
            Files.deleteIfExists(pathOf(tenant, photoId, format));
        } catch (IOException error) {
            throw new UncheckedIOException("Could not delete photo " + photoId + " of tenant " + tenant.value(),
                    error);
        }
    }

    @Override
    public void deleteAllOf(TenantId tenant) {
        Path directory = directoryOf(tenant);
        if (!Files.exists(directory)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException error) {
            throw new UncheckedIOException("Could not delete the photos of tenant " + tenant.value(), error);
        }
    }

    private Path pathOf(TenantId tenant, UUID photoId, PhotoFormat format) {
        return directoryOf(tenant).resolve(photoId + "." + format.extension());
    }

    /**
     * Tenant ids are UUIDs; the id is parsed again so that no value can name a directory outside the root.
     */
    private Path directoryOf(TenantId tenant) {
        Path directory = root.resolve(UUID.fromString(tenant.value()).toString()).normalize();
        if (!directory.getParent().equals(root)) {
            throw new IllegalArgumentException("Not a tenant directory: " + tenant.value());
        }
        return directory;
    }
}
