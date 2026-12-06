package com.mandi.application.port.in.dto;

import java.util.UUID;

public record UpdateCropCommand(Long actorUserId, Long firmId, UUID cropId, String nameEn, String nameHi) {
}
