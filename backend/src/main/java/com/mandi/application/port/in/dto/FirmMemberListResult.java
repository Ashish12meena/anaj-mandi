package com.mandi.application.port.in.dto;

import java.util.List;

/** @param members active and invited first (owners first, then by name), then deactivated ones */
public record FirmMemberListResult(List<FirmMemberResult> members) {
}
