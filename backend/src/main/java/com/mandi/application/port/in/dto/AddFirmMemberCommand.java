package com.mandi.application.port.in.dto;

import java.util.UUID;

import com.mandi.domain.enums.MembershipRole;

/**
 * @param name   used only when nobody has an account with this mobile number yet
 * @param mobile as typed; normalised by the service
 * @param role   null means staff
 * @param firmRoleId the role whose ticks a staff member starts with; null means the Staff role
 */
public record AddFirmMemberCommand(Long actorUserId, Long firmId, String name, String mobile, MembershipRole role,
                                   UUID firmRoleId) {
}
