package com.kuador.platodo.api.complexes.application;

import com.kuador.platodo.api.complexes.application.port.out.ProfileEditors;

/** The owner or an administrator sees the public profile of the complex and what it lacks to appear in the search. */
public final class GetPublicProfile {

    private final ProfileEditors editors;
    private final PublicProfileReader reader;

    public GetPublicProfile(ProfileEditors editors, PublicProfileReader reader) {
        this.editors = editors;
        this.reader = reader;
    }

    /**
     * @throws ProfileEditorNotAuthenticatedException if there is no authenticated user
     * @throws ProfileEditorForbiddenException        unless the user is the owner or an administrator
     */
    public PublicProfileView profile() {
        editors.requireReader();
        return reader.view();
    }
}
