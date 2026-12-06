package com.mandi.application.port.in.dto;

import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;

/**
 * @param firmId internal id, for the session only
 * @param id     public id
 */
public record ActiveFirmResult(Long firmId, UUID id, String name, MembershipRole role) {
}
