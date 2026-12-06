package com.mandi.infrastructure.persistence;

import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.OtpRepositoryPort;
import com.mandi.domain.entity.identity.OtpRequest;
import com.mandi.domain.enums.OtpPurpose;
import com.mandi.infrastructure.persistence.jpa.OtpRequestCommandRepository;
import com.mandi.infrastructure.persistence.jpa.OtpRequestQueryRepository;

@Component
class OtpRepositoryAdapter implements OtpRepositoryPort {

    private final OtpRequestQueryRepository query;
    private final OtpRequestCommandRepository command;

    OtpRepositoryAdapter(OtpRequestQueryRepository query, OtpRequestCommandRepository command) {
        this.query = query;
        this.command = command;
    }

    @Override
    public OtpRequest save(OtpRequest otp) {
        return command.save(otp);
    }

    @Override
    public Optional<OtpRequest> findLatestUnused(String mobile, OtpPurpose purpose) {
        return query.findFirstByMobileAndPurposeAndUsedAtIsNullOrderBySentAtDesc(mobile, purpose);
    }

    @Override
    public Optional<Instant> findLastSentAt(String mobile) {
        return query.findLastSentAt(mobile);
    }

    @Override
    public long countSentSince(String mobile, Instant since) {
        return query.countByMobileAndSentAtAfter(mobile, since);
    }
}
