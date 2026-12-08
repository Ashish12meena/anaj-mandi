package com.mandi.application.port.in.dto;

import java.util.UUID;

/** The record-only details of a confirmed purchase (PRD 9.9); null or blank clears one. */
public record UpdatePurchaseDetailsCommand(Long firmId, Long actorUserId, UUID purchaseId, String variety,
                                           String qualityNote, String lotRef, String vehicleNo, String weighmentRef,
                                           String notes) {
}
