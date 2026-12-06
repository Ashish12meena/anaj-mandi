package com.mandi.api.v1.masters;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.v1.masters.dto.response.MandiResponse;
import com.mandi.api.v1.masters.mapper.MastersApiMapper;
import com.mandi.application.port.in.ListSupportedMandisUseCase;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Supported mandis, read by firm users (PRD 5.1). Changing them is the admin area's job. */
@RestController
@RequestMapping("/api/v1/mandis")
@Tag(name = "Mandis")
public class MandiController {

    private final ListSupportedMandisUseCase listMandis;
    private final MastersApiMapper mapper;

    public MandiController(ListSupportedMandisUseCase listMandis, MastersApiMapper mapper) {
        this.listMandis = listMandis;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "Active supported mandis, by name; the app default is marked")
    public ResponseEntity<ApiEnvelope<List<MandiResponse>>> list() {
        return Responses.ok(listMandis.list().stream().map(mapper::toResponse).toList());
    }
}
