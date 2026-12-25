package com.mandi.application.service.firm;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.mandi.application.port.in.dto.BagWeightRuleResult;
import com.mandi.application.port.in.dto.ChargeRuleResult;
import com.mandi.application.port.in.dto.CropNameResult;
import com.mandi.application.port.in.dto.ExpenseCategoryOptionResult;
import com.mandi.application.port.in.dto.MandiRulesResult;
import com.mandi.application.port.in.dto.RoundingRuleResult;
import com.mandi.application.port.in.dto.WeightRuleResult;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MandiRepositoryPort;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.entity.settings.ChargeRule;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.entity.settings.MandiCropDefault;
import com.mandi.domain.entity.settings.RoundingRule;
import com.mandi.domain.entity.settings.WeightDeductionRule;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * What every use case on a firm mandi's settings shares: finding (and locking) the firm's mandi
 * from the mandi's public id, the lock-date check, "settings changed", and the read model.
 * Runs inside the caller's transaction.
 */
@Service
public class MandiSettingsAccess {

    private final FirmAccess access;
    private final FirmRepositoryPort firms;
    private final MandiRepositoryPort mandis;
    private final FirmSettingsRepositoryPort settings;
    private final CropRepositoryPort crops;
    private final LedgerRepositoryPort ledger;
    private final AppProperties properties;
    private final Clock clock;
    private final PeriodGuard periods;

    MandiSettingsAccess(FirmAccess access, FirmRepositoryPort firms, MandiRepositoryPort mandis,
                        FirmSettingsRepositoryPort settings, CropRepositoryPort crops, LedgerRepositoryPort ledger,
                        AppProperties properties, Clock clock, PeriodGuard periods) {
        this.access = access;
        this.firms = firms;
        this.mandis = mandis;
        this.settings = settings;
        this.crops = crops;
        this.ledger = ledger;
        this.properties = properties;
        this.clock = clock;
        this.periods = periods;
    }

    public LocalDate today() {
        return BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
    }

    /** The firm's active row for this mandi; MANDI_NOT_FOUND if the firm has not added it. */
    public FirmMandi firmMandi(Long firmId, UUID mandiId) {
        Mandi mandi = mandis.findByPublicId(mandiId).orElseThrow(() -> ApiException.of(MandiErrorCode.MANDI_NOT_FOUND));
        return settings.findFirmMandi(firmId, mandi.getId()).orElseThrow(() -> ApiException.of(MandiErrorCode.MANDI_NOT_FOUND));
    }

    /** The firm's active row for this mandi, if the firm has added it. */
    public Optional<FirmMandi> findFirmMandi(Long firmId, UUID mandiId) {
        return mandis.findByPublicId(mandiId).flatMap(m -> settings.findFirmMandi(firmId, m.getId()));
    }

    /** Permission check (settings.mandis), then the firm mandi locked for the rest of the transaction. */
    public FirmMandi lockForChange(Long firmId, Long actor, UUID mandiId) {
        access.require(firmId, actor, Permission.SETTINGS_MANDIS);
        Mandi mandi = mandis.findByPublicId(mandiId).orElseThrow(() -> ApiException.of(MandiErrorCode.MANDI_NOT_FOUND));
        return settings.lockFirmMandi(firmId, mandi.getId()).orElseThrow(() -> ApiException.of(MandiErrorCode.MANDI_NOT_FOUND));
    }

    /** A rule's date: required, and after the lock date (PRD 20.4). */
    public LocalDate openDate(Long firmId, LocalDate date, String field) {
        if (date == null) {
            throw ApiException.invalid(List.of(new FieldViolation(field, FieldErrorCode.REQUIRED, "Choose the date.")));
        }
        if (periods.isLocked(firmId, date)) {
            throw ApiException.of(MandiErrorCode.RULE_DATE_LOCKED);
        }
        return date;
    }

    /** Calculation settings changed: drafts made before now are recalculated (db/migration/V1_06__settings.sql). */
    public void settingsChanged(Long firmId) {
        firm(firmId).setSettingsChangedAt(clock.instant());
    }

