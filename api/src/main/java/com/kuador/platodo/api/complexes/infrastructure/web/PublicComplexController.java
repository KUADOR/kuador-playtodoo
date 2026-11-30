package com.kuador.platodo.api.complexes.infrastructure.web;

import java.time.Duration;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.kuador.platodo.api.complexes.application.GetPublicComplex;
import com.kuador.platodo.api.complexes.application.GetPublicComplexPhoto;
import com.kuador.platodo.api.complexes.application.GetPublicCourtAvailability;
import com.kuador.platodo.api.complexes.application.port.out.PublicPhotos.PhotoContent;

/**
 * «Public complex» operations of {@code contracts/public-complexes.openapi.yaml}, on the host of the complex and
 * without a session. Tenancy resolves the complex from the subdomain and rejects unknown or unavailable ones before
 * these handlers run.
 */
@RestController
class PublicComplexController {

    /** Photos are immutable by id. */
    private static final CacheControl PHOTO_CACHE = CacheControl.maxAge(Duration.ofDays(1)).cachePublic();

    private final GetPublicComplex getPublicComplex;
    private final GetPublicComplexPhoto getPublicComplexPhoto;
    private final GetPublicCourtAvailability getPublicCourtAvailability;

    PublicComplexController(GetPublicComplex getPublicComplex, GetPublicComplexPhoto getPublicComplexPhoto,
            GetPublicCourtAvailability getPublicCourtAvailability) {
        this.getPublicComplex = getPublicComplex;
        this.getPublicComplexPhoto = getPublicComplexPhoto;
        this.getPublicCourtAvailability = getPublicCourtAvailability;
    }

    @GetMapping(PublicComplexPaths.COMPLEX)
    PublicComplexResponse complex() {
        return PublicComplexResponse.of(getPublicComplex.detail(), PublicComplexController::photoUrl);
    }

    @GetMapping(PublicComplexPaths.PHOTO)
    ResponseEntity<byte[]> photo(@PathVariable UUID photoId) {
        PhotoContent photo = getPublicComplexPhoto.photo(photoId);
        return ResponseEntity.ok()
                .cacheControl(PHOTO_CACHE)
                .contentType(MediaType.parseMediaType(photo.mediaType()))
                .body(photo.bytes());
    }

    @GetMapping(PublicComplexPaths.COURT_AVAILABILITY)
    CourtAvailabilityResponse availability(@PathVariable UUID courtId,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate date) {
        return CourtAvailabilityResponse.of(getPublicCourtAvailability.on(courtId, date));
    }

    /** On the host of the request, so the URL names the complex it belongs to. */
    private static String photoUrl(UUID photoId) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path(PublicComplexPaths.PHOTO)
                .buildAndExpand(photoId)
                .toUriString();
    }
}
