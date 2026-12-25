package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.mandi.domain.enums.MoneyAccountType;

/** @param balance what the books say the account holds (negative = overdrawn); null when the reader may not see balances */
public record MoneyAccountResult(UUID id, String name, MoneyAccountType type, String bankName, String accountNoLast4,
                                 String ifsc, boolean isActive, BigDecimal balance) {
}
