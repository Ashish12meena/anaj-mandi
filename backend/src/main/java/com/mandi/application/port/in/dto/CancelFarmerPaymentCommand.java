package com.mandi.application.port.in.dto;

import java.util.UUID;

public record CancelFarmerPaymentCommand(Long firmId, Long actorUserId, UUID paymentId, String reason) {
}
