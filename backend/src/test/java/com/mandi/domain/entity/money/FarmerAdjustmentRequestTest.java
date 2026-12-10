package com.mandi.domain.entity.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.mandi.domain.enums.AdjustmentRequestStatus;

class FarmerAdjustmentRequestTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 10);
    private static final Instant AT = Instant.parse("2026-12-10T06:00:00Z");

    private static FarmerAdjustmentRequest pending() {
        FarmerAdjustmentRequest r = new FarmerAdjustmentRequest();
        r.setRequestDate(DAY);
        r.setAmount(new BigDecimal("2000.00"));
        r.setReason("Advance given before the app");
        return r;
    }

    @Test
    void anApprovalRecordsWhoWhenTheDateAndTheEntry() {
        FarmerAdjustmentRequest r = pending();
        r.approve(7L, AT, DAY.plusDays(2), 99L, "Checked the diary");
        assertThat(r.getStatus()).isEqualTo(AdjustmentRequestStatus.APPROVED);
        assertThat(r.isApproved()).isTrue();
        assertThat(r.getDecidedBy()).isEqualTo(7L);
        assertThat(r.getEffectiveDate()).isEqualTo(DAY.plusDays(2));
        assertThat(r.getJournalEntryId()).isEqualTo(99L);
        assertThat(r.getDecisionNote()).isEqualTo("Checked the diary");
    }

    @Test
    void notEffectiveBeforeItWasRequested() {
        assertThatThrownBy(() -> pending().approve(7L, AT, DAY.minusDays(1), 99L, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void decidedOnceAndOnlyAnApprovedOneIsCancelled() {
        FarmerAdjustmentRequest rejected = pending();
        rejected.reject(7L, AT, null);
        assertThat(rejected.getStatus()).isEqualTo(AdjustmentRequestStatus.REJECTED);
        assertThatThrownBy(() -> rejected.approve(7L, AT, DAY, 1L, null)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> rejected.cancel(7L, AT, "x")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> pending().cancel(7L, AT, "x")).isInstanceOf(IllegalStateException.class);

        FarmerAdjustmentRequest approved = pending();
        approved.approve(7L, AT, DAY, 1L, null);
        assertThatThrownBy(() -> approved.cancel(7L, AT, " ")).isInstanceOf(IllegalArgumentException.class);
        approved.cancel(8L, AT, "Recovered twice");
        assertThat(approved.getStatus()).isEqualTo(AdjustmentRequestStatus.CANCELLED);
        assertThat(approved.getCancelledBy()).isEqualTo(8L);
        assertThat(approved.getCancelReason()).isEqualTo("Recovered twice");
        assertThatThrownBy(() -> approved.cancel(8L, AT, "Again")).isInstanceOf(IllegalStateException.class);
    }
}
