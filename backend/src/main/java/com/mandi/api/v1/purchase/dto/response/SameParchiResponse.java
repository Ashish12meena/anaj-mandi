package com.mandi.api.v1.purchase.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.DocumentStatus;

/** Other purchases with the same Boli Parchi No. in the same mandi and financial year. */
public record SameParchiResponse(List<Item> purchases) {

    /** {@code purchaseNo}: null for a draft. */
    public record Item(UUID id, String purchaseNo, LocalDate purchaseDate, DocumentStatus status, String farmerName) {
    }
}
