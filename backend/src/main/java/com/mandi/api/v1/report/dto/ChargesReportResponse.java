package com.mandi.api.v1.report.dto;

import java.time.LocalDate;
import java.util.List;

import com.mandi.domain.enums.ChargeTreatment;

/** Charges on confirmed purchases or sales in a period (PRD 19.2, 19.4), largest first. */
public record ChargesReportResponse(LocalDate from, LocalDate to, String side, List<Row> rows) {

    public record Row(String nameEn, String nameHi, ChargeTreatment treatment, boolean oneOff, long count, String amount) {
    }
}
