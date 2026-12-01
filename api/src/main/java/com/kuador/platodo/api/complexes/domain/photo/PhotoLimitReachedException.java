package com.kuador.platodo.api.complexes.domain.photo;

/** The complex already has {@link PhotoAlbum#MAX_PHOTOS} photos. */
public class PhotoLimitReachedException extends RuntimeException {

    public PhotoLimitReachedException() {
        super("A complex has at most 5 photos");
    }
}
