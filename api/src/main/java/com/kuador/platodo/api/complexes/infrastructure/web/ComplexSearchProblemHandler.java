package com.kuador.platodo.api.complexes.infrastructure.web;

import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.kuador.platodo.api.complexes.application.search.ZoneNotOfferedException;
import com.kuador.platodo.api.complexes.domain.search.InvalidSearchException;

/**
 * Translates the outcomes of the search to the Problem Details of the contracts. No detail echoes a parameter, so the
 * player location never reaches a response nor a log.
 */
@RestControllerAdvice(assignableTypes = ComplexSearchController.class)
class ComplexSearchProblemHandler {

    @ExceptionHandler(InvalidSearchException.class)
    ProblemDetail invalidSearch(InvalidSearchException invalid) {
        return PublicComplexProblem.INVALID_REQUEST.toProblem(invalid.getMessage());
    }

    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    ProblemDetail malformed() {
        return PublicComplexProblem.INVALID_REQUEST.toProblem();
    }

    @ExceptionHandler(ZoneNotOfferedException.class)
    ProblemDetail zoneNotFound() {
        return PublicComplexProblem.ZONE_NOT_FOUND.toProblem();
    }
}
