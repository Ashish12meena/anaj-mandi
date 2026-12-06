package com.mandi.application.port.in.dto;

import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;

/** One firm in the firm switcher. */
public record UserFirmResult(UUID id, String name, String city, MembershipRole role) {
}
