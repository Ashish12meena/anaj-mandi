package com.mandi.api.v1.godown.dto.response;

import java.util.List;

import com.mandi.domain.enums.MembershipRole;

/** @param godowns active first (the default first), then deactivated ones */
public record GodownListResponse(MembershipRole myRole, List<GodownResponse> godowns) {
}
