package com.mandi.application.port.in.dto;

import java.util.UUID;

/** A command that names only the purchase (delete a draft). */
public record PurchaseRefCommand(Long firmId, Long actorUserId, UUID purchaseId) {
}
