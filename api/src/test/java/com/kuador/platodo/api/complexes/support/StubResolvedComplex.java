package com.kuador.platodo.api.complexes.support;

import com.kuador.platodo.api.complexes.application.port.out.ResolvedComplex;

/** The resolved complex of a use case test: active with a registration name until the test changes it. */
public final class StubResolvedComplex implements ResolvedComplex {

    public static final String DISPLAY_NAME = "Canchas de prueba";

    private volatile boolean active = true;

    public void deactivate() {
        active = false;
    }

    @Override
    public String displayName() {
        return DISPLAY_NAME;
    }

    @Override
    public boolean isActive() {
        return active;
    }
}
