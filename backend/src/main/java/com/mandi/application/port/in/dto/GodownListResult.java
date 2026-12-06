package com.mandi.application.port.in.dto;

import java.util.List;

import com.mandi.domain.enums.MembershipRole;

/**
 * @param myRole   the reader's role (only an owner changes godowns)
 * @param godowns  active first (the default first), then deactivated ones
 */
public record GodownListResult(MembershipRole myRole, List<GodownResult> godowns) {
}
