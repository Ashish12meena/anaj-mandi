package com.mandi.api.v1.audit.dto.response;

import com.mandi.domain.enums.AuditActivity;

/** @param value total amount in rupees as text, without records cancelled since; null when the kind has no amount or none is left */
public record ActivityCountResponse(AuditActivity activity, long count, String value) {
}
