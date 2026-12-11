package com.mandi.application.port.in.dto;

import java.util.UUID;

/** A person to filter the audit log by: their firm membership's id and their name. */
public record AuditMemberResult(UUID id, String name) {
}
