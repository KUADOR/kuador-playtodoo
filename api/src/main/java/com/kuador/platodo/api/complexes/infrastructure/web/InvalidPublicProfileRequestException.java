package com.kuador.platodo.api.complexes.infrastructure.web;

/** A malformed request to the public profile; the message is developer-facing and names the field only. */
class InvalidPublicProfileRequestException extends RuntimeException {

    InvalidPublicProfileRequestException(String message) {
        super(message);
    }
}
