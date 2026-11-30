package com.kuador.platodo.api.locations.infrastructure.web;

/** A request to the location catalog misses a required field. The message is developer-facing. */
final class InvalidLocationsRequestException extends RuntimeException {

    InvalidLocationsRequestException(String message) {
        super(message);
    }
}
