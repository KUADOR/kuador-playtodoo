package com.kuador.platodo.api.locations.domain;

/** A city or zone breaks a rule of the catalog. The message is developer-facing and never has personal data. */
public final class InvalidLocationException extends RuntimeException {

    public InvalidLocationException(String message) {
        super(message);
    }
}
