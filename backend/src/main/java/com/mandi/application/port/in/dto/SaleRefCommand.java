package com.mandi.application.port.in.dto;

import java.util.UUID;

/** A command that names only the sale (delete a draft). */
public record SaleRefCommand(Long firmId, Long actorUserId, UUID saleId) {
}
