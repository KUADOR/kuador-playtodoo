package com.kuador.platodo.api.complexes.domain.photo;

/** The photo exceeds {@link PhotoFile#MAX_BYTES}. */
public class PhotoTooLargeException extends RuntimeException {

    public PhotoTooLargeException() {
        super("The photo exceeds 5 MB");
    }
}
