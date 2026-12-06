package com.mandi.application.port.in.dto;

import com.mandi.domain.enums.MembershipRole;

/**
 * @param name   used only when nobody has an account with this mobile number yet
 * @param mobile as typed; normalised by the service
 * @param role   null means staff
 */
public record AddFirmMemberCommand(Long actorUserId, Long firmId, String name, String mobile, MembershipRole role) {
}
