/**
 * Layer: infrastructure - outbound adapters and wiring (docs/architecture.md section 4).
 *
 * <p>Owns: implementations of {@code application.port.out} ({@code persistence}: one
 * {@code *RepositoryAdapter} per port, Spring Data repositories in {@code persistence.jpa}), HTTP clients (SMS), scheduled
 * workers, and every {@code @Configuration} ({@code config}).
 *
 * <p>Must not: contain a business rule, or be imported by name from any layer above -
 * the single exception is {@code config.properties} (records with no logic).
 */
package com.mandi.infrastructure;
