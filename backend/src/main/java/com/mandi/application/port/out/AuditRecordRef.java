package com.mandi.application.port.out;

import java.util.UUID;

/**
 * What an audit log entry is about, read from the record itself, so the screen can name it and open it.
 *
 * @param ref       its number or name: bill or voucher number, farmer, godown, charge... null when it has none
 *                  (a draft has no number yet)
 * @param party     the farmer, client, mandi or person it concerns, when there is one
 * @param partyKind {@code farmer} / {@code client} for a party record; otherwise null
 * @param publicId  the id to open it with, when its page opens by id (a purchase, a sale, a party)
 */
public record AuditRecordRef(String ref, String party, String partyKind, UUID publicId) {
}
