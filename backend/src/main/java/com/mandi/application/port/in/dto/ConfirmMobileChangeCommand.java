package com.mandi.application.port.in.dto;

/** @param activeFirmId internal id of the session's active firm, for the result; may be null */
public record ConfirmMobileChangeCommand(long userId, Long activeFirmId, String newMobile, String code) {
}
