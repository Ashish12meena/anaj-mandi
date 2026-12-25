package com.mandi.application.service.firm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.EnumSet;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.Permission;

/** docs/permissions-plan.md: owners may do everything, staff only what is ticked. */
class FirmAccessTest {

    private static final Long FIRM = 1L;
    private static final Long USER = 2L;

    private final FirmRepositoryPort firms = mock(FirmRepositoryPort.class);
    private final FirmAccess access = new FirmAccess(firms);

    @ParameterizedTest
    @EnumSource(Permission.class)
    void staffNeedTheTick(Permission p) {
        when(firms.findActiveRole(FIRM, USER)).thenReturn(Optional.of(MembershipRole.STAFF));
        when(firms.findPermissions(FIRM, USER)).thenReturn(EnumSet.of(p));
        assertThat(access.require(FIRM, USER, p).can(p)).isTrue();

        when(firms.findPermissions(FIRM, USER)).thenReturn(EnumSet.complementOf(EnumSet.of(p)));
        assertThatThrownBy(() -> access.require(FIRM, USER, p))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(MandiErrorCode.PERMISSION_REQUIRED))
                .hasMessageContaining(p.key());
    }

    @Test
    void ownersHaveEverythingAndNoTicksAreRead() {
        when(firms.findActiveRole(FIRM, USER)).thenReturn(Optional.of(MembershipRole.OWNER));
        assertThat(access.member(FIRM, USER).permissions()).containsExactlyInAnyOrder(Permission.values());
        verify(firms, never()).findPermissions(anyLong(), anyLong());
    }

    @Test
    void oneOfSeveralIsEnough() {
        when(firms.findActiveRole(FIRM, USER)).thenReturn(Optional.of(MembershipRole.STAFF));
        when(firms.findPermissions(FIRM, USER)).thenReturn(EnumSet.of(Permission.REPORT_STOCK));
        assertThat(access.requireAny(FIRM, USER, Permission.STOCK_VIEW, Permission.REPORT_STOCK)).isNotNull();
    }

    @Test
    void everyTickStillLeavesUsersToTheOwner() {
        when(firms.findActiveRole(FIRM, USER)).thenReturn(Optional.of(MembershipRole.STAFF));
        when(firms.findPermissions(FIRM, USER)).thenReturn(EnumSet.allOf(Permission.class));
        assertThatThrownBy(() -> access.requireOwner(FIRM, USER)).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.errorCode()).isEqualTo(MandiErrorCode.OWNER_ONLY));
    }

    @Test
    void someoneOutsideTheFirmDoesNotSeeIt() {
        when(firms.findActiveRole(FIRM, USER)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> access.require(FIRM, USER, Permission.PURCHASE_VIEW))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(MandiErrorCode.FIRM_NOT_FOUND));
    }
}
