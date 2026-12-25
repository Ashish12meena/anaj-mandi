package com.mandi.application.service.purchase;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.mandi.application.port.in.dto.SavePurchaseCommand.LineChoice;
import com.mandi.application.port.in.dto.SavePurchaseCommand.OneOff;
import com.mandi.domain.enums.ChargeTreatment;

/** docs/permissions-plan.md: what counts as overriding a calculated charge. */
class ChargeChangesTest {

    private static final LineChoice OVERRIDE = new LineChoice("rule", false, new BigDecimal("50.00"), "Agreed");
    private static final LineChoice REMOVED = new LineChoice("rule", true, null, null);

    @Test
    void anOverrideOrARemovalIsAChange() {
        assertThat(ChargeChanges.any(List.of(), List.of(OVERRIDE), List.of())).isTrue();
        assertThat(ChargeChanges.any(List.of(), List.of(REMOVED), List.of())).isTrue();
        assertThat(ChargeChanges.any(List.of(OVERRIDE), List.of(REMOVED), List.of())).isTrue();
        assertThat(ChargeChanges.any(List.of(OVERRIDE),
                List.of(new LineChoice("rule", false, new BigDecimal("51"), "Agreed")), List.of())).isTrue();
    }

    @Test
    void whatIsAlreadySavedMayStayAndGoingBackIsAllowed() {
        assertThat(ChargeChanges.any(List.of(OVERRIDE),
                List.of(new LineChoice("rule", false, new BigDecimal("50"), "Agreed")), List.of())).isFalse();
        assertThat(ChargeChanges.any(List.of(OVERRIDE), List.of(), List.of())).isFalse();
    }

    @Test
    void aOneOffLineIsTypedNotCalculated() {
        OneOff typed = new OneOff("rule", "Loading", null, BigDecimal.TEN, ChargeTreatment.DEDUCT_FROM_FARMER, null);
        assertThat(ChargeChanges.any(List.of(), List.of(OVERRIDE), List.of(typed))).isFalse();
    }
}
