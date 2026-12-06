package com.mandi.api.v1.mandi.dto.response;

import java.util.List;

import com.mandi.api.v1.masters.dto.response.MandiResponse;
import com.mandi.domain.enums.MembershipRole;

/**
 * @param mandis    the default first, then by name
 * @param available supported mandis the firm can still add, by name
 */
public record FirmMandiListResponse(MembershipRole myRole, List<FirmMandiResponse> mandis, List<MandiResponse> available) {
}
