package com.mandi.api.v1.audit.dto.response;

/** A stored value's name, and its old and new value as text; null = no value. */
public record AuditChangeResponse(String field, String before, String after) {
}
