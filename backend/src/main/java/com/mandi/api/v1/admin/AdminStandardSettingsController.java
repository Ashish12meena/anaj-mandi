package com.mandi.api.v1.admin;

import java.util.UUID;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.admin.dto.request.StandardBagWeightRequest;
import com.mandi.api.v1.admin.dto.request.StandardChargeRequest;
import com.mandi.api.v1.admin.dto.request.StandardMandiSettingsRequest;
import com.mandi.api.v1.admin.dto.request.StandardRoundingRuleRequest;
import com.mandi.api.v1.admin.dto.request.StandardWeightRuleRequest;
import com.mandi.api.v1.admin.dto.response.AdminMandiDetailResponse;
import com.mandi.api.v1.admin.mapper.AdminApiMapper;
import com.mandi.application.port.in.PublishStandardSettingsUseCase;
import com.mandi.application.port.in.RemoveStandardRuleUseCase;
import com.mandi.application.port.in.SaveStandardBagWeightUseCase;
import com.mandi.application.port.in.SaveStandardChargeUseCase;
import com.mandi.application.port.in.SaveStandardRoundingRuleUseCase;
import com.mandi.application.port.in.SaveStandardWeightRuleUseCase;
import com.mandi.application.port.in.UpdateStandardMandiSettingsUseCase;
import com.mandi.application.port.in.dto.PublishStandardSettingsCommand;
import com.mandi.application.port.in.dto.RemoveStandardRuleCommand;
import com.mandi.application.port.in.dto.RemoveStandardRuleCommand.Kind;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.common.web.Idempotent;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * A supported mandi's standard settings and "Publish to firms" (PRD 5.1). Every answer is the
 * mandi's detail as {@code GET /api/v1/admin/mandis/{id}} gives it. Edits change no firm; a firm
 * that uses the mandi sees them only after a publish, and applies them itself from a date.
 */
@RestController
@RequestMapping("/api/v1/admin/mandis/{id}")
@Tag(name = "Admin")
public class AdminStandardSettingsController {

    private final SaveStandardChargeUseCase saveCharge;
    private final SaveStandardWeightRuleUseCase saveWeightRule;
    private final SaveStandardRoundingRuleUseCase saveRoundingRule;
    private final SaveStandardBagWeightUseCase saveBagWeight;
    private final RemoveStandardRuleUseCase removeRule;
    private final UpdateStandardMandiSettingsUseCase updateSettings;
    private final PublishStandardSettingsUseCase publish;
    private final SessionAuth session;
    private final AdminApiMapper mapper;

    public AdminStandardSettingsController(SaveStandardChargeUseCase saveCharge, SaveStandardWeightRuleUseCase saveWeightRule,
                                           SaveStandardRoundingRuleUseCase saveRoundingRule, SaveStandardBagWeightUseCase saveBagWeight,
                                           RemoveStandardRuleUseCase removeRule, UpdateStandardMandiSettingsUseCase updateSettings,
                                           PublishStandardSettingsUseCase publish, SessionAuth session, AdminApiMapper mapper) {
        this.saveCharge = saveCharge;
        this.saveWeightRule = saveWeightRule;
        this.saveRoundingRule = saveRoundingRule;
        this.saveBagWeight = saveBagWeight;
        this.removeRule = removeRule;
        this.updateSettings = updateSettings;
        this.publish = publish;
        this.session = session;
        this.mapper = mapper;
    }

    @PutMapping("/settings")
    @Operation(summary = "The weight amounts are worked out on and the part-filled bag rule")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> settings(@PathVariable UUID id,
                                                                          @Valid @RequestBody StandardMandiSettingsRequest request) {
        return Responses.ok(mapper.toResponse(updateSettings.updateMandiSettings(mapper.toCommand(request, session.requireUserId(), id))));
    }

    @PostMapping("/charges")
    @Idempotent
    @Operation(summary = "Add a standard charge (firm-paid charges name an expense category key)")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> addCharge(@PathVariable UUID id,
                                                                           @Valid @RequestBody StandardChargeRequest request) {
        return Responses.ok(mapper.toResponse(saveCharge.saveCharge(mapper.toCommand(request, session.requireUserId(), id, null))));
    }

    @PutMapping("/charges/{ruleId}")
    @Operation(summary = "Change a standard charge; it keeps purchase or sale")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> changeCharge(@PathVariable UUID id, @PathVariable UUID ruleId,
                                                                              @Valid @RequestBody StandardChargeRequest request) {
        return Responses.ok(mapper.toResponse(saveCharge.saveCharge(mapper.toCommand(request, session.requireUserId(), id, ruleId))));
    }

