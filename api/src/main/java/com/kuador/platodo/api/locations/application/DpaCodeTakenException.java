package com.kuador.platodo.api.locations.application;

/** The DPA code is already assigned. */
public final class DpaCodeTakenException extends RuntimeException {

    public DpaCodeTakenException() {
        super("The DPA code is already assigned.");
    }
}
