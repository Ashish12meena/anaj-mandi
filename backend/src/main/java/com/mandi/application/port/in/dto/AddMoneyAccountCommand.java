package com.mandi.application.port.in.dto;

import com.mandi.domain.enums.MoneyAccountType;

/**
 * @param accountNoLast4 last four digits of the bank account number, optional
 * @param ifsc           bank branch code, optional
 */
public record AddMoneyAccountCommand(Long actorUserId, Long firmId, String name, MoneyAccountType type, String bankName,
                                     String accountNoLast4, String ifsc) {
}