    /** An active system crop or one of the firm's active crops, by public id; null stays null (all crops). */
    public Long cropId(Long firmId, UUID cropId) {
        if (cropId == null) {
            return null;
        }
        return crops.findForFirm(firmId, cropId).filter(c -> c.isActive()).map(c -> c.cropId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
    }

    /** One of the firm's active expense categories. */
    public Long expenseCategoryId(Long firmId, UUID categoryId) {
        return ledger.findCategory(firmId, categoryId).filter(ExpenseCategory::isActive).map(ExpenseCategory::getId)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.EXPENSE_CATEGORY_NOT_FOUND));
    }

    // ------------------------------------------------------------------ read model

    /** Every rule of the firm mandi, past, current and future, with the names they point at. */
    public MandiRulesResult rules(Long firmId, FirmMandi firmMandi) {
        Mandi mandi = mandis.findAllById(List.of(firmMandi.getMandiId())).getFirst();
        List<ChargeRule> charges = settings.findChargeRules(firmMandi.getId());
        List<WeightDeductionRule> weights = settings.findWeightDeductionRules(firmMandi.getId());
        List<RoundingRule> roundings = settings.findRoundingRules(firmMandi.getId());
        List<MandiCropDefault> bagWeights = settings.findBagWeights(firmMandi.getId());
        List<ExpenseCategory> categories = ledger.findCategories(firmId);

        Set<Long> cropIds = new HashSet<>();
        charges.forEach(r -> cropIds.add(r.getCropId()));
        weights.forEach(r -> cropIds.add(r.getCropId()));
        bagWeights.forEach(r -> cropIds.add(r.getCropId()));
        Names names = names(cropIds, categories);

        return new MandiRulesResult(mandi.getPublicId(), today(), firm(firmId).getLockDate(),
                charges.stream().map(names::charge).toList(),
                weights.stream().map(names::weight).toList(),
                roundings.stream().map(Names::rounding).toList(),
                bagWeights.stream().map(names::bagWeight).toList(),
                categories.stream().map(c -> new ExpenseCategoryOptionResult(c.getPublicId(), c.getNameEn(), c.getNameHi(),
                        c.getSystemKey(), c.isActive())).toList());
    }

    /** Crop and category names for rules that point at these ids. */
    public Names names(Collection<Long> cropIds, List<ExpenseCategory> categories) {
        Set<Long> ids = cropIds.stream().filter(id -> id != null).collect(Collectors.toSet());
        Map<Long, Crop> cropsById = crops.findAllById(ids).stream().collect(Collectors.toMap(Crop::getId, Function.identity()));
        Map<Long, UUID> categoryIds = categories.stream().collect(Collectors.toMap(ExpenseCategory::getId, ExpenseCategory::getPublicId));
        return new Names(cropsById, categoryIds);
    }

    public List<ExpenseCategory> categories(Long firmId) {
        return ledger.findCategories(firmId);
    }

    private Firm firm(Long firmId) {
        return firms.findFirm(firmId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
    }

    /** Turns rule rows into results, with crop names and category public ids. */
    public record Names(Map<Long, Crop> crops, Map<Long, UUID> categories) {

        public CropNameResult crop(Long cropId) {
            if (cropId == null) {
                return null;
            }
            Crop crop = crops.get(cropId);
            return crop == null ? null : new CropNameResult(crop.getPublicId(), crop.getNameEn(), crop.getNameHi());
        }

        public ChargeRuleResult charge(ChargeRule r) {
            return new ChargeRuleResult(r.getPublicId(), r.getAppliesTo(), crop(r.getCropId()), r.getNameEn(), r.getNameHi(),
                    r.getDescription(), r.getBasis(), r.getRate(), r.getTreatment(),
                    r.getExpenseCategoryId() == null ? null : categories.get(r.getExpenseCategoryId()),
                    r.isAutoApply(), r.getSortOrder(), r.getEffectiveFrom(), r.getEffectiveTo(), r.isActive(),
                    r.getSourceStandardRuleId() != null);
        }

        public WeightRuleResult weight(WeightDeductionRule r) {
            return new WeightRuleResult(r.getPublicId(), crop(r.getCropId()), r.getBasis(), r.getValue(),
                    r.getEffectiveFrom(), r.getEffectiveTo(), r.isActive(), r.getSourceStandardRuleId() != null);
        }

        public static RoundingRuleResult rounding(RoundingRule r) {
            return new RoundingRuleResult(r.getPublicId(), r.getTarget(), r.getPrecision(), r.getMode(),
                    r.getEffectiveFrom(), r.getEffectiveTo(), r.isActive(), r.getSourceStandardRuleId() != null);
        }

        public BagWeightRuleResult bagWeight(MandiCropDefault r) {
            return new BagWeightRuleResult(r.getPublicId(), crop(r.getCropId()), r.getBagWeightKg(),
                    r.getEffectiveFrom(), r.getEffectiveTo(), r.isActive(), r.getSourceStandardRuleId() != null);
        }
    }
}
