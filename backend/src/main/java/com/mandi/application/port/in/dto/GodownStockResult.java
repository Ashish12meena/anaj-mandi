package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** @param value at weighted average cost (PRD 11.3) */
public record GodownStockResult(UUID cropId, String cropNameEn, String cropNameHi, BigDecimal quantityKg,
                                int bagCount, BigDecimal value) {
}
