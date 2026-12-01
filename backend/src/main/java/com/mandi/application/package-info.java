/**
 * Layer: application - use cases and transactions (docs/architecture.md section 4).
 *
 * <p>Owns: use cases ({@code port.in}, one method each), transaction boundaries
 * ({@code @Transactional} only in {@code service}), orchestration across aggregates,
 * firm re-verification, the single-door components, calls out through {@code port.out}.
 *
 * <p>Must not: know HTTP, return a domain entity (only {@code *Result} records leave
 * this package), contain SQL or Spring Data, or read the firm from a thread-local below the
 * controller: every command carries {@code firmId} explicitly.
 */
package com.mandi.application;
