package com.mandi.api.v1.mandi;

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
import com.mandi.api.v1.mandi.dto.request.AddFirmMandiRequest;
import com.mandi.api.v1.mandi.dto.request.ApplyStandardUpdateRequest;
import com.mandi.api.v1.mandi.dto.request.ChargeRuleRequest;
import com.mandi.api.v1.mandi.dto.request.EndRuleRequest;
import com.mandi.api.v1.mandi.dto.request.FirmMandiOptionsRequest;
import com.mandi.api.v1.mandi.dto.request.MandiBagWeightRequest;
import com.mandi.api.v1.mandi.dto.request.RoundingRuleRequest;
import com.mandi.api.v1.mandi.dto.request.WeightRuleRequest;
import com.mandi.api.v1.mandi.dto.response.FirmMandiListResponse;
import com.mandi.api.v1.mandi.dto.response.FirmMandiResponse;
import com.mandi.api.v1.mandi.dto.response.MandiRulesResponse;
import com.mandi.api.v1.mandi.dto.response.StandardUpdateResponse;
import com.mandi.api.v1.mandi.mapper.FirmMandiApiMapper;
import com.mandi.application.port.in.AddFirmMandiUseCase;
import com.mandi.application.port.in.ApplyStandardUpdateUseCase;
import com.mandi.application.port.in.EndMandiRuleUseCase;
import com.mandi.application.port.in.GetMandiRulesUseCase;
import com.mandi.application.port.in.GetStandardUpdateUseCase;
import com.mandi.application.port.in.ListFirmMandisUseCase;
import com.mandi.application.port.in.SaveChargeRuleUseCase;
import com.mandi.application.port.in.SaveRoundingRuleUseCase;
import com.mandi.application.port.in.SaveWeightRuleUseCase;
import com.mandi.application.port.in.SetDefaultFirmMandiUseCase;
import com.mandi.application.port.in.SetMandiBagWeightUseCase;
import com.mandi.application.port.in.UpdateFirmMandiOptionsUseCase;
import com.mandi.application.port.in.dto.AddFirmMandiCommand;
import com.mandi.application.port.in.dto.ApplyStandardUpdateCommand;
import com.mandi.application.port.in.dto.EndMandiRuleCommand;
import com.mandi.application.port.in.dto.FirmMandiCommand;
import com.mandi.application.port.in.dto.FirmMandiResult;
import com.mandi.application.port.in.dto.FirmMandisQuery;
import com.mandi.application.port.in.dto.MandiRulesQuery;
import com.mandi.application.port.in.dto.SetMandiBagWeightCommand;
import com.mandi.application.port.in.dto.StandardUpdateQuery;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.domain.enums.MandiRuleKind;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * The mandis of the active firm and their settings (PRD 5). A firm mandi is addressed by the
 * mandi's public id. Any member reads; only an owner changes (OWNER_ONLY). Rules are
 * effective-dated: a change ends the current rule the day before the new date (PRD 5.4).
 */
@RestController
@RequestMapping("/api/v1/firm-mandis")
@Tag(name = "Mandis and charges")
public class FirmMandiController {

    private final ListFirmMandisUseCase list;
    private final AddFirmMandiUseCase add;
    private final SetDefaultFirmMandiUseCase setDefault;
    private final UpdateFirmMandiOptionsUseCase options;
    private final GetMandiRulesUseCase rules;
    private final SaveChargeRuleUseCase saveCharge;
    private final SaveWeightRuleUseCase saveWeight;
    private final SaveRoundingRuleUseCase saveRounding;
    private final EndMandiRuleUseCase endRule;
    private final SetMandiBagWeightUseCase bagWeight;
    private final GetStandardUpdateUseCase standardUpdate;
    private final ApplyStandardUpdateUseCase applyStandard;
    private final SessionAuth session;
    private final FirmMandiApiMapper mapper;

    public FirmMandiController(ListFirmMandisUseCase list, AddFirmMandiUseCase add, SetDefaultFirmMandiUseCase setDefault,
                               UpdateFirmMandiOptionsUseCase options, GetMandiRulesUseCase rules,
                               SaveChargeRuleUseCase saveCharge, SaveWeightRuleUseCase saveWeight,
                               SaveRoundingRuleUseCase saveRounding, EndMandiRuleUseCase endRule,
                               SetMandiBagWeightUseCase bagWeight, GetStandardUpdateUseCase standardUpdate,
                               ApplyStandardUpdateUseCase applyStandard, SessionAuth session, FirmMandiApiMapper mapper) {
        this.list = list;
        this.add = add;
        this.setDefault = setDefault;
        this.options = options;
        this.rules = rules;
        this.saveCharge = saveCharge;
        this.saveWeight = saveWeight;
        this.saveRounding = saveRounding;
        this.endRule = endRule;
        this.bagWeight = bagWeight;
        this.standardUpdate = standardUpdate;
        this.applyStandard = applyStandard;
        this.session = session;
        this.mapper = mapper;
    }

