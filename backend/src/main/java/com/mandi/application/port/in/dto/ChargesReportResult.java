package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.mandi.domain.enums.ChargeTreatment;

/**
 * Charges on confirmed purchases or sales in a period (PRD 19.2, 19.4): each charge by the name on the
 * bills and its treatment, how many bills carried it and the total, largest first.
 */
public record ChargesReportResult(LocalDate from, LocalDate to, boolean sale, List<Row> rows) {

    public record Row(String nameEn, String nameHi, ChargeTreatment treatment, boolean oneOff, long count, BigDecimal amount) {
    }
}
