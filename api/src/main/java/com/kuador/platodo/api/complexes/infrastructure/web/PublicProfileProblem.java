package com.kuador.platodo.api.complexes.infrastructure.web;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Problem Details of the «Public profile» operations ({@code ProblemCode} of
 * {@code contracts/public-complexes.openapi.yaml}). Title and detail are developer-facing; {@code app} maps
 * {@code code} to the Spanish text shown to the owner, such as «Puedes tener como máximo 5 fotos.».
 */
enum PublicProfileProblem {

    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "invalid-request", "Invalid request", "Malformed body or parameters."),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "unauthenticated", "Authentication required",
            "A staff token of this complex is required."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "forbidden", "Forbidden",
            "The staff role does not allow this operation."),
    PHOTO_NOT_FOUND(HttpStatus.NOT_FOUND, "photo-not-found", "Photo not found",
            "No photo with this id in this complex."),
    PHOTO_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "photo-too-large", "Photo too large", "The maximum size is 5 MB."),
    VALIDATION_FAILED(HttpStatus.UNPROCESSABLE_CONTENT, "validation-failed", "Validation failed",
            "A field breaks its rule."),
    LOCATION_INVALID(HttpStatus.UNPROCESSABLE_CONTENT, "location-invalid", "Invalid location",
            "The city or the zone is unknown or inactive, or the zone does not belong to the city."),
    PHOTO_TYPE_NOT_ALLOWED(HttpStatus.UNPROCESSABLE_CONTENT, "photo-type-not-allowed", "Photo type not allowed",
            "The file is not JPG, PNG or WEBP by its signature."),
    PHOTO_LIMIT_REACHED(HttpStatus.UNPROCESSABLE_CONTENT, "photo-limit-reached", "Photo limit reached",
            "A complex has at most 5 photos."),
    PHOTO_MINIMUM_REQUIRED(HttpStatus.UNPROCESSABLE_CONTENT, "photo-minimum-required",
            "At least one photo is required", "A complex keeps at least 1 photo.");

    private static final String TYPE_BASE = "https://playtodoo.com/problems/";
    private static final String CODE = "code";

    private final HttpStatus status;
    private final URI type;
    private final String title;
    private final String detail;

    PublicProfileProblem(HttpStatus status, String slug, String title, String detail) {
        this.status = status;
        this.type = URI.create(TYPE_BASE + slug);
        this.title = title;
        this.detail = detail;
    }

    ProblemDetail toProblem() {
        return toProblem(detail);
    }

    /** With a developer-facing detail of this occurrence, which never contains personal data. */
    ProblemDetail toProblem(String occurrenceDetail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, occurrenceDetail);
        problem.setType(type);
        problem.setTitle(title);
        problem.setProperty(CODE, name());
        return problem;
    }
}
