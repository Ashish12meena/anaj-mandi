package com.mandi.common.response;

import java.time.Instant;
import java.util.List;

import com.mandi.common.error.FieldViolation;

/**
 * The one response shape for every endpoint except 204 (docs/architecture.md section 6.8):
 *
 * <pre>
 * { "success": true, "status": 200, "code": "SUCCESS", "message": "...", "data": { ... },
 *   "errors": [], "meta": { "requestId": "...", "timestamp": "...", "path": "..." } }
 * </pre>
 */
public record ApiEnvelope<T>(
        boolean success,
        int status,
        String code,
        String message,
        T data,
        List<FieldViolation> errors,
        Meta meta) {

    public static final String SUCCESS = "SUCCESS";

    public record Meta(String requestId, Instant timestamp, String path) {
    }

    public static <T> ApiEnvelope<T> success(int status, String message, T data, Meta meta) {
        return new ApiEnvelope<>(true, status, SUCCESS, message, data, List.of(), meta);
    }

    public static ApiEnvelope<Void> failure(int status, String code, String message,
                                            List<FieldViolation> errors, Meta meta) {
        return new ApiEnvelope<>(false, status, code, message, null, List.copyOf(errors), meta);
    }
}
