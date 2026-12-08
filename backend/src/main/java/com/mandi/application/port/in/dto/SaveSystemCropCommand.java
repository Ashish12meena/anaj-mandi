package com.mandi.application.port.in.dto;

import java.util.UUID;

/** @param cropId null to add a crop, the crop's id to rename it */
public record SaveSystemCropCommand(Long adminUserId, UUID cropId, String nameEn, String nameHi) {
}
