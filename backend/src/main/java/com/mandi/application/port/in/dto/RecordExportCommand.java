package com.mandi.application.port.in.dto;

import java.time.LocalDate;

import com.mandi.domain.enums.ExportFormat;
import com.mandi.domain.enums.ExportReport;

/**
 * @param name whose statement or which account's book; null for the rest
 * @param from null = no start date; {@code to}: null = no end date
 * @param rows how many rows the file has
 */
public record RecordExportCommand(Long firmId, Long actorUserId, ExportReport report, ExportFormat format, String name,
                                  LocalDate from, LocalDate to, Integer rows) {
}
