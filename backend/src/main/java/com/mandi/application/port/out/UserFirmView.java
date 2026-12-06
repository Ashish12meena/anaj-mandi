package com.mandi.application.port.out;

import java.time.Instant;
import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;

/**
 * One firm a user can open: an active membership of an active firm.
 *
 * @param firmId       internal id (never on the wire)
 * @param publicId     the firm's id on the wire
 * @param lastActiveAt when this user last used the firm; null = never
 */
public record UserFirmView(Long firmId, UUID publicId, String name, String city, MembershipRole role,
                           Instant lastActiveAt) {
}
