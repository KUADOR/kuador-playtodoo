package com.kuador.platodo.api.complexes.infrastructure.web;

import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import com.kuador.platodo.api.complexes.application.LocationInvalidException;
import com.kuador.platodo.api.complexes.application.PhotoNotFoundException;
import com.kuador.platodo.api.complexes.application.ProfileEditorForbiddenException;
import com.kuador.platodo.api.complexes.application.ProfileEditorNotAuthenticatedException;
import com.kuador.platodo.api.complexes.domain.photo.InvalidPhotoOrderException;
import com.kuador.platodo.api.complexes.domain.photo.PhotoLimitReachedException;
import com.kuador.platodo.api.complexes.domain.photo.PhotoMinimumRequiredException;
import com.kuador.platodo.api.complexes.domain.photo.PhotoTooLargeException;
import com.kuador.platodo.api.complexes.domain.photo.PhotoTypeNotAllowedException;
import com.kuador.platodo.api.complexes.domain.profile.InvalidProfileException;

/**
 * Translates the outcomes of the public profile use cases to the Problem Details of the contract. Multipart is
 * resolved lazily ({@code spring.servlet.multipart.resolve-lazily}), so a file over the multipart limit fails while
 * this controller reads it and is answered here as {@code PHOTO_TOO_LARGE}.
 */
@RestControllerAdvice(assignableTypes = PublicProfileController.class)
class PublicProfileProblemHandler {

    @ExceptionHandler(ProfileEditorNotAuthenticatedException.class)
    ProblemDetail unauthenticated() {
        return PublicProfileProblem.UNAUTHENTICATED.toProblem();
    }

    @ExceptionHandler(ProfileEditorForbiddenException.class)
    ProblemDetail forbidden() {
        return PublicProfileProblem.FORBIDDEN.toProblem();
    }

    @ExceptionHandler(PhotoNotFoundException.class)
    ProblemDetail photoNotFound() {
        return PublicProfileProblem.PHOTO_NOT_FOUND.toProblem();
    }

    @ExceptionHandler({PhotoTooLargeException.class, MaxUploadSizeExceededException.class})
    ProblemDetail photoTooLarge() {
        return PublicProfileProblem.PHOTO_TOO_LARGE.toProblem();
    }

    @ExceptionHandler(PhotoTypeNotAllowedException.class)
    ProblemDetail photoTypeNotAllowed() {
        return PublicProfileProblem.PHOTO_TYPE_NOT_ALLOWED.toProblem();
    }

    @ExceptionHandler(PhotoLimitReachedException.class)
    ProblemDetail photoLimitReached() {
        return PublicProfileProblem.PHOTO_LIMIT_REACHED.toProblem();
    }

    @ExceptionHandler(PhotoMinimumRequiredException.class)
    ProblemDetail photoMinimumRequired() {
        return PublicProfileProblem.PHOTO_MINIMUM_REQUIRED.toProblem();
    }

    @ExceptionHandler(LocationInvalidException.class)
    ProblemDetail locationInvalid() {
        return PublicProfileProblem.LOCATION_INVALID.toProblem();
    }

    @ExceptionHandler({InvalidProfileException.class, InvalidPhotoOrderException.class})
    ProblemDetail validationFailed(RuntimeException error) {
        return PublicProfileProblem.VALIDATION_FAILED.toProblem(error.getMessage());
    }

    @ExceptionHandler(InvalidPublicProfileRequestException.class)
    ProblemDetail invalidRequest(InvalidPublicProfileRequestException error) {
        return PublicProfileProblem.INVALID_REQUEST.toProblem(error.getMessage());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
        MissingServletRequestPartException.class, MultipartException.class})
    ProblemDetail malformedRequest() {
        return PublicProfileProblem.INVALID_REQUEST.toProblem();
    }
}
