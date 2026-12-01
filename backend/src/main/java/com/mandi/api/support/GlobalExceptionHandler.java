package com.mandi.api.support;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.mandi.api.support.response.Responses;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.ErrorCategory;
import com.mandi.common.error.ErrorCode;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.common.response.ApiEnvelope;

/**
 * Turns every exception into the standard envelope (docs/architecture.md section 6.7).
 *
 * <ul>
 *   <li>400 - unreadable body, header or parameter; 422 - readable but invalid fields,
 *       each listed in {@code errors[]}.</li>
 *   <li>Every 5xx carries a fixed message; the detail goes to the log only.</li>
 *   <li>Controllers never catch exceptions to choose a status: they throw, this renders.</li>
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiEnvelope<Void>> handleApi(ApiException ex) {
        ErrorCode code = ex.errorCode();
        boolean serverSide = code.category() == ErrorCategory.SYSTEM || code.category() == ErrorCategory.EXTERNAL_SERVICE;
        if (serverSide) {
            log.error("Request failed errorKey={}", code.key(), ex);
            return render(code, code.defaultMessage(), List.of());   // fixed message for 5xx
        }
        log.info("Request refused errorKey={} status={}", code.key(), code.httpStatus());
        return render(code, ex.getMessage(), ex.violations());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiEnvelope<Void>> handleInvalid(MethodArgumentNotValidException ex) {
        List<FieldViolation> violations = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::toViolation)
                .toList();
        return render(MandiErrorCode.VALIDATION_FAILED, MandiErrorCode.VALIDATION_FAILED.defaultMessage(), violations);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingRequestHeaderException.class,
            MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ApiEnvelope<Void>> handleUnreadable(Exception ex) {
        log.info("Bad request reason={}", ex.getClass().getSimpleName());
        return render(MandiErrorCode.BAD_REQUEST, MandiErrorCode.BAD_REQUEST.defaultMessage(), List.of());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiEnvelope<Void>> handleNoRoute(NoResourceFoundException ex) {
        return render(MandiErrorCode.NOT_FOUND, MandiErrorCode.NOT_FOUND.defaultMessage(), List.of());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiEnvelope<Void>> handleMethod(HttpRequestMethodNotSupportedException ex) {
        return render(MandiErrorCode.METHOD_NOT_ALLOWED, MandiErrorCode.METHOD_NOT_ALLOWED.defaultMessage(), List.of());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiEnvelope<Void>> handleUnexpected(Exception ex) {
        log.error("Unexpected error errorKey={}", MandiErrorCode.INTERNAL_ERROR.key(), ex);
        return render(MandiErrorCode.INTERNAL_ERROR, MandiErrorCode.INTERNAL_ERROR.defaultMessage(), List.of());
    }

    private static ResponseEntity<ApiEnvelope<Void>> render(ErrorCode code, String message, List<FieldViolation> errors) {
        return ResponseEntity.status(code.httpStatus())
                .body(ApiEnvelope.failure(code.httpStatus(), code.code(), message, errors, Responses.meta()));
    }

    private static FieldViolation toViolation(FieldError error) {
        FieldErrorCode code = switch (error.getCode() == null ? "" : error.getCode()) {
            case "NotNull", "NotBlank", "NotEmpty" -> FieldErrorCode.REQUIRED;
            case "Size", "Length" -> FieldErrorCode.TOO_LONG;
            case "Pattern", "Email" -> FieldErrorCode.INVALID_FORMAT;
            case "Min", "Max", "DecimalMin", "DecimalMax", "Positive", "PositiveOrZero", "Range" -> FieldErrorCode.OUT_OF_RANGE;
            default -> FieldErrorCode.INVALID_VALUE;
        };
        return new FieldViolation(error.getField(), code, error.getDefaultMessage());
    }
}
