package com.mandi.application.port.in.dto;

import java.time.LocalDate;

public record SystemInfoResult(
        String application,
        String businessTimeZone,
        LocalDate businessDate,
        String financialYear) {
}
