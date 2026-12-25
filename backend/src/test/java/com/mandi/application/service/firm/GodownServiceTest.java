package com.mandi.application.service.firm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.mandi.application.port.in.dto.GodownResult;
import com.mandi.application.port.in.dto.GodownsQuery;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.GodownStockView;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.Permission;

/** Everyone picks a godown in the entry screens; what it holds is only for those who may see stock. */
class GodownServiceTest {

    private static final long FIRM = 1L;
    private static final long USER = 7L;

    private final FirmRepositoryPort firms = mock(FirmRepositoryPort.class);
    private final GodownRepositoryPort godowns = mock(GodownRepositoryPort.class);
    private final GodownService service = new GodownService(godowns, new FirmAccess(firms), mock(AuditRecorder.class),
            Clock.systemUTC());

    @BeforeEach
    void oneGodownWithStock() {
        Godown godown = mock(Godown.class);
        when(godown.getId()).thenReturn(5L);
        when(godown.getName()).thenReturn("Main");
        when(godowns.findAll(FIRM)).thenReturn(List.of(godown));
        when(godowns.findStock(FIRM)).thenReturn(List.of(new GodownStockView(5L, UUID.randomUUID(), "Wheat", null,
                new BigDecimal("200.000"), 4, new BigDecimal("4000.00"))));
    }

    @Test
    void staffWithoutAStockTickGetTheNamesOnly() {
        GodownResult godown = listedFor(EnumSet.of(Permission.PURCHASE_VIEW));
        assertThat(godown.name()).isEqualTo("Main");
        assertThat(godown.stock()).isEmpty();
        assertThat(godown.stockValue()).isNull();
        verify(godowns, never()).findStock(anyLong());
    }

    @Test
    void eitherStockTickShowsTheStock() {
        for (Permission tick : List.of(Permission.STOCK_VIEW, Permission.REPORT_STOCK)) {
            GodownResult godown = listedFor(EnumSet.of(tick));
            assertThat(godown.stock()).hasSize(1);
            assertThat(godown.stockValue()).isEqualByComparingTo("4000");
        }
    }

    private GodownResult listedFor(Set<Permission> ticks) {
        when(firms.findActiveRole(FIRM, USER)).thenReturn(Optional.of(MembershipRole.STAFF));
        when(firms.findPermissions(FIRM, USER)).thenReturn(ticks);
        return service.list(new GodownsQuery(USER, FIRM)).godowns().getFirst();
    }
}
