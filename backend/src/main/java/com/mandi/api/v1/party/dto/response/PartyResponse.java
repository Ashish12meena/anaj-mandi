package com.mandi.api.v1.party.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A farmer or client. Money is a decimal string (docs/architecture.md: decimals travel as strings).
 *
 * @param type           FARMER or CLIENT
 * @param mobile         +91XXXXXXXXXX, or null
 * @param balance        e.g. "12000.00". Farmer: what the firm owes them, negative = advance with
 *                       the farmer. Client: what they owe the firm, negative = advance from them
 * @param lastActivityOn date of the latest purchase, sale, payment or opening balance; null if none
 */
public record PartyResponse(UUID id, String type, String name, String mobile, String email, String villageCity,
                            String address, String district, String state, String notes, boolean isActive,
                            String balance, LocalDate lastActivityOn, Instant createdAt) {
}
