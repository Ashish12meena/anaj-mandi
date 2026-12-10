package com.mandi.api.v1.report.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Margin per confirmed sale in a period (PRD 19.4), oldest first, with totals. */
public record SaleMarginsReportResponse(LocalDate from, LocalDate to, List<Row> rows, String netReceivable, String costOfGoods,
                                        String firmCharges, String margin) {

    public record Row(UUID id, String saleNo, LocalDate saleDate, String client, String cropNameEn, String cropNameHi,
                      String quantityKg, String netReceivable, String costOfGoods, String firmCharges, String margin) {
    }
}
