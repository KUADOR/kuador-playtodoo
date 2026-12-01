package com.kuador.platodo.api.complexes.application;

/** The request to see or change the public profile has no authenticated user. */
public class ProfileEditorNotAuthenticatedException extends RuntimeException {

    public ProfileEditorNotAuthenticatedException() {
        super("The public profile needs an authenticated staff member");
    }
}
