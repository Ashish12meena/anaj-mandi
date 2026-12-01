package com.mandi.domain.enums;

import com.mandi.domain.entity.base.LowercaseEnumConverter;

/**
 * Why an OTP was sent.
 *
 * <p>Stored as lower-case text, matching the CHECK constraint in sql/v1
 * (otp_requests.purpose).
 */
public enum OtpPurpose {
    REGISTER,
    RESET_PASSWORD,
    CHANGE_MOBILE,
    STAFF_FIRST_LOGIN;

    /** Maps this enum to its lower-case database value. Use with {@code @Convert(converter = OtpPurpose.JpaConverter.class)}. */
    public static class JpaConverter extends LowercaseEnumConverter<OtpPurpose> {
        public JpaConverter() {
            super(OtpPurpose.class);
        }
    }
}
