package com.kuador.platodo.api.complexes.application;

import java.util.UUID;

/** There is no photo with this id in the resolved complex. */
public class PhotoNotFoundException extends RuntimeException {

    public PhotoNotFoundException(UUID photoId) {
        super("No photo " + photoId + " in the resolved complex");
    }
}
