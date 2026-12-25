package com.mandi.api.v1.export.dto.request;

import java.time.LocalDate;

import com.mandi.domain.enums.ExportFormat;
import com.mandi.domain.enums.ExportReport;

/** @param name whose statement or which account's book; leave out for the rest */
public record RecordExportRequest(ExportReport report, ExportFormat format, String name, LocalDate from, LocalDate to,
                                  Integer rows) {
}
