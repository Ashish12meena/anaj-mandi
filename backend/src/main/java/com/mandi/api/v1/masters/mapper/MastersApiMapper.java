package com.mandi.api.v1.masters.mapper;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.masters.dto.response.MandiResponse;
import com.mandi.application.port.in.dto.SupportedMandiResult;

@Component
public class MastersApiMapper {

    public MandiResponse toResponse(SupportedMandiResult result) {
        return new MandiResponse(result.id(), result.nameEn(), result.nameHi(), result.district(), result.state(),
                result.appDefault());
    }
}
