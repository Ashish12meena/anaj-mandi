package com.mandi.api.v1.crop;

import java.net.URI;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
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
import com.mandi.api.v1.crop.dto.request.BagWeightRequest;
import com.mandi.api.v1.crop.dto.request.CreateCropRequest;
import com.mandi.api.v1.crop.dto.request.UpdateCropRequest;
import com.mandi.api.v1.crop.dto.response.CropListResponse;
import com.mandi.api.v1.crop.dto.response.CropResponse;
import com.mandi.api.v1.crop.mapper.CropApiMapper;
import com.mandi.application.port.in.CreateCropUseCase;
import com.mandi.application.port.in.DeactivateCropUseCase;
import com.mandi.application.port.in.ListCropsUseCase;
import com.mandi.application.port.in.ReactivateCropUseCase;
import com.mandi.application.port.in.SetCropBagWeightUseCase;
import com.mandi.application.port.in.UpdateCropUseCase;
import com.mandi.application.port.in.dto.CropCommand;
import com.mandi.application.port.in.dto.CropResult;
import com.mandi.application.port.in.dto.CropsQuery;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Crops of the active firm (PRD 6, 5.7). Any member can list them; only an owner changes them. */
@RestController
@RequestMapping("/api/v1/crops")
@Tag(name = "Crops")
public class CropController {

    private final ListCropsUseCase list;
    private final CreateCropUseCase create;
    private final UpdateCropUseCase update;
    private final SetCropBagWeightUseCase setBagWeight;
    private final DeactivateCropUseCase deactivate;
    private final ReactivateCropUseCase reactivate;
    private final SessionAuth session;
    private final CropApiMapper mapper;

    public CropController(ListCropsUseCase list, CreateCropUseCase create, UpdateCropUseCase update,
                          SetCropBagWeightUseCase setBagWeight, DeactivateCropUseCase deactivate,
                          ReactivateCropUseCase reactivate, SessionAuth session, CropApiMapper mapper) {
        this.list = list;
        this.create = create;
        this.update = update;
        this.setBagWeight = setBagWeight;
        this.deactivate = deactivate;
        this.reactivate = reactivate;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "Active system crops and the firm's own crops, with the firm's bag weights")
    public ResponseEntity<ApiEnvelope<CropListResponse>> list(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new CropsQuery(userId, session.activeFirmId(http)))));
    }

    @PostMapping
    @Operation(summary = "Add a firm crop (owner only); English names are unique among the firm's and system crops")
    public ResponseEntity<ApiEnvelope<CropResponse>> create(@Valid @RequestBody CreateCropRequest request,
                                                            HttpServletRequest http) {
        long userId = session.requireUserId();
        CropResult created = create.create(mapper.toCreate(request, userId, session.activeFirmId(http)));
        return Responses.created(URI.create("/api/v1/crops/" + created.id()), mapper.toResponse(created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Rename one of the firm's own crops (owner only; CROP_IS_SYSTEM for system crops)")
    public ResponseEntity<ApiEnvelope<CropResponse>> update(@PathVariable UUID id, @Valid @RequestBody UpdateCropRequest request,
                                                            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(update.update(mapper.toUpdate(request, userId, session.activeFirmId(http), id))));
    }

    @PutMapping("/{id}/bag-weight")
    @Operation(summary = "Set or clear (null) the firm's default bag weight for a crop (owner only)")
    public ResponseEntity<ApiEnvelope<CropResponse>> bagWeight(@PathVariable UUID id, @RequestBody BagWeightRequest request,
                                                               HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(
                setBagWeight.setBagWeight(mapper.toBagWeight(request, userId, session.activeFirmId(http), id))));
    }

    @PostMapping("/{id}/deactivate")
    @Operation(summary = "Hide one of the firm's own crops from new entries (owner only; not while in stock)")
    public ResponseEntity<ApiEnvelope<CropResponse>> deactivate(@PathVariable UUID id, HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(deactivate.deactivate(command(id, http))));
    }

    @PostMapping("/{id}/reactivate")
    @Operation(summary = "Bring one of the firm's own crops back (owner only)")
    public ResponseEntity<ApiEnvelope<CropResponse>> reactivate(@PathVariable UUID id, HttpServletRequest http) {
        return Responses.ok(mapper.toResponse(reactivate.reactivate(command(id, http))));
    }

    private CropCommand command(UUID cropId, HttpServletRequest http) {
        long userId = session.requireUserId();
        return new CropCommand(userId, session.activeFirmId(http), cropId);
    }
}
