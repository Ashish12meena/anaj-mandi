package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** @param stockValue the sum of the stock lines' values */
public record GodownResult(UUID id, String name, String address, boolean isDefault, boolean isActive,
                           List<GodownStockResult> stock, BigDecimal stockValue) {
}
