package com.mandi.application.port.in.dto;

import java.util.List;

import com.mandi.domain.enums.MembershipRole;

/**
 * The firm's mandis and the supported mandis it can still add (PRD 5.1).
 *
 * @param mandis    the default first, then by name
 * @param available active supported mandis the firm has not added, by name
 */
public record FirmMandiListResult(
        MembershipRole myRole,
        List<FirmMandiResult> mandis,
        List<SupportedMandiResult> available) {
}
