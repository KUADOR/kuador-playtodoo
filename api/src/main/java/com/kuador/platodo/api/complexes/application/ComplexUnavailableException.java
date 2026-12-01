package com.kuador.platodo.api.complexes.application;

/**
 * The resolved complex is not operating, so its public data answers as the tenant state does ("not available").
 * Only Kuador support reaches this point on a suspended or archived complex (ADR-020).
 */
public class ComplexUnavailableException extends RuntimeException {

    public ComplexUnavailableException() {
        super("The resolved complex is not active");
    }
}
