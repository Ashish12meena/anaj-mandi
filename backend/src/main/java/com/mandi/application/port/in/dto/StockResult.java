package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;

/**
 * The firm's stock: every godown + crop holding above zero (by godown, then crop), and the
 * confirmed purchases whose grain is not all received yet, oldest first (it cannot be sold).
 */
public record StockResult(MembershipRole role, List<Holding> holdings, List<Awaiting> awaiting) {

    public record Godown(UUID id, String name) {
    }

    public record Crop(UUID id, String nameEn, String nameHi) {
    }

    /** {@code value}: the holding's value at weighted average cost. */
    public record Holding(Godown godown, Crop crop, BigDecimal quantityKg, int bagCount, BigDecimal avgCostPerKg,
                          BigDecimal value) {
    }

    /** {@code godown}: the purchase's godown, null when none was chosen. */
    public record Awaiting(UUID purchaseId, String purchaseNo, LocalDate purchaseDate, UUID farmerId, String farmerName,
                           Godown godown, Crop crop, BigDecimal netWeightKg, BigDecimal receivedKg,
                           BigDecimal pendingKg) {
    }
}
