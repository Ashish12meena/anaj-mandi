package com.mandi.common.error;

/** One invalid field in a 422 response: {@code {"field":"mobile","code":"INVALID_FORMAT","message":"..."}}. */
public record FieldViolation(String field, FieldErrorCode code, String message) {
}
