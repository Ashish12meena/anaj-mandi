package com.mandi.api.v1.system.mapper;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.system.dto.response.SystemInfoResponse;
import com.mandi.application.port.in.dto.SystemInfoResult;

@Component
public class SystemApiMapper {

    public SystemInfoResponse toResponse(SystemInfoResult result) {
        return new SystemInfoResponse(
                result.application(),
                result.businessTimeZone(),
                result.businessDate().toString(),
                result.financialYear());
    }
}
