package com.mandi.api.v1.money.dto.response;

import java.util.UUID;

import com.mandi.domain.enums.MoneyAccountType;

public record MoneyAccountResponse(UUID id, String name, MoneyAccountType type, String bankName, String accountNoLast4,
                                   String ifsc, boolean isActive, String balance) {
}
