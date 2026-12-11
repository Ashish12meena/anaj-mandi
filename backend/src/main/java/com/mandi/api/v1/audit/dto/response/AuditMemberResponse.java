package com.mandi.api.v1.audit.dto.response;

import java.util.UUID;

/** A person to filter by: the id of their membership of the firm, and their name. */
public record AuditMemberResponse(UUID id, String name) {
}
