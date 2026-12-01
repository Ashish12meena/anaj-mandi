package com.mandi.domain.entity.base;

import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

import lombok.Getter;
import lombok.ToString;

/**
 * The internal id: {@code bigint GENERATED ALWAYS AS IDENTITY} in sql/v1.
 *
 * <p>Used for joins inside the database only. It never leaves the backend: the API uses
 * {@code public_id} (docs/architecture.md section 6.3).
 *
 * <p>No {@code equals}/{@code hashCode} override and no Lombok {@code @Data} /
 * {@code @EqualsAndHashCode} on entities: identity is the database row.
 */
@MappedSuperclass
@Getter
@ToString(onlyExplicitlyIncluded = true)
public abstract class BaseEntity {

    @ToString.Include
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
}
