package com.kuador.platodo.api.complexes.domain.photo;

/** A new order that does not list every photo of the complex exactly once. */
public class InvalidPhotoOrderException extends RuntimeException {

    public InvalidPhotoOrderException() {
        super("The order must list every photo exactly once");
    }
}
