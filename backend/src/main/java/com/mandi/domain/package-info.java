/**
 * Layer: domain - the core. JPA-annotated entities; no Spring, no I/O (docs/architecture.md section 3.1).
 *
 * <p>Owns: entities and their state transitions, enums (closed vocabularies mirroring
 * the CHECK constraints in sql/v1), invariants provable from the data in front of them,
 * and pure policy functions ({@code policy}).
 *
 * <p>Imports only the JDK, jakarta.persistence, Hibernate mapping annotations and Lombok.
 * A business rule here is tested with plain JUnit in milliseconds.
 */
package com.mandi.domain;
