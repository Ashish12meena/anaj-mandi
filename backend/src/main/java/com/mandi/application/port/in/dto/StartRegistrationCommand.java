package com.mandi.application.port.in.dto;

import com.mandi.domain.enums.Language;

/** As typed; the use case normalises the mobile and checks the password rules. */
public record StartRegistrationCommand(String name, String mobile, String email, String password,
                                       Language preferredLanguage) {
}
