package com.mandi.application.port.in.dto;

import java.util.UUID;

/** The record-only details of a confirmed sale (db/migration/V1_08__sales.sql); null or blank clears one. */
public record UpdateSaleDetailsCommand(Long firmId, Long actorUserId, UUID saleId, String vehicleNo, String clientRef,
                                       String notes) {
}
