package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.PaymentStatus;

/**
 * Filters of the sale register (PRD 19.4); null = not filtered.
 *
 * @param search client name or bill number, any case
 * @param page   1-based; null = 1
 * @param size   null = 25, at most 100
 * @param export every row that matches instead of a page (ExportRows); needs the export permission too
 */
public record SalesQuery(Long firmId, Long actorUserId, LocalDate from, LocalDate to, UUID cropId, UUID godownId,
                         UUID clientId, String search, DocumentStatus status, PaymentStatus paymentStatus, Integer page,
                         Integer size, boolean export) {
}
