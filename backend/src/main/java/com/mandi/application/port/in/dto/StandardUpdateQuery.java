package com.mandi.application.port.in.dto;

import java.util.UUID;

/**
 * The changes in the mandi's standard settings since the firm last applied them.
 */
public record StandardUpdateQuery(
        Long actorUserId,
        Long firmId,
        UUID mandiId) {
}
