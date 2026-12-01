package com.kuador.platodo.api.complexes.domain.photo;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The photos of a complex in display order (decisions of the Equipo Kuador for PLATODO-97): from
 * {@value #MIN_PHOTOS} to {@value #MAX_PHOTOS}, and the first one is the cover. An album starts empty; once it has a
 * photo it never goes back to none. Immutable: every change returns the new album.
 */
public record PhotoAlbum(List<UUID> photoIds) {

    public static final int MIN_PHOTOS = 1;
    public static final int MAX_PHOTOS = 5;

    public PhotoAlbum {
        photoIds = List.copyOf(photoIds);
        if (photoIds.size() > MAX_PHOTOS) {
            throw new IllegalArgumentException("An album has at most " + MAX_PHOTOS + " photos");
        }
        if (new HashSet<>(photoIds).size() != photoIds.size()) {
            throw new IllegalArgumentException("A photo appears twice in the album");
        }
    }

    public Optional<UUID> cover() {
        return photoIds.stream().findFirst();
    }

    public boolean isEmpty() {
        return photoIds.isEmpty();
    }

    public boolean contains(UUID photoId) {
        return photoIds.contains(photoId);
    }

    /**
     * The album with {@code photoId} last, or as the cover when it is the first photo.
     *
     * @throws PhotoLimitReachedException if the album already has {@value #MAX_PHOTOS} photos
     */
    public PhotoAlbum add(UUID photoId) {
        if (photoIds.size() == MAX_PHOTOS) {
            throw new PhotoLimitReachedException();
        }
        List<UUID> added = new ArrayList<>(photoIds);
        added.add(photoId);
        return new PhotoAlbum(added);
    }

    /**
     * The album without {@code photoId}; when it was the cover, the next photo becomes the cover.
     *
     * @throws IllegalArgumentException       if the album does not contain the photo
     * @throws PhotoMinimumRequiredException  if it is the only photo
     */
    public PhotoAlbum remove(UUID photoId) {
        requireContains(photoId);
        if (photoIds.size() == MIN_PHOTOS) {
            throw new PhotoMinimumRequiredException();
        }
        List<UUID> remaining = new ArrayList<>(photoIds);
        remaining.remove(photoId);
        return new PhotoAlbum(remaining);
    }

    /**
     * The album in the order of {@code newOrder}, except that the cover does not change: it stays first and the other
     * photos follow in the given order.
     *
     * @throws InvalidPhotoOrderException if {@code newOrder} does not list every photo of the album exactly once
     */
    public PhotoAlbum reorder(List<UUID> newOrder) {
        if (newOrder.size() != photoIds.size() || !new HashSet<>(newOrder).equals(new HashSet<>(photoIds))) {
            throw new InvalidPhotoOrderException();
        }
        List<UUID> reordered = new ArrayList<>(photoIds.size());
        cover().ifPresent(reordered::add);
        newOrder.stream().filter(photoId -> !reordered.contains(photoId)).forEach(reordered::add);
        return new PhotoAlbum(reordered);
    }

    /**
     * The album with {@code photoId} first, as the cover; the other photos keep their order. Idempotent.
     *
     * @throws IllegalArgumentException if the album does not contain the photo
     */
    public PhotoAlbum withCover(UUID photoId) {
        requireContains(photoId);
        List<UUID> reordered = new ArrayList<>(photoIds.size());
        reordered.add(photoId);
        photoIds.stream().filter(other -> !other.equals(photoId)).forEach(reordered::add);
        return new PhotoAlbum(reordered);
    }

    private void requireContains(UUID photoId) {
        if (!contains(photoId)) {
            throw new IllegalArgumentException("Photo " + photoId + " is not in the album");
        }
    }
}
