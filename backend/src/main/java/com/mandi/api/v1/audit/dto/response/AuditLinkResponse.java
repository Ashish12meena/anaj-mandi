package com.mandi.api.v1.audit.dto.response;

import java.util.UUID;

/** The screen ({@code page}) that shows the record, with the record's id or a voucher number to search for. */
public record AuditLinkResponse(String page, UUID id, String search) {
}
