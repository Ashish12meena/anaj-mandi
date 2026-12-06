package com.mandi.api.v1.identity.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The new password; the user is the one whose code was verified in this session. */
public record CompletePasswordResetRequest(@NotNull @Size(max = 200) String password) {
}
