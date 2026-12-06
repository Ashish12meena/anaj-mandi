package com.mandi.application.port.in.dto;

import java.util.UUID;

/**
 * The effective-dated settings of one firm mandi.
 */
public record MandiRulesQuery(
        Long actorUserId,
        Long firmId,
        UUID mandiId) {
}
