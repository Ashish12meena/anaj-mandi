package com.mandi.application.port.in.dto;

import java.util.List;

/** @param roles oldest first, so the starter roles come first */
public record FirmRoleListResult(List<FirmRoleResult> roles) {
}
