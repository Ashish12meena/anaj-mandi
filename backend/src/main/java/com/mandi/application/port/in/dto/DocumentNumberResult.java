package com.mandi.application.port.in.dto;

import com.mandi.domain.enums.DocumentType;

/** @param next the next number, formatted, e.g. P/2026-27/0113 */
public record DocumentNumberResult(DocumentType type, String prefix, int nextNumber, String next) {
}
