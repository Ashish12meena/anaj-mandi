package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.util.UUID;

/** One crop in one godown (stock_balances joined to crops). */
public record GodownStockView(Long godownId, UUID cropPublicId, String cropNameEn, String cropNameHi,
                              BigDecimal quantityKg, int bagCount, BigDecimal value) {
}
