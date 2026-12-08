package com.mandi.application.service.firm;

import java.time.LocalDate;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.domain.entity.firm.DocumentSequence;
import com.mandi.domain.enums.DocumentType;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.domain.policy.DocumentNumbering;

/**
 * The only way to take a document number (docs/architecture.md 3.4, PRD 18): one series per firm,
 * document type and financial year of the document's date. The series row is locked until the
 * caller's transaction ends, so two confirmations never get the same number; if the transaction
 * rolls back, so does the number, and the next confirmation takes it. A number once committed is
 * never reused, even when its document is cancelled.
 */
@Service
public class DocumentNumberAllocator {

    /** A number such as P/2026-27/0001 and the financial year it belongs to. */
    public record Allocated(String number, String financialYear) {
    }

    private final FirmRepositoryPort firms;

    DocumentNumberAllocator(FirmRepositoryPort firms) {
        this.firms = firms;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Allocated next(long firmId, DocumentType type, LocalDate documentDate, Long userId) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(documentDate, "documentDate");
        String financialYear = BusinessCalendar.financialYearOf(documentDate);
        DocumentSequence sequence = firms.lockDocumentSequence(firmId, type, financialYear,
                DocumentNumbering.defaultPrefix(type));
        int number = sequence.getNextNumber();
        sequence.setNextNumber(number + 1);
        sequence.setUpdatedBy(userId);
        firms.saveDocumentSequence(sequence);
        return new Allocated(DocumentNumbering.format(sequence.getPrefix(), financialYear, number), financialYear);
    }
}
