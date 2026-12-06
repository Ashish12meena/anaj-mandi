package com.mandi.domain.policy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.mandi.domain.enums.DocumentType;

class DocumentNumberingTest {

    @Test
    void formatsWithFourDigitsAndTheFinancialYear() {
        assertThat(DocumentNumbering.format("P", "2026-27", 1)).isEqualTo("P/2026-27/0001");
        assertThat(DocumentNumbering.format("S", "2026-27", 113)).isEqualTo("S/2026-27/0113");
        assertThat(DocumentNumbering.format("P", "2026-27", 12345)).isEqualTo("P/2026-27/12345");
    }

    @Test
    void everyDocumentTypeHasItsOwnPrefix() {
        assertThat(DocumentNumbering.defaultPrefix(DocumentType.PURCHASE)).isEqualTo("P");
        assertThat(DocumentNumbering.defaultPrefix(DocumentType.SALE)).isEqualTo("S");
        assertThat(DocumentNumbering.defaultPrefix(DocumentType.PAYMENT)).isEqualTo("PAY");
        assertThat(DocumentNumbering.defaultPrefix(DocumentType.RECEIPT)).isEqualTo("RCT");
        assertThat(DocumentNumbering.defaultPrefix(DocumentType.EXPENSE)).isEqualTo("EXP");
    }
}
