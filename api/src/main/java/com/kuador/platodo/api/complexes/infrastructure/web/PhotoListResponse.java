package com.kuador.platodo.api.complexes.infrastructure.web;

import java.util.List;

import com.kuador.platodo.api.complexes.domain.photo.PhotoAlbum;
import com.kuador.platodo.api.complexes.infrastructure.web.PublicComplexResponse.PhotoResponse;

/** {@code PhotoList} schema: the photos in display order, cover first, and the limits shown by {@code app}. */
record PhotoListResponse(List<PhotoResponse> photos, int minPhotos, int maxPhotos) {

    static PhotoListResponse of(PhotoAlbum album) {
        return new PhotoListResponse(
                PublicComplexResponse.photosOf(album.photoIds(), PhotoLinks::onCurrentHost),
                PhotoAlbum.MIN_PHOTOS,
                PhotoAlbum.MAX_PHOTOS);
    }
}
