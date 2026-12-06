package com.mandi.application.port.in.dto;

import com.mandi.domain.enums.OtpPurpose;

/** {@code purpose}: REGISTER or RESET_PASSWORD. */
public record ResendOtpCommand(String mobile, OtpPurpose purpose) {
}
