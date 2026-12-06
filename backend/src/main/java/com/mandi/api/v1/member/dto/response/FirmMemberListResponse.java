package com.mandi.api.v1.member.dto.response;

import java.util.List;

/** @param members active and invited first (owners first, then by name), then deactivated ones */
public record FirmMemberListResponse(List<FirmMemberResponse> members) {
}