    // ------------------------------------------------------------------ mandis

    @GetMapping
    @Operation(summary = "The firm's mandis, and the supported mandis it can still add")
    public ResponseEntity<ApiEnvelope<FirmMandiListResponse>> list(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new FirmMandisQuery(userId, session.activeFirmId(http)))));
    }

    @PostMapping
    @Operation(summary = "Add a supported mandi with a copy of its standard settings from today (owner only)")
    public ResponseEntity<ApiEnvelope<FirmMandiResponse>> add(@Valid @RequestBody AddFirmMandiRequest request,
                                                             HttpServletRequest http) {
        long userId = session.requireUserId();
        FirmMandiResult added = add.add(new AddFirmMandiCommand(userId, session.activeFirmId(http), request.mandiId()));
        return Responses.created(URI.create("/api/v1/firm-mandis/" + added.id()), mapper.toResponse(added));
    }

    @PutMapping("/{mandiId}/default")
    @Operation(summary = "Make this mandi the firm's default (owner only)")
    public ResponseEntity<ApiEnvelope<FirmMandiResponse>> makeDefault(@PathVariable UUID mandiId, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(setDefault.setDefault(new FirmMandiCommand(userId, session.activeFirmId(http), mandiId))));
    }

    @PutMapping("/{mandiId}/options")
    @Operation(summary = "Weight used for the amount and the part-filled bag rule (owner only)")
    public ResponseEntity<ApiEnvelope<FirmMandiResponse>> options(@PathVariable UUID mandiId,
                                                                 @Valid @RequestBody FirmMandiOptionsRequest request,
                                                                 HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(options.updateOptions(mapper.toOptions(request, userId, session.activeFirmId(http), mandiId))));
    }

    // ------------------------------------------------------------------ rules

    @GetMapping("/{mandiId}/rules")
    @Operation(summary = "Charges, weight deductions, rounding and bag weights of the mandi, with their history")
    public ResponseEntity<ApiEnvelope<MandiRulesResponse>> rules(@PathVariable UUID mandiId, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(rules.get(new MandiRulesQuery(userId, session.activeFirmId(http), mandiId))));
    }

    @PostMapping("/{mandiId}/charges")
    @Operation(summary = "Add a charge from a date (owner only)")
    public ResponseEntity<ApiEnvelope<MandiRulesResponse>> addCharge(@PathVariable UUID mandiId,
                                                                    @Valid @RequestBody ChargeRuleRequest request,
                                                                    HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(saveCharge.save(mapper.toCharge(request, userId, session.activeFirmId(http), mandiId, null))));
    }

    @PutMapping("/{mandiId}/charges/{ruleId}")
    @Operation(summary = "Change a charge from a date: it ends the day before and the new terms start (owner only)")
    public ResponseEntity<ApiEnvelope<MandiRulesResponse>> changeCharge(@PathVariable UUID mandiId, @PathVariable UUID ruleId,
                                                                       @Valid @RequestBody ChargeRuleRequest request,
                                                                       HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(saveCharge.save(mapper.toCharge(request, userId, session.activeFirmId(http), mandiId, ruleId))));
    }

    @PostMapping("/{mandiId}/charges/{ruleId}/end")
    @Operation(summary = "Stop a charge from a date (owner only)")
    public ResponseEntity<ApiEnvelope<MandiRulesResponse>> endCharge(@PathVariable UUID mandiId, @PathVariable UUID ruleId,
                                                                    @Valid @RequestBody EndRuleRequest request,
                                                                    HttpServletRequest http) {
        return end(MandiRuleKind.CHARGE, mandiId, ruleId, request, http);
    }

    @PostMapping("/{mandiId}/weight-rules")
    @Operation(summary = "Add a weight deduction from a date (owner only)")
    public ResponseEntity<ApiEnvelope<MandiRulesResponse>> addWeightRule(@PathVariable UUID mandiId,
                                                                        @Valid @RequestBody WeightRuleRequest request,
                                                                        HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(saveWeight.save(mapper.toWeight(request, userId, session.activeFirmId(http), mandiId, null))));
    }

    @PutMapping("/{mandiId}/weight-rules/{ruleId}")
    @Operation(summary = "Change a weight deduction from a date (owner only)")
    public ResponseEntity<ApiEnvelope<MandiRulesResponse>> changeWeightRule(@PathVariable UUID mandiId, @PathVariable UUID ruleId,
                                                                           @Valid @RequestBody WeightRuleRequest request,
                                                                           HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(saveWeight.save(mapper.toWeight(request, userId, session.activeFirmId(http), mandiId, ruleId))));
    }

    @PostMapping("/{mandiId}/weight-rules/{ruleId}/end")
    @Operation(summary = "Stop a weight deduction from a date (owner only)")
    public ResponseEntity<ApiEnvelope<MandiRulesResponse>> endWeightRule(@PathVariable UUID mandiId, @PathVariable UUID ruleId,
                                                                        @Valid @RequestBody EndRuleRequest request,
                                                                        HttpServletRequest http) {
        return end(MandiRuleKind.WEIGHT_DEDUCTION, mandiId, ruleId, request, http);
    }

    @PostMapping("/{mandiId}/rounding-rules")
    @Operation(summary = "Add a rounding rule from a date; one per target (owner only)")
    public ResponseEntity<ApiEnvelope<MandiRulesResponse>> addRoundingRule(@PathVariable UUID mandiId,
                                                                          @Valid @RequestBody RoundingRuleRequest request,
                                                                          HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(saveRounding.save(mapper.toRounding(request, userId, session.activeFirmId(http), mandiId, null))));
    }

    @PutMapping("/{mandiId}/rounding-rules/{ruleId}")
    @Operation(summary = "Change a rounding rule from a date (owner only)")
    public ResponseEntity<ApiEnvelope<MandiRulesResponse>> changeRoundingRule(@PathVariable UUID mandiId, @PathVariable UUID ruleId,
                                                                             @Valid @RequestBody RoundingRuleRequest request,
                                                                             HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(saveRounding.save(mapper.toRounding(request, userId, session.activeFirmId(http), mandiId, ruleId))));
    }

    @PostMapping("/{mandiId}/rounding-rules/{ruleId}/end")
    @Operation(summary = "Stop a rounding rule from a date (owner only)")
    public ResponseEntity<ApiEnvelope<MandiRulesResponse>> endRoundingRule(@PathVariable UUID mandiId, @PathVariable UUID ruleId,
                                                                          @Valid @RequestBody EndRuleRequest request,
                                                                          HttpServletRequest http) {
        return end(MandiRuleKind.ROUNDING, mandiId, ruleId, request, http);
    }

    @PutMapping("/{mandiId}/bag-weights/{cropId}")
    @Operation(summary = "Set a crop's bag weight in this mandi from a date; null ends it (owner only)")
    public ResponseEntity<ApiEnvelope<MandiRulesResponse>> bagWeight(@PathVariable UUID mandiId, @PathVariable UUID cropId,
                                                                    @Valid @RequestBody MandiBagWeightRequest request,
                                                                    HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(bagWeight.setBagWeight(new SetMandiBagWeightCommand(userId,
                session.activeFirmId(http), mandiId, cropId, request.bagWeightKg(), request.effectiveFrom()))));
    }

    // ------------------------------------------------------------------ standard update

    @GetMapping("/{mandiId}/standard-update")
    @Operation(summary = "What the mandi's updated standard settings would change (owner only)")
    public ResponseEntity<ApiEnvelope<StandardUpdateResponse>> standardUpdate(@PathVariable UUID mandiId, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(standardUpdate.get(new StandardUpdateQuery(userId, session.activeFirmId(http), mandiId))));
    }

    @PostMapping("/{mandiId}/standard-update")
    @Operation(summary = "Apply the updated standard settings from a date after the lock date (owner only)")
    public ResponseEntity<ApiEnvelope<MandiRulesResponse>> applyStandardUpdate(@PathVariable UUID mandiId,
                                                                              @Valid @RequestBody ApplyStandardUpdateRequest request,
                                                                              HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(applyStandard.apply(new ApplyStandardUpdateCommand(userId,
                session.activeFirmId(http), mandiId, request.effectiveFrom()))));
    }

    private ResponseEntity<ApiEnvelope<MandiRulesResponse>> end(MandiRuleKind kind, UUID mandiId, UUID ruleId,
                                                               EndRuleRequest request, HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(endRule.end(new EndMandiRuleCommand(userId, session.activeFirmId(http),
                mandiId, kind, ruleId, request.from()))));
    }
}
