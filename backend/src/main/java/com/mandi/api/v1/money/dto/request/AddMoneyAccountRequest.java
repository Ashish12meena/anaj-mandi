package com.mandi.api.v1.money.dto.request;

import jakarta.validation.constraints.Size;

import com.mandi.domain.enums.MoneyAccountType;

/** Bank details apply to a bank account only. */
public record AddMoneyAccountRequest(@Size(max = 100) String name, MoneyAccountType type, @Size(max = 100) String bankName,
                                     @Size(max = 4) String accountNoLast4, @Size(max = 11) String ifsc) {
}
