package com.mandi.infrastructure.persistence.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mandi.domain.entity.identity.OtpRequest;

/** Writes to {@code otp_requests}. */
public interface OtpRequestCommandRepository extends JpaRepository<OtpRequest, Long> {
}
