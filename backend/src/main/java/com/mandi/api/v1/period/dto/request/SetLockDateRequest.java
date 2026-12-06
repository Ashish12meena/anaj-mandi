package com.mandi.api.v1.period.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.Size;

/**
 * @param lockDate books locked up to this date (inclusive); null removes the lock
 * @param reason   required when the lock moves earlier or is removed (an unlock)
 */
public record SetLockDateRequest(LocalDate lockDate, @Size(max = 500) String reason) {
}
