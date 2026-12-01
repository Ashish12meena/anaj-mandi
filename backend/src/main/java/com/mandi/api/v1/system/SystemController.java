package com.mandi.api.v1.system;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.v1.system.dto.response.SystemInfoResponse;
import com.mandi.api.v1.system.mapper.SystemApiMapper;
import com.mandi.application.port.in.GetSystemInfoUseCase;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Reference controller: the shape every controller follows (docs/architecture.md 6.2) -
 * read the context, map, call ONE use case, map back. No logic.
 */
@RestController
@RequestMapping("/api/v1/system")
@Tag(name = "System")
public class SystemController {

    private final GetSystemInfoUseCase getSystemInfo;
    private final SystemApiMapper mapper;

    public SystemController(GetSystemInfoUseCase getSystemInfo, SystemApiMapper mapper) {
        this.getSystemInfo = getSystemInfo;
        this.mapper = mapper;
    }

    @GetMapping("/info")
    @Operation(summary = "Application name, today's business date (India) and financial year")
    public ResponseEntity<ApiEnvelope<SystemInfoResponse>> info() {
        return Responses.ok(mapper.toResponse(getSystemInfo.get()));
    }
}
