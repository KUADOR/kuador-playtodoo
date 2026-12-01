package com.kuador.platodo.api.complexes.infrastructure.web;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Problem Details of the «Public complex» and «Search» operations ({@code ProblemCode} of
 * {@code contracts/public-complexes.openapi.yaml}). Title and detail are developer-facing; clients map {@code code} to
 * the Spanish text shown to people. {@code TENANT_UNAVAILABLE} is the same problem the tenant state answers.
 */
enum PublicComplexProblem {

    TENANT_UNAVAILABLE(HttpStatus.FORBIDDEN, "tenant-unavailable", "Complex unavailable",
            "The complex of this host is not available."),
    COURT_NOT_FOUND(HttpStatus.NOT_FOUND, "court-not-found", "Court not found",
            "No active court with this id in this complex."),
    PHOTO_NOT_FOUND(HttpStatus.NOT_FOUND, "photo-not-found", "Photo not found",
            "No photo with this id in this complex."),
    ZONE_NOT_FOUND(HttpStatus.NOT_FOUND, "zone-not-found", "Zone not found",
            "No active zone with this id."),
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "invalid-request", "Invalid request",
            "Malformed body or parameters.");

    private static final String TYPE_BASE = "https://playtodoo.com/problems/";
    private static final String CODE = "code";

    private final HttpStatus status;
    private final URI type;
    private final String title;
    private final String detail;

    PublicComplexProblem(HttpStatus status, String slug, String title, String detail) {
        this.status = status;
        this.type = URI.create(TYPE_BASE + slug);
        this.title = title;
        this.detail = detail;
    }

    ProblemDetail toProblem() {
        return toProblem(detail);
    }

    /** @param occurrenceDetail developer-facing explanation of this occurrence, without personal data */
    ProblemDetail toProblem(String occurrenceDetail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, occurrenceDetail);
        problem.setType(type);
        problem.setTitle(title);
        problem.setProperty(CODE, name());
        return problem;
    }
}
