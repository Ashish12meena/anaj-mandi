package com.mandi.application.port.in.dto;

import java.util.List;

import com.mandi.domain.enums.MembershipRole;

/** @param crops active first, then by English name */
public record CropListResult(MembershipRole myRole, List<CropResult> crops) {
}
