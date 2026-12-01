/**
 * Layer: api - inbound HTTP adapters (docs/architecture.md section 4).
 *
 * <p>Owns: routing, Bean Validation, status codes, {@code Location} headers, OpenAPI,
 * reading the request context, mapping wire types to commands and results.
 *
 * <p>Must not: contain a business rule, open a transaction, touch a repository or
 * a repository, decide anything that outlives the response.
 *
 * <p>May import from {@code application} only {@code port.in} and {@code port.in.dto};
 * from {@code domain} only {@code enums}; from {@code infrastructure} only
 * {@code config.properties}. Versioned resources live in {@code api.v1.<module>}.
 */
package com.mandi.api;
