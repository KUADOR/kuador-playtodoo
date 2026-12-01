package com.kuador.platodo.api.locations.infrastructure.web;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Problem Details of {@code contracts/locations.openapi.yaml}. Title and detail are developer-facing; clients map
 * {@code code} to the Spanish text of {@code ProblemCode}. Guard denials ({@code 401}, {@code 403}) are rendered for
 * every platform operation by Identity and access.
 */
enum LocationsProblem {

    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "invalid-request", "Invalid request", "Malformed body or parameters."),
    CITY_NOT_FOUND(HttpStatus.NOT_FOUND, "city-not-found", "City not found", "No city with this id."),
    ZONE_NOT_FOUND(HttpStatus.NOT_FOUND, "zone-not-found", "Zone not found", "No zone with this id."),
    LOCATION_NAME_TAKEN(HttpStatus.CONFLICT, "location-name-taken", "Location name taken",
            "The name is already used in the country (city) or in the city (zone)."),
    DPA_CODE_TAKEN(HttpStatus.CONFLICT, "dpa-code-taken", "DPA code taken", "The DPA code is already assigned.");

    private static final String TYPE_BASE = "https://playtodoo.com/problems/";
    private static final String CODE = "code";

    private final HttpStatus status;
    private final URI type;
    private final String title;
    private final String detail;

    LocationsProblem(HttpStatus status, String slug, String title, String detail) {
        this.status = status;
        this.type = URI.create(TYPE_BASE + slug);
        this.title = title;
        this.detail = detail;
    }

    ProblemDetail toProblem() {
        return toProblem(detail);
    }

    /** With a detail of this occurrence; it must never contain personal data. */
    ProblemDetail toProblem(String occurrenceDetail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, occurrenceDetail);
        problem.setType(type);
        problem.setTitle(title);
        problem.setProperty(CODE, name());
        return problem;
    }
}
