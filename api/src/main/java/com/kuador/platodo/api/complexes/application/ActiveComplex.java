package com.kuador.platodo.api.complexes.application;

import com.kuador.platodo.api.complexes.application.port.out.ResolvedComplex;

/** The rule shared by every public read of a complex: it answers only while the complex is active. */
final class ActiveComplex {

    private ActiveComplex() {
    }

    /** @throws ComplexUnavailableException if the resolved complex is not active */
    static void require(ResolvedComplex complex) {
        if (!complex.isActive()) {
            throw new ComplexUnavailableException();
        }
    }
}
