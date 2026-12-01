package com.mandi.common.error;

/**
 * A failure a caller can observe. Implemented by {@link MandiErrorCode}.
 *
 * <p>{@link #code()} is the wire code the frontend translates (several constants may
 * share one). {@link #key()} is the constant name, unique, used in logs.
 */
public interface ErrorCode {

    String code();

    int httpStatus();

    ErrorCategory category();

    /** English fallback; the frontend shows its own translation of {@link #code()}. */
    String defaultMessage();

    String key();
}
