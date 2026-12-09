package com.mandi.application.port.in.dto;

import java.util.UUID;

public record SaleQuery(Long firmId, Long actorUserId, UUID saleId) {
}
