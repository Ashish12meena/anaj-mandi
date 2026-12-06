package com.mandi.application.service.firm;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.AddFirmMandiUseCase;
import com.mandi.application.port.in.ListFirmMandisUseCase;
import com.mandi.application.port.in.SetDefaultFirmMandiUseCase;
import com.mandi.application.port.in.UpdateFirmMandiOptionsUseCase;
import com.mandi.application.port.in.dto.AddFirmMandiCommand;
import com.mandi.application.port.in.dto.FirmMandiCommand;
import com.mandi.application.port.in.dto.FirmMandiListResult;
import com.mandi.application.port.in.dto.FirmMandiResult;
import com.mandi.application.port.in.dto.FirmMandisQuery;
import com.mandi.application.port.in.dto.SupportedMandiResult;
import com.mandi.application.port.in.dto.UpdateFirmMandiOptionsCommand;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.application.port.out.MandiRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.PartBagMode;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * The mandis a firm works in (PRD 5.1-5.3). Any member sees them; only an owner adds one (with
 * a copy of its standard settings), picks the default, or changes the firm-level options:
 * the weight used for the amount and the part-filled bag rule.
 */
@Service
class FirmMandiService implements ListFirmMandisUseCase, AddFirmMandiUseCase, SetDefaultFirmMandiUseCase,
        UpdateFirmMandiOptionsUseCase {

    private static final String ENTITY = "firm_mandi";
    private static final BigDecimal MAX_PART_BAG_KG = new BigDecimal("1000");

    private final FirmSettingsRepositoryPort settings;
    private final MandiRepositoryPort mandis;
    private final FirmRepositoryPort firms;
    private final FirmAccess access;
    private final MandiSettingsAccess mandiAccess;
    private final StandardSettingsCopy standardCopy;
    private final AuditRecorder audit;
    private final AppProperties properties;
    private final Clock clock;

    FirmMandiService(FirmSettingsRepositoryPort settings, MandiRepositoryPort mandis, FirmRepositoryPort firms,
                     FirmAccess access, MandiSettingsAccess mandiAccess, StandardSettingsCopy standardCopy,
                     AuditRecorder audit, AppProperties properties, Clock clock) {
        this.settings = settings;
        this.mandis = mandis;
        this.firms = firms;
        this.access = access;
        this.mandiAccess = mandiAccess;
        this.standardCopy = standardCopy;
        this.audit = audit;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public FirmMandiListResult list(FirmMandisQuery query) {
        MembershipRole role = access.roleOf(query.firmId(), query.actorUserId());
        List<FirmMandi> all = settings.findFirmMandis(query.firmId());
        Map<Long, Mandi> byId = mandis.findAllById(all.stream().map(FirmMandi::getMandiId).toList()).stream()
                .collect(Collectors.toMap(Mandi::getId, Function.identity()));
        List<FirmMandiResult> mine = all.stream().filter(FirmMandi::isActive)
                .sorted(Comparator.comparing((FirmMandi fm) -> !fm.isDefault())
                        .thenComparing(fm -> byId.get(fm.getMandiId()).getNameEn(), String.CASE_INSENSITIVE_ORDER))
                .map(fm -> toResult(fm, byId.get(fm.getMandiId())))
                .toList();
        Set<Long> added = all.stream().map(FirmMandi::getMandiId).collect(Collectors.toSet());
        List<SupportedMandiResult> available = mandis.findActive().stream().filter(m -> !added.contains(m.getId()))
                .map(m -> new SupportedMandiResult(m.getPublicId(), m.getNameEn(), m.getNameHi(), m.getDistrict(),
                        m.getState(), m.isAppDefault()))
                .toList();
        return new FirmMandiListResult(role, mine, available);
    }

    @Override
    @Transactional
    public FirmMandiResult add(AddFirmMandiCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        access.requireOwner(firmId, actor);
        Mandi mandi = mandis.findActiveByPublicId(command.mandiId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MANDI_NOT_FOUND));
        if (settings.findFirmMandis(firmId).stream().anyMatch(fm -> fm.getMandiId().equals(mandi.getId()))) {
            throw ApiException.of(MandiErrorCode.MANDI_ALREADY_ADDED);
        }
        // From today, or the day after the lock date if the books are locked up to today.
        LocalDate from = mandiAccess.today();
        LocalDate lockDate = firms.findFirm(firmId).map(f -> f.getLockDate()).orElse(null);
        if (lockDate != null && !from.isAfter(lockDate)) {
            from = lockDate.plusDays(1);
        }
        FirmMandi firmMandi = standardCopy.addMandi(firmId, actor, mandi, from, false);
        mandiAccess.settingsChanged(firmId);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("mandi", mandi.getNameEn());
        after.put("effectiveFrom", from.toString());
        after.put("standardVersion", mandi.getStandardSettingsVersion());
        audit.record(firmId, actor, ENTITY, firmMandi.getId(), AuditAction.CREATE, null, after, null);
        return toResult(firmMandi, mandi);
    }

    @Override
    @Transactional
    public FirmMandiResult setDefault(FirmMandiCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        FirmMandi firmMandi = mandiAccess.lockForOwner(firmId, actor, command.mandiId());
        if (!firmMandi.isDefault()) {
            Long firmMandiId = firmMandi.getId();
            settings.makeDefaultFirmMandi(firmId, firmMandiId, actor, clock.instant());
            audit.record(firmId, actor, ENTITY, firmMandiId, AuditAction.UPDATE,
                    Map.of("isDefault", false), Map.of("isDefault", true), null);
        }
        return reload(firmId, command.mandiId());
    }

    @Override
    @Transactional
    public FirmMandiResult updateOptions(UpdateFirmMandiOptionsCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        FirmMandi firmMandi = mandiAccess.lockForOwner(firmId, actor, command.mandiId());
        if (command.amountWeightBasis() == null || command.partBagMode() == null) {
            throw ApiException.invalid(List.of(new FieldViolation(command.amountWeightBasis() == null ? "amountWeightBasis" : "partBagMode",
                    FieldErrorCode.REQUIRED, "Choose an option.")));
        }
        BigDecimal minKg = command.partBagMode() == PartBagMode.FROM_KG ? validMinKg(command.partBagMinKg()) : null;

        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        if (firmMandi.getAmountWeightBasis() != command.amountWeightBasis()) {
            before.put("amountWeightBasis", firmMandi.getAmountWeightBasis().name());
            after.put("amountWeightBasis", command.amountWeightBasis().name());
            firmMandi.setAmountWeightBasis(command.amountWeightBasis());
        }
        if (firmMandi.getPartBagMode() != command.partBagMode()) {
            before.put("partBagMode", firmMandi.getPartBagMode().name());
            after.put("partBagMode", command.partBagMode().name());
            firmMandi.setPartBagMode(command.partBagMode());
        }
        BigDecimal currentMin = firmMandi.getPartBagMinKg();
        if (minKg == null ? currentMin != null : currentMin == null || minKg.compareTo(currentMin) != 0) {
            before.put("partBagMinKg", currentMin == null ? null : currentMin.toPlainString());
            after.put("partBagMinKg", minKg == null ? null : minKg.toPlainString());
            firmMandi.setPartBagMinKg(minKg);
        }
        if (!after.isEmpty()) {
            firmMandi.setUpdatedBy(actor);
            settings.saveFirmMandi(firmMandi);
            mandiAccess.settingsChanged(firmId);
            audit.record(firmId, actor, ENTITY, firmMandi.getId(), AuditAction.UPDATE, before, after, null);
        }
        return reload(firmId, command.mandiId());
    }

    private FirmMandiResult reload(Long firmId, java.util.UUID mandiId) {
        FirmMandi firmMandi = mandiAccess.firmMandi(firmId, mandiId);
        Mandi mandi = mandis.findAllById(List.of(firmMandi.getMandiId())).getFirst();
        return toResult(firmMandi, mandi);
    }

    private FirmMandiResult toResult(FirmMandi fm, Mandi m) {
        Objects.requireNonNull(m, "mandi");
        LocalDate addedOn = BusinessCalendar.today(fm.getCreatedAt() == null ? clock.instant() : fm.getCreatedAt(),
                properties.businessTimeZone());
        boolean update = m.getStandardSettingsVersion() > fm.getAppliedStandardVersion();
        return new FirmMandiResult(m.getPublicId(), m.getNameEn(), m.getNameHi(), m.getCity(), m.getDistrict(), m.getState(),
                fm.isDefault(), addedOn, fm.getAmountWeightBasis(), fm.getPartBagMode(), fm.getPartBagMinKg(), update,
                update ? m.getStandardSettingsPublishedAt() : null, m.isActive());
    }

    /** More than 0, at most 1000 kg, at most 3 decimals. */
    private static BigDecimal validMinKg(BigDecimal kg) {
        if (kg == null) {
            throw ApiException.invalid(List.of(new FieldViolation("partBagMinKg", FieldErrorCode.REQUIRED,
                    "Enter the weight from which a part-filled bag counts.")));
        }
        if (kg.signum() <= 0 || kg.compareTo(MAX_PART_BAG_KG) > 0 || kg.stripTrailingZeros().scale() > 3) {
            throw ApiException.invalid(List.of(new FieldViolation("partBagMinKg", FieldErrorCode.OUT_OF_RANGE,
                    "The weight is more than 0 and at most 1000 kg, with up to 3 decimals.")));
        }
        return kg.stripTrailingZeros().scale() < 0 ? kg.setScale(0) : kg.stripTrailingZeros();
    }
}
