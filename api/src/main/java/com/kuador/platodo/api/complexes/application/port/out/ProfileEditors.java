package com.kuador.platodo.api.complexes.application.port.out;

import com.kuador.platodo.api.complexes.application.ProfileEditorForbiddenException;
import com.kuador.platodo.api.complexes.application.ProfileEditorNotAuthenticatedException;

/**
 * Who may see and change the public profile of the resolved complex (D16 of ADR-008 and the contract): its owner
 * reads and edits; its administrators only read. Provided by Identity and Access.
 */
public interface ProfileEditors {

    /**
     * @throws ProfileEditorNotAuthenticatedException if the request has no authenticated user
     * @throws ProfileEditorForbiddenException        unless the user is the owner or an administrator of the complex
     */
    void requireReader();

    /**
     * @throws ProfileEditorNotAuthenticatedException if the request has no authenticated user
     * @throws ProfileEditorForbiddenException        unless the user is the owner of the complex
     */
    void requireOwner();
}
