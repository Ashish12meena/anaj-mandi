package com.mandi.api.v1.system.dto.response;

/** Dates go on the wire as ISO strings ("2026-11-29"); the frontend shows DD-MM-YYYY. */
public record SystemInfoResponse(
        String application,
        String businessTimeZone,
        String businessDate,
        String financialYear) {
}
