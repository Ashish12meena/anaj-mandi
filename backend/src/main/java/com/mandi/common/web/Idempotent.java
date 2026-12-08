package com.mandi.common.web;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks an endpoint that needs {@code X-Idempotency-Key} (docs/architecture.md section 6.5): every
 * create, confirm, cancel, payment and receipt. The same key with the same request gets the first
 * answer back and nothing runs twice. Put on controller methods; read by the idempotency filter.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {
}
