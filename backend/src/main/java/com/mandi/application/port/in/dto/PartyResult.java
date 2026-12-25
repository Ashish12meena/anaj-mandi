package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.domain.enums.PartyType;

/**
 * @param mobile         +91XXXXXXXXXX, or null
 * @param balance        farmer: what the firm owes them (negative = advance with the farmer);
 *                       client: what they owe the firm (negative = advance from the client). PRD 12.1, 14.6;
 *                       null when the reader may not see balances
 * @param lastActivityOn date of the latest posting for the party; null when there is none
 */
public record PartyResult(UUID id, PartyType type, String name, String mobile, String email, String villageCity,
                          String address, String district, String state, String notes, boolean isActive,
                          BigDecimal balance, LocalDate lastActivityOn, Instant createdAt) {

    public PartyResult withoutBalance() {
        return new PartyResult(id, type, name, mobile, email, villageCity, address, district, state, notes, isActive, null,
                null, createdAt);
    }
}
