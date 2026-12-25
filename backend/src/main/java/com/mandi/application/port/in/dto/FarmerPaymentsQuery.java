package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

/**
 * Filters of the farmer payment register; null = not applied. {@code search} matches the farmer's
 * name or the voucher number.
 *
 * @param page 1-based; default 1
 * @param size default 50, at most 200
 * @param export every row that matches instead of a page (ExportRows); needs the export permission too
 */
public record FarmerPaymentsQuery(Long firmId, Long actorUserId, LocalDate from, LocalDate to, UUID farmerId,
                                  String search, UUID moneyAccountId, PaymentMode mode, RecordStatus status,
                                  Integer page, Integer size, boolean export) {
}
