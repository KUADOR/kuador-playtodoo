package com.kuador.platodo.api.complexes.domain.photo;

/** The photo is the only one of the complex, which keeps at least {@link PhotoAlbum#MIN_PHOTOS}. */
public class PhotoMinimumRequiredException extends RuntimeException {

    public PhotoMinimumRequiredException() {
        super("A complex keeps at least 1 photo");
    }
}
