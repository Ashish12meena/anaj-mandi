package com.mandi.application.service.firm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mandi.application.port.in.dto.ApplyFirmRoleCommand;
import com.mandi.application.port.in.dto.FirmRoleCommand;
import com.mandi.application.port.in.dto.SaveFirmRoleCommand;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.firm.FirmRole;
import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.Permission;

/** docs/permissions-plan.md: a role is a preset, copied and not linked. */
class FirmRoleServiceTest {

    private static final Long FIRM = 1L;
    private static final Long OWNER = 2L;

    private final FirmRepositoryPort firms = mock(FirmRepositoryPort.class);
    private final FirmRoleService service = new FirmRoleService(firms, new FirmAccess(firms), mock(AuditRecorder.class));
    private final FirmRole buyer = role(10L, "Buyer", List.of(Permission.PURCHASE_VIEW));
    private final FirmRole keeper = role(11L, "Keeper", List.of(Permission.STOCK_VIEW));
    private final FirmMembership ravi = staff(20L, buyer, List.of(Permission.PURCHASE_VIEW, Permission.PURCHASE_PRINT));
    private final FirmMembership sita = staff(21L, keeper, List.of(Permission.STOCK_VIEW));

    @BeforeEach
    void firm() {
        when(firms.findActiveRole(FIRM, OWNER)).thenReturn(Optional.of(MembershipRole.OWNER));
        when(firms.lockFirm(anyLong())).thenReturn(Optional.of(new Firm()));
        when(firms.findRoles(FIRM)).thenReturn(List.of(buyer, keeper));
        when(firms.findRole(FIRM, buyer.getPublicId())).thenReturn(Optional.of(buyer));
        when(firms.findMemberships(FIRM)).thenReturn(List.of(ravi, sita));
        when(firms.saveRole(any())).thenAnswer(i -> {
            FirmRole r = i.getArgument(0);
            if (r.getId() == null) {
                ReflectionTestUtils.setField(r, "id", 99L);
            }
            return r;
        });
        when(firms.saveMembership(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void changingARoleLeavesItsUsersAsTheyAre() {
        service.update(save(buyer.getPublicId(), "Buyer", "purchase.view", "purchase.cancel"));
        assertThat(buyer.getPermissions()).containsExactlyInAnyOrder(Permission.PURCHASE_VIEW, Permission.PURCHASE_CANCEL);
        assertThat(ravi.getPermissions()).containsExactlyInAnyOrder(Permission.PURCHASE_VIEW, Permission.PURCHASE_PRINT);
    }

    @Test
    void applyingCopiesTheTicksOntoThoseAgreed() {
        service.apply(new ApplyFirmRoleCommand(OWNER, FIRM, buyer.getPublicId(), List.of(ravi.getPublicId())));
        assertThat(ravi.getPermissions()).containsExactly(Permission.PURCHASE_VIEW);
        assertThat(sita.getPermissions()).containsExactly(Permission.STOCK_VIEW);
    }

    @Test
    void applyingToSomeoneWithoutTheRoleChangesNobody() {
        refused(MandiErrorCode.CONFLICT, () -> service.apply(new ApplyFirmRoleCommand(OWNER, FIRM, buyer.getPublicId(),
                List.of(ravi.getPublicId(), sita.getPublicId()))));
        verify(firms, never()).saveMembership(any());
    }

    @Test
    void deletingARoleKeepsItsUsersTicks() {
        service.delete(new FirmRoleCommand(OWNER, FIRM, buyer.getPublicId()));
        assertThat(ravi.getFirmRoleId()).isNull();
        assertThat(ravi.getPermissions()).hasSize(2);
        assertThat(sita.getFirmRoleId()).isEqualTo(keeper.getId());
        verify(firms).deleteRole(buyer);
    }

    @Test
    void theNameIsUsedOnceWhateverItsCase() {
        refused(MandiErrorCode.ROLE_NAME_TAKEN, () -> service.create(save(null, " keeper ", "stock.view")));
        assertThat(service.update(save(buyer.getPublicId(), "BUYER", "purchase.view")).name()).isEqualTo("BUYER");
    }

    @Test
    void theTicksMustBeKnownAndHaveTheirSee() {
        refused(MandiErrorCode.VALIDATION_FAILED, () -> service.create(save(null, "New", "purchase.fly")));
        refused(MandiErrorCode.VALIDATION_FAILED, () -> service.create(save(null, "New", "purchase.cancel")));
        assertThat(service.create(save(null, "New", "purchase.cancel", "purchase.view")).permissions()).hasSize(2);
    }

    @Test
    void staffCannotTouchRolesWhateverTheirTicks() {
        when(firms.findActiveRole(FIRM, 3L)).thenReturn(Optional.of(MembershipRole.STAFF));
        refused(MandiErrorCode.OWNER_ONLY, () -> service.create(new SaveFirmRoleCommand(3L, FIRM, null, "Mine", List.of())));
    }

    private static void refused(MandiErrorCode code, org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.errorCode()).isEqualTo(code));
    }

    private static SaveFirmRoleCommand save(UUID id, String name, String... keys) {
        return new SaveFirmRoleCommand(OWNER, FIRM, id, name, List.of(keys));
    }

    private static FirmRole role(Long id, String name, List<Permission> ticks) {
        FirmRole r = new FirmRole();
        ReflectionTestUtils.setField(r, "id", id);
        r.setFirmId(FIRM);
        r.setName(name);
        r.setPermissions(ticks);
        return r;
    }

    private static FirmMembership staff(Long id, FirmRole role, List<Permission> ticks) {
        FirmMembership m = new FirmMembership();
        ReflectionTestUtils.setField(m, "id", id);
        m.setFirmId(FIRM);
        m.setUserId(id);
        m.setRole(MembershipRole.STAFF);
        m.setFirmRoleId(role.getId());
        m.setPermissions(ticks);
        return m;
    }
}
