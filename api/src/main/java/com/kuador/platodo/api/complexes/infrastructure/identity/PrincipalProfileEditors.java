package com.kuador.platodo.api.complexes.infrastructure.identity;

import java.util.Set;

import com.kuador.platodo.api.complexes.application.ProfileEditorForbiddenException;
import com.kuador.platodo.api.complexes.application.ProfileEditorNotAuthenticatedException;
import com.kuador.platodo.api.complexes.application.port.out.ProfileEditors;
import com.kuador.platodo.api.identity.application.port.in.AuthenticatedPrincipal;
import com.kuador.platodo.api.identity.application.port.in.CurrentPrincipal;
import com.kuador.platodo.api.identity.domain.AccountType;
import com.kuador.platodo.api.tenancy.application.port.in.TenantScope;

/**
 * The staff member of the request, from the access token Identity and Access accepted, with the role of the contract:
 * {@code OWNER} reads and edits, {@code ADMIN} only reads, {@code STAFF} neither. The tenant of the token is checked
 * again against the resolved one, so a staff member never acts on another complex. Kuador support is not an editor of
 * the public profile.
 */
public final class PrincipalProfileEditors implements ProfileEditors {

    private static final String OWNER = "OWNER";
    private static final String ADMIN = "ADMIN";
    private static final Set<String> READERS = Set.of(OWNER, ADMIN);

    @Override
    public void requireReader() {
        requireRoleIn(READERS);
    }

    @Override
    public void requireOwner() {
        requireRoleIn(Set.of(OWNER));
    }

    private static void requireRoleIn(Set<String> allowedRoles) {
        AuthenticatedPrincipal principal = CurrentPrincipal.current()
                .orElseThrow(ProfileEditorNotAuthenticatedException::new);
        boolean staffOfThisComplex = principal.is(AccountType.STAFF)
                && principal.staffTenant().equals(TenantScope.current());
        if (!staffOfThisComplex || !allowedRoles.contains(principal.role())) {
            throw new ProfileEditorForbiddenException();
        }
    }
}
