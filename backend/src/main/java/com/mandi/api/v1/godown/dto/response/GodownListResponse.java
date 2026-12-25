package com.mandi.api.v1.godown.dto.response;

import java.util.List;

/** @param godowns active first (the default first), then deactivated ones */
public record GodownListResponse(List<GodownResponse> godowns) {
}
