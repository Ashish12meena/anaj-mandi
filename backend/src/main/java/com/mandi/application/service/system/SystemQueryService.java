package com.mandi.application.service.system;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Service;

import com.mandi.application.port.in.GetSystemInfoUseCase;
import com.mandi.application.port.in.dto.SystemInfoResult;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.infrastructure.config.properties.AppProperties;

@Service
class SystemQueryService implements GetSystemInfoUseCase {

    private final AppProperties properties;
    private final Clock clock;

    SystemQueryService(AppProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public SystemInfoResult get() {
        LocalDate today = BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
        return new SystemInfoResult(
                properties.name(),
                properties.businessTimeZone().getId(),
                today,
                BusinessCalendar.financialYearOf(today));
    }
}
