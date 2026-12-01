package com.mandi.common.error;

import java.util.List;

/**
 * Thrown for any failure a caller should see. {@code GlobalExceptionHandler} renders it
 * as the standard envelope with {@link ErrorCode#httpStatus()}.
 *
 * <p>Usage: {@code throw ApiException.of(MandiErrorCode.NOT_FOUND);}
 */
public class ApiException extends RuntimeException {

    private final transient ErrorCode errorCode;
    private final transient List<FieldViolation> violations;

    private ApiException(ErrorCode errorCode, String message, List<FieldViolation> violations, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.violations = List.copyOf(violations);
    }

    public static ApiException of(ErrorCode errorCode) {
        return new ApiException(errorCode, errorCode.defaultMessage(), List.of(), null);
    }

    public static ApiException of(ErrorCode errorCode, String message) {
        return new ApiException(errorCode, message, List.of(), null);
    }

    public static ApiException of(ErrorCode errorCode, Throwable cause) {
        return new ApiException(errorCode, errorCode.defaultMessage(), List.of(), cause);
    }

    public static ApiException invalid(List<FieldViolation> violations) {
        return new ApiException(MandiErrorCode.VALIDATION_FAILED,
                MandiErrorCode.VALIDATION_FAILED.defaultMessage(), violations, null);
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public List<FieldViolation> violations() {
        return violations;
    }
}
