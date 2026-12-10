package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Margin per confirmed sale in a period (PRD 19.4), oldest first, with totals. */
public record SaleMarginsReportResult(LocalDate from, LocalDate to, List<Row> rows, BigDecimal netReceivable,
                                      BigDecimal costOfGoods, BigDecimal firmCharges, BigDecimal margin) {

    public record Row(UUID id, String saleNo, LocalDate saleDate, String client, String cropNameEn, String cropNameHi,
                      BigDecimal quantityKg, BigDecimal netReceivable, BigDecimal costOfGoods, BigDecimal firmCharges,
                      BigDecimal margin) {
    }
}
