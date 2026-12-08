package com.mandi.api.v1.admin;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.admin.dto.request.SystemCropRequest;
import com.mandi.api.v1.admin.dto.response.SystemCropResponse;
import com.mandi.api.v1.admin.mapper.AdminApiMapper;
import com.mandi.application.port.in.CreateSystemCropUseCase;
import com.mandi.application.port.in.ListSystemCropsUseCase;
import com.mandi.application.port.in.SetSystemCropActiveUseCase;
import com.mandi.application.port.in.UpdateSystemCropUseCase;
import com.mandi.application.port.in.dto.AdminQuery;
import com.mandi.application.port.in.dto.SetSystemCropActiveCommand;
import com.mandi.application.port.in.dto.SystemCropResult;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.common.web.Idempotent;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** System crops, kept by the platform administrator (PRD 4.8, 6). */
@RestController
@RequestMapping("/api/v1/admin/crops")
@Tag(name = "Admin")
public class AdminCropController {

    private final ListSystemCropsUseCase list;
    private final CreateSystemCropUseCase create;
    private final UpdateSystemCropUseCase update;
    private final SetSystemCropActiveUseCase setActive;
    private final SessionAuth session;
    private final AdminApiMapper mapper;

    public AdminCropController(ListSystemCropsUseCase list, CreateSystemCropUseCase create, UpdateSystemCropUseCase update,
                               SetSystemCropActiveUseCase setActive, SessionAuth session, AdminApiMapper mapper) {
        this.list = list;
        this.create = create;
        this.update = update;
        this.setActive = setActive;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "Every system crop, active first, then by English name")
    public ResponseEntity<ApiEnvelope<List<SystemCropResponse>>> list() {
        return Responses.ok(list.list(new AdminQuery(session.requireUserId())).stream().map(mapper::toResponse).toList());
    }

    @PostMapping
    @Idempotent
    @Operation(summary = "Add a system crop; English and Hindi names required, English name unique (CROP_NAME_TAKEN)")
    public ResponseEntity<ApiEnvelope<SystemCropResponse>> create(@Valid @RequestBody SystemCropRequest request) {
        SystemCropResult created = create.create(mapper.toCommand(request, session.requireUserId(), null));
        return Responses.created(URI.create("/api/v1/admin/crops/" + created.id()), mapper.toResponse(created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Rename a system crop; every firm sees the new names")
    public ResponseEntity<ApiEnvelope<SystemCropResponse>> update(@PathVariable UUID id, @Valid @RequestBody SystemCropRequest request) {
        return Responses.ok(mapper.toResponse(update.update(mapper.toCommand(request, session.requireUserId(), id))));
    }

    @PostMapping("/{id}/deactivate")
    @Operation(summary = "Hide a system crop from firms' new entries")
    public ResponseEntity<ApiEnvelope<SystemCropResponse>> deactivate(@PathVariable UUID id) {
        return Responses.ok(mapper.toResponse(setActive.setActive(new SetSystemCropActiveCommand(session.requireUserId(), id, false))));
    }

    @PostMapping("/{id}/reactivate")
    @Operation(summary = "Bring a system crop back")
    public ResponseEntity<ApiEnvelope<SystemCropResponse>> reactivate(@PathVariable UUID id) {
        return Responses.ok(mapper.toResponse(setActive.setActive(new SetSystemCropActiveCommand(session.requireUserId(), id, true))));
    }
}
