package com.mandi.application.port.in.dto;

import java.time.LocalDate;

/**
 * @param lockDate the new lock date; null removes the lock (an unlock)
 * @param reason   required when the lock moves earlier or is removed
 */
public record SetLockDateCommand(Long actorUserId, Long firmId, LocalDate lockDate, String reason) {
}
