package com.kuador.platodo.api.complexes.domain.profile;

/** A field of the public profile breaks its rule; the message names the field and is for developers. */
public class InvalidProfileException extends RuntimeException {

    public InvalidProfileException(String message) {
        super(message);
    }
}
