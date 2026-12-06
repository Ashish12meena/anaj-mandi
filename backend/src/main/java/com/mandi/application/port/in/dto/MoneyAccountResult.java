package com.mandi.application.port.in.dto;

import java.util.UUID;

import com.mandi.domain.enums.MoneyAccountType;

public record MoneyAccountResult(UUID id, String name, MoneyAccountType type, String bankName, String accountNoLast4,
                                 String ifsc, boolean isActive) {
}
