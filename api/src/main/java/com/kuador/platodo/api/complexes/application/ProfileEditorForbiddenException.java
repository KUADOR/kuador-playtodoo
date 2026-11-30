package com.kuador.platodo.api.complexes.application;

/** The user is not the owner (or, to read, an administrator) of the complex of the request. */
public class ProfileEditorForbiddenException extends RuntimeException {

    public ProfileEditorForbiddenException() {
        super("The role of the user does not allow this operation on the public profile");
    }
}
