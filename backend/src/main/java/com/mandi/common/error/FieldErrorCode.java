package com.mandi.common.error;

/** Why one field of a 422 response is invalid. The frontend translates these. */
public enum FieldErrorCode {
    REQUIRED,
    INVALID_FORMAT,
    INVALID_VALUE,
    TOO_SHORT,
    TOO_LONG,
    OUT_OF_RANGE,
    DUPLICATE,
    UNKNOWN_FIELD
}
