package com.kuador.platodo.api.complexes.application;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionOperations;

import com.kuador.platodo.api.complexes.application.port.out.ComplexIdentity;
import com.kuador.platodo.api.complexes.application.port.out.PhotoRecords;
import com.kuador.platodo.api.complexes.application.port.out.PhotoStore;
import com.kuador.platodo.api.complexes.application.port.out.ProfileEditors;
import com.kuador.platodo.api.complexes.domain.photo.InvalidPhotoOrderException;
import com.kuador.platodo.api.complexes.domain.photo.PhotoAlbum;
import com.kuador.platodo.api.complexes.domain.photo.PhotoFile;
import com.kuador.platodo.api.complexes.domain.photo.PhotoFormat;
import com.kuador.platodo.api.complexes.domain.photo.PhotoLimitReachedException;
import com.kuador.platodo.api.complexes.domain.photo.PhotoMinimumRequiredException;
import com.kuador.platodo.api.complexes.domain.photo.PhotoTooLargeException;
import com.kuador.platodo.api.complexes.domain.photo.PhotoTypeNotAllowedException;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;

/**
 * The owner manages the 1 to 5 photos of the complex (criteria 10, 11 and 16 of PLATODO-97): upload, delete, reorder
 * and choose the cover. Every change runs under the album lock of the complex and publishes the new public snapshot in
 * its transaction. A rejected file is never stored, and a stored file whose row could not be written is deleted again.
 */
public final class ManageProfilePhotos {

    private static final Logger log = LoggerFactory.getLogger(ManageProfilePhotos.class);

    private final ProfileEditors editors;
    private final ComplexIdentity complex;
    private final PhotoRecords records;
    private final PhotoStore store;
    private final ProfileChangePublisher publisher;
    private final TransactionOperations transactions;
    private final Clock clock;

    public ManageProfilePhotos(ProfileEditors editors, ComplexIdentity complex, PhotoRecords records,
            PhotoStore store, ProfileChangePublisher publisher, TransactionOperations transactions, Clock clock) {
        this.editors = editors;
        this.complex = complex;
        this.records = records;
        this.store = store;
        this.publisher = publisher;
        this.transactions = transactions;
        this.clock = clock;
    }

    /** The photos in display order, cover first; for the owner or an administrator. */
    public PhotoAlbum list() {
        editors.requireReader();
        return records.album();
    }

    /**
     * Adds the photo last, or as the cover when it is the first one.
     *
     * @return the album after the upload, with the new photo
     * @throws PhotoTooLargeException       if the file exceeds 5 MB
     * @throws PhotoTypeNotAllowedException if it is not JPG, PNG or WEBP by its signature
     * @throws PhotoLimitReachedException   if the complex already has 5 photos
     */
    public UploadedPhoto upload(byte[] content) {
        editors.requireOwner();
        PhotoFile file = PhotoFile.of(content);
        UUID photoId = UUID.randomUUID();
        TenantId tenant = complex.tenant();
        try {
            PhotoAlbum album = transactions.execute(transaction -> add(tenant, photoId, file));
            return new UploadedPhoto(photoId, album);
        } catch (RuntimeException failure) {
            discard(tenant, photoId, file.format(), failure);
            throw failure;
        }
    }

    /**
     * Deletes the photo; when it was the cover, the next one becomes the cover.
     *
     * @throws PhotoNotFoundException        if the complex has no photo with this id
     * @throws PhotoMinimumRequiredException if it is the only photo
     */
    public void delete(UUID photoId) {
        editors.requireOwner();
        PhotoFormat format = transactions.execute(transaction -> {
            records.lockAlbum();
            PhotoAlbum remaining = withPhoto(records.album(), photoId).remove(photoId);
            PhotoFormat removed = records.formatOf(photoId).orElseThrow(() -> new PhotoNotFoundException(photoId));
            records.remove(photoId);
            records.reorder(remaining);
            publisher.publishCurrent();
            return removed;
        });
        deleteStoredFile(photoId, format);
    }

    /**
     * Sets the display order; the cover stays first.
     *
     * @throws InvalidPhotoOrderException if {@code photoIds} does not list every current photo exactly once
     */
    public PhotoAlbum reorder(List<UUID> photoIds) {
        editors.requireOwner();
        return change(album -> album.reorder(photoIds));
    }

    /**
     * Makes the photo the cover, moving it first. Idempotent.
     *
     * @throws PhotoNotFoundException if the complex has no photo with this id
     */
    public PhotoAlbum makeCover(UUID photoId) {
        editors.requireOwner();
        return change(album -> withPhoto(album, photoId).withCover(photoId));
    }

    /** A photo just stored, and the album it is now part of. */
    public record UploadedPhoto(UUID photoId, PhotoAlbum album) {

        public boolean cover() {
            return album.cover().filter(photoId::equals).isPresent();
        }
    }

    private PhotoAlbum add(TenantId tenant, UUID photoId, PhotoFile file) {
        records.lockAlbum();
        PhotoAlbum album = records.album().add(photoId);
        store.save(tenant, photoId, file.format(), file.content());
        records.add(photoId, file.format(), clock.instant());
        publisher.publishCurrent();
        return album;
    }

    /** Reorders under the album lock; publishes only when the order actually changed. */
    private PhotoAlbum change(UnaryOperator<PhotoAlbum> reordering) {
        return transactions.execute(transaction -> {
            records.lockAlbum();
            PhotoAlbum current = records.album();
            PhotoAlbum reordered = reordering.apply(current);
            if (!reordered.equals(current)) {
                records.reorder(reordered);
                publisher.publishCurrent();
            }
            return reordered;
        });
    }

    /** @throws PhotoNotFoundException unless {@code album} has the photo */
    private static PhotoAlbum withPhoto(PhotoAlbum album, UUID photoId) {
        if (!album.contains(photoId)) {
            throw new PhotoNotFoundException(photoId);
        }
        return album;
    }

    /**
     * The row is already gone and committed, so the owner sees the photo deleted; a file that could not be deleted is
     * unreachable (it has no row) and is logged so a person can remove it.
     */
    private void deleteStoredFile(UUID photoId, PhotoFormat format) {
        try {
            store.delete(complex.tenant(), photoId, format);
        } catch (RuntimeException error) {
            log.warn("Could not delete the file of deleted photo {} of tenant {}", photoId, complex.tenant().value(),
                    error);
        }
    }

    /** Deleting a photo that was never stored does nothing, so this is safe whatever step failed. */
    private void discard(TenantId tenant, UUID photoId, PhotoFormat format, RuntimeException failure) {
        try {
            store.delete(tenant, photoId, format);
        } catch (RuntimeException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }
}
