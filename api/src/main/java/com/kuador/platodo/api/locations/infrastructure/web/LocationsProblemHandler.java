package com.kuador.platodo.api.locations.infrastructure.web;

import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.kuador.platodo.api.locations.application.CityNotFoundException;
import com.kuador.platodo.api.locations.application.DpaCodeTakenException;
import com.kuador.platodo.api.locations.application.LocationNameTakenException;
import com.kuador.platodo.api.locations.application.ZoneNotFoundException;
import com.kuador.platodo.api.locations.domain.InvalidLocationException;

/** Problem Details of {@link PublicLocationController} and {@link LocationCatalogController}. */
@RestControllerAdvice(assignableTypes = {PublicLocationController.class, LocationCatalogController.class})
class LocationsProblemHandler {

    @ExceptionHandler({InvalidLocationException.class, InvalidLocationsRequestException.class})
    ProblemDetail invalidRequest(RuntimeException invalid) {
        return LocationsProblem.INVALID_REQUEST.toProblem(invalid.getMessage());
    }

    /** Malformed JSON, an unknown zone type, a missing query parameter or one of the wrong type. */
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class})
    ProblemDetail malformed() {
        return LocationsProblem.INVALID_REQUEST.toProblem();
    }

    @ExceptionHandler(CityNotFoundException.class)
    ProblemDetail cityNotFound() {
        return LocationsProblem.CITY_NOT_FOUND.toProblem();
    }

    @ExceptionHandler(ZoneNotFoundException.class)
    ProblemDetail zoneNotFound() {
        return LocationsProblem.ZONE_NOT_FOUND.toProblem();
    }

    @ExceptionHandler(LocationNameTakenException.class)
    ProblemDetail nameTaken() {
        return LocationsProblem.LOCATION_NAME_TAKEN.toProblem();
    }

    @ExceptionHandler(DpaCodeTakenException.class)
    ProblemDetail dpaCodeTaken() {
        return LocationsProblem.DPA_CODE_TAKEN.toProblem();
    }
}
