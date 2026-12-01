package com.kuador.platodo.api.complexes.infrastructure.identity;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.kuador.platodo.api.complexes.application.ProfileEditorForbiddenException;
import com.kuador.platodo.api.complexes.application.ProfileEditorNotAuthenticatedException;
import com.kuador.platodo.api.identity.application.port.in.AuthenticatedPrincipal;
import com.kuador.platodo.api.identity.application.port.in.CurrentPrincipal;
import com.kuador.platodo.api.identity.domain.AccountType;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;
import com.kuador.platodo.api.tenancy.application.port.in.TenantScope;

/** D16 and the contract: the owner reads and edits, an administrator only reads, nobody else does. */
class PrincipalProfileEditorsTest {

    private static final TenantId COMPLEX_A = new TenantId("0c143000-0000-4000-8000-00000000000a");
    private static final TenantId COMPLEX_B = new TenantId("0c143000-0000-4000-8000-00000000000b");

    private final PrincipalProfileEditors editors = new PrincipalProfileEditors();

    @Test
    void theOwnerOfTheComplexReadsAndEdits() {
        AuthenticatedPrincipal owner = AuthenticatedPrincipal.staff(UUID.randomUUID(), COMPLEX_A, "OWNER");

        onComplexA(owner, () -> {
            assertThatCode(editors::requireReader).doesNotThrowAnyException();
            assertThatCode(editors::requireOwner).doesNotThrowAnyException();
        });
    }

    @Test
    void anAdministratorOnlyReadsAndOtherStaffNeither() {
        onComplexA(AuthenticatedPrincipal.staff(UUID.randomUUID(), COMPLEX_A, "ADMIN"), () -> {
            assertThatCode(editors::requireReader).doesNotThrowAnyException();
            assertThatThrownBy(editors::requireOwner).isInstanceOf(ProfileEditorForbiddenException.class);
        });
        onComplexA(AuthenticatedPrincipal.staff(UUID.randomUUID(), COMPLEX_A, "STAFF"),
                () -> assertThatThrownBy(editors::requireReader).isInstanceOf(ProfileEditorForbiddenException.class));
    }

    @Test
    void theOwnerOfAnotherComplexOrAKuadorUserIsForbidden() {
        onComplexA(AuthenticatedPrincipal.staff(UUID.randomUUID(), COMPLEX_B, "OWNER"),
                () -> assertThatThrownBy(editors::requireReader).isInstanceOf(ProfileEditorForbiddenException.class));
        onComplexA(AuthenticatedPrincipal.global(UUID.randomUUID(), AccountType.PLATFORM, "SUPER_ADMIN"),
                () -> assertThatThrownBy(editors::requireReader).isInstanceOf(ProfileEditorForbiddenException.class));
    }

    @Test
    void withoutASessionTheRequestIsNotAuthenticated() {
        TenantScope.run(COMPLEX_A, () -> assertThatThrownBy(editors::requireReader)
                .isInstanceOf(ProfileEditorNotAuthenticatedException.class));
    }

    private static void onComplexA(AuthenticatedPrincipal principal, Runnable checks) {
        CurrentPrincipal.<Void, RuntimeException>call(principal, () -> {
            TenantScope.run(COMPLEX_A, checks);
            return null;
        });
    }
}
