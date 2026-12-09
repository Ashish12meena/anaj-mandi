package com.mandi.api.v1.stock.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;

/**
 * The firm's stock: holdings above zero by godown and crop, and purchases whose grain is not all
 * received yet. Weights in kg (3 decimals), money with 2, average cost per kg with 6, as strings.
 */
public record StockResponse(MembershipRole myRole, List<Holding> holdings, List<Awaiting> awaiting) {

    public record Godown(UUID id, String name) {
    }

    public record Crop(UUID id, String nameEn, String nameHi) {
    }

    public record Holding(Godown godown, Crop crop, String quantityKg, int bagCount, String avgCostPerKg, String value) {
    }

    public record Awaiting(UUID purchaseId, String purchaseNo, LocalDate purchaseDate, UUID farmerId, String farmerName,
                           Godown godown, Crop crop, String netWeightKg, String receivedKg, String pendingKg) {
    }
}
