package com.mandi.api.v1.admin.mapper;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.admin.dto.request.SystemCropRequest;
import com.mandi.api.v1.admin.dto.response.AdminResponse;
import com.mandi.api.v1.admin.dto.response.SystemCropResponse;
import com.mandi.api.v1.identity.dto.request.LogInRequest;
import com.mandi.application.port.in.dto.AdminResult;
import com.mandi.application.port.in.dto.LogInCommand;
import com.mandi.application.port.in.dto.SaveSystemCropCommand;
import com.mandi.application.port.in.dto.SystemCropResult;

@Component
public class AdminApiMapper {

    public LogInCommand toCommand(LogInRequest r) {
        return new LogInCommand(r.mobile(), r.password());
    }

    public AdminResponse toResponse(AdminResult a) {
        return new AdminResponse(a.name(), a.mobile());
    }

    public SaveSystemCropCommand toCommand(SystemCropRequest r, long adminUserId, UUID cropId) {
        return new SaveSystemCropCommand(adminUserId, cropId, r.nameEn(), r.nameHi());
    }

    public SystemCropResponse toResponse(SystemCropResult c) {
        return new SystemCropResponse(c.id(), c.nameEn(), c.nameHi(), c.isActive());
    }
}
