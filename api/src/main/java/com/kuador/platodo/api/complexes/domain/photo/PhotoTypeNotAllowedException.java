package com.kuador.platodo.api.complexes.domain.photo;

/** The file is not JPG, PNG or WEBP by its signature. */
public class PhotoTypeNotAllowedException extends RuntimeException {

    public PhotoTypeNotAllowedException() {
        super("The file is not a JPG, PNG or WEBP image");
    }
}
