package com.mandi.application.port.in.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.DocumentStatus;

/** Purchases with the same Boli Parchi No. in the same mandi and financial year, oldest first; a few are enough to warn. */
public record SameParchiResult(List<Item> purchases) {

    /** {@code purchaseNo}: null for a draft. */
    public record Item(UUID id, String purchaseNo, LocalDate purchaseDate, DocumentStatus status, String farmerName) {
    }
}
