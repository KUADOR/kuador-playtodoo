package com.kuador.platodo.api.complexes.domain.search;

/** A search parameter is out of its range. The message is developer-facing and never carries the player location. */
public class InvalidSearchException extends RuntimeException {

    public InvalidSearchException(String message) {
        super(message);
    }
}
