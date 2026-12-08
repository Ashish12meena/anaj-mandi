package com.mandi.application.port.in.dto;

import java.util.UUID;

public record FarmerPaymentQuery(Long firmId, Long actorUserId, UUID paymentId) {
}
