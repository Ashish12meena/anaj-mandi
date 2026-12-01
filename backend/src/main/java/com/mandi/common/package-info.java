/**
 * Shared kernel, kept small on purpose (docs/architecture.md section 3.6).
 *
 * <p>Admission rule: a type belongs here only if it is used by at least two layers
 * <b>and</b> encodes no business meaning - error codes, the response envelope, paging.
 * There is no {@code util} package and there will not be one.
 */
package com.mandi.common;
