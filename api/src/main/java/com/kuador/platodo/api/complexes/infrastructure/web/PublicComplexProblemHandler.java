package com.kuador.platodo.api.complexes.infrastructure.web;

import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.kuador.platodo.api.complexes.application.ComplexUnavailableException;
import com.kuador.platodo.api.complexes.application.CourtNotFoundException;
import com.kuador.platodo.api.complexes.application.PhotoNotFoundException;

/** Translates the outcomes of the public complex use cases to the Problem Details of the contract. */
@RestControllerAdvice(assignableTypes = PublicComplexController.class)
class PublicComplexProblemHandler {

    @ExceptionHandler(ComplexUnavailableException.class)
    ProblemDetail complexUnavailable() {
        return PublicComplexProblem.TENANT_UNAVAILABLE.toProblem();
    }

    @ExceptionHandler(CourtNotFoundException.class)
    ProblemDetail courtNotFound() {
        return PublicComplexProblem.COURT_NOT_FOUND.toProblem();
    }

    @ExceptionHandler(PhotoNotFoundException.class)
    ProblemDetail photoNotFound() {
        return PublicComplexProblem.PHOTO_NOT_FOUND.toProblem();
    }

    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    ProblemDetail invalidRequest() {
        return PublicComplexProblem.INVALID_REQUEST.toProblem();
    }
}
