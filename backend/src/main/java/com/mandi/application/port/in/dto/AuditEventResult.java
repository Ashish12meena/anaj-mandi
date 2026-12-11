package com.mandi.application.port.in.dto;

import java.time.Instant;
import java.util.List;

import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.AuditRecordType;

/**
 * One audit log entry, ready to read: who did what to which record, when, and what changed.
 *
 * @param user    who acted; null if the account is gone
 * @param entity  the stored entity type, e.g. {@code charge_rule}: more precise than {@code type}
 * @param ref     the record's number or name; null when it has none (a draft) or no longer exists
 * @param party   the farmer, client, mandi or person it concerns, when there is one
 * @param link    where the record can be opened; null when it can't
 * @param changes old and new values, internal ids replaced by names; empty when nothing was stored
 */
public record AuditEventResult(Instant at, String user, AuditAction action, AuditRecordType type, String entity, String ref,
                               String party, AuditLinkResult link, List<AuditChangeResult> changes, String reason) {
}
