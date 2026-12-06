package com.mandi.domain.policy;

import com.mandi.domain.enums.DocumentType;

/**
 * Document numbers (PRD 18): one series per firm, document type and financial year, shown as
 * {@code P/2026-27/0001}. A firm's series row (document_sequences) is created when its first
 * document of that type and year is confirmed; until then the next number is 1 with the
 * default prefix.
 */
public final class DocumentNumbering {

    private DocumentNumbering() {
    }

    public static String defaultPrefix(DocumentType type) {
        return switch (type) {
            case PURCHASE -> "P";
            case SALE -> "S";
            case PAYMENT -> "PAY";
            case RECEIPT -> "RCT";
            case EXPENSE -> "EXP";
        };
    }

    /** e.g. ("P", "2026-27", 1) → "P/2026-27/0001". */
    public static String format(String prefix, String financialYear, int number) {
        return prefix + "/" + financialYear + "/" + String.format("%04d", number);
    }
}