    @PostMapping("/charges/{ruleId}/remove")
    @Operation(summary = "Remove a standard charge")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> removeCharge(@PathVariable UUID id, @PathVariable UUID ruleId) {
        return remove(id, Kind.CHARGE, ruleId);
    }

    @PostMapping("/weight-rules")
    @Idempotent
    @Operation(summary = "Add a standard weight deduction rule")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> addWeightRule(@PathVariable UUID id,
                                                                               @Valid @RequestBody StandardWeightRuleRequest request) {
        return Responses.ok(mapper.toResponse(saveWeightRule.saveWeightRule(mapper.toCommand(request, session.requireUserId(), id, null))));
    }

    @PutMapping("/weight-rules/{ruleId}")
    @Operation(summary = "Change a standard weight deduction rule")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> changeWeightRule(@PathVariable UUID id, @PathVariable UUID ruleId,
                                                                                  @Valid @RequestBody StandardWeightRuleRequest request) {
        return Responses.ok(mapper.toResponse(saveWeightRule.saveWeightRule(mapper.toCommand(request, session.requireUserId(), id, ruleId))));
    }

    @PostMapping("/weight-rules/{ruleId}/remove")
    @Operation(summary = "Remove a standard weight deduction rule")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> removeWeightRule(@PathVariable UUID id, @PathVariable UUID ruleId) {
        return remove(id, Kind.WEIGHT_RULE, ruleId);
    }

    @PostMapping("/rounding-rules")
    @Idempotent
    @Operation(summary = "Add a standard rounding rule, one per target (STANDARD_RULE_TAKEN)")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> addRoundingRule(@PathVariable UUID id,
                                                                                 @Valid @RequestBody StandardRoundingRuleRequest request) {
        return Responses.ok(mapper.toResponse(saveRoundingRule.saveRoundingRule(mapper.toCommand(request, session.requireUserId(), id, null))));
    }

    @PutMapping("/rounding-rules/{ruleId}")
    @Operation(summary = "Change a standard rounding rule; it keeps its target")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> changeRoundingRule(@PathVariable UUID id, @PathVariable UUID ruleId,
                                                                                    @Valid @RequestBody StandardRoundingRuleRequest request) {
        return Responses.ok(mapper.toResponse(saveRoundingRule.saveRoundingRule(mapper.toCommand(request, session.requireUserId(), id, ruleId))));
    }

    @PostMapping("/rounding-rules/{ruleId}/remove")
    @Operation(summary = "Remove a standard rounding rule")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> removeRoundingRule(@PathVariable UUID id, @PathVariable UUID ruleId) {
        return remove(id, Kind.ROUNDING_RULE, ruleId);
    }

    @PostMapping("/bag-weights")
    @Idempotent
    @Operation(summary = "Add a standard bag weight, one per crop (STANDARD_RULE_TAKEN)")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> addBagWeight(@PathVariable UUID id,
                                                                              @Valid @RequestBody StandardBagWeightRequest request) {
        return Responses.ok(mapper.toResponse(saveBagWeight.saveBagWeight(mapper.toCommand(request, session.requireUserId(), id, null))));
    }

    @PutMapping("/bag-weights/{ruleId}")
    @Operation(summary = "Change a standard bag weight; it keeps its crop")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> changeBagWeight(@PathVariable UUID id, @PathVariable UUID ruleId,
                                                                                 @Valid @RequestBody StandardBagWeightRequest request) {
        return Responses.ok(mapper.toResponse(saveBagWeight.saveBagWeight(mapper.toCommand(request, session.requireUserId(), id, ruleId))));
    }

    @PostMapping("/bag-weights/{ruleId}/remove")
    @Operation(summary = "Remove a standard bag weight")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> removeBagWeight(@PathVariable UUID id, @PathVariable UUID ruleId) {
        return remove(id, Kind.BAG_WEIGHT, ruleId);
    }

    @PostMapping("/publish")
    @Idempotent
    @Operation(summary = "Publish to firms: firms using the mandi see \"Updated standard charges available\" (NOTHING_TO_PUBLISH)")
    public ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> publish(@PathVariable UUID id) {
        return Responses.ok(mapper.toResponse(publish.publish(new PublishStandardSettingsCommand(session.requireUserId(), id))));
    }

    private ResponseEntity<ApiEnvelope<AdminMandiDetailResponse>> remove(UUID id, Kind kind, UUID ruleId) {
        return Responses.ok(mapper.toResponse(removeRule.removeRule(
                new RemoveStandardRuleCommand(session.requireUserId(), id, kind, ruleId))));
    }
}
