package com.mandi.application.port.in.dto;

import java.util.UUID;

/** @param mandiId null to add a mandi, the mandi's id to change its details */
public record SaveMandiCommand(Long adminUserId, UUID mandiId, String nameEn, String nameHi, String district, String state) {
}
