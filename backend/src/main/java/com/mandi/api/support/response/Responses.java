package com.mandi.api.support.response;

import java.net.URI;
import java.time.Instant;

import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.mandi.api.support.RequestIdFilter;
import com.mandi.common.response.ApiEnvelope;

/**
 * The only way controllers build a response (docs/architecture.md section 6.8).
 *
 * <pre>
 * return Responses.ok(mapper.toResponse(result));
 * return Responses.created(location, mapper.toResponse(result));
 * return Responses.noContent();
 * </pre>
 */
public final class Responses {

    private Responses() {
    }

    public static <T> ResponseEntity<ApiEnvelope<T>> ok(T data) {
        return ok(data, "OK");
    }

    public static <T> ResponseEntity<ApiEnvelope<T>> ok(T data, String message) {
        return ResponseEntity.ok(ApiEnvelope.success(200, message, data, meta()));
    }

    public static <T> ResponseEntity<ApiEnvelope<T>> created(URI location, T data) {
        return ResponseEntity.created(location).body(ApiEnvelope.success(201, "Created", data, meta()));
    }

    public static ResponseEntity<Void> noContent() {
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    /** Request id (from the MDC), time and path of the current request. */
    public static ApiEnvelope.Meta meta() {
        String path = null;
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            path = attributes.getRequest().getRequestURI();
        }
        return new ApiEnvelope.Meta(MDC.get(RequestIdFilter.MDC_KEY), Instant.now(), path);
    }
}
