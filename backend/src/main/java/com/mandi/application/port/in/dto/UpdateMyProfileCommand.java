package com.mandi.application.port.in.dto;

/**
 * The signed-in user's own details. Name required; the rest optional, contact only (PRD 4.1).
 *
 * @param activeFirmId internal id of the session's active firm, for the result; may be null
 */
public record UpdateMyProfileCommand(long userId, Long activeFirmId, String name, String email, String alternateMobile,
                                     String city, String state, String address) {
}
