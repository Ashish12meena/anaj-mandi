package com.mandi.api.v1.crop.dto.response;

import java.util.List;

import com.mandi.domain.enums.MembershipRole;

/** @param crops active first, then by English name */
public record CropListResponse(MembershipRole myRole, List<CropResponse> crops) {
}
