package com.mandi.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.application.port.out.MandiRepositoryPort;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.entity.masters.StandardChargeRule;
import com.mandi.domain.entity.masters.StandardCropDefault;
import com.mandi.domain.entity.masters.StandardRoundingRule;
import com.mandi.domain.entity.masters.StandardWeightDeductionRule;
import com.mandi.infrastructure.persistence.jpa.MandiQueryRepository;
import com.mandi.infrastructure.persistence.jpa.StandardChargeRuleQueryRepository;
import com.mandi.infrastructure.persistence.jpa.StandardCropDefaultQueryRepository;
import com.mandi.infrastructure.persistence.jpa.StandardRoundingRuleQueryRepository;
import com.mandi.infrastructure.persistence.jpa.StandardWeightDeductionRuleQueryRepository;

@Component
class MandiRepositoryAdapter implements MandiRepositoryPort {

    private final MandiQueryRepository mandis;
    private final StandardChargeRuleQueryRepository charges;
    private final StandardWeightDeductionRuleQueryRepository weightDeductions;
    private final StandardRoundingRuleQueryRepository roundings;
    private final StandardCropDefaultQueryRepository cropDefaults;

    MandiRepositoryAdapter(MandiQueryRepository mandis, StandardChargeRuleQueryRepository charges,
                           StandardWeightDeductionRuleQueryRepository weightDeductions,
                           StandardRoundingRuleQueryRepository roundings,
                           StandardCropDefaultQueryRepository cropDefaults) {
        this.mandis = mandis;
        this.charges = charges;
        this.weightDeductions = weightDeductions;
        this.roundings = roundings;
        this.cropDefaults = cropDefaults;
    }

    @Override
    public List<Mandi> findActive() {
        return mandis.findByIsActiveTrueOrderByNameEnAscIdAsc();
    }

    @Override
    public Optional<Mandi> findActiveByPublicId(UUID publicId) {
        return mandis.findByPublicIdAndIsActiveTrue(publicId);
    }

    @Override
    public Optional<Mandi> findAppDefault() {
        return mandis.findFirstByIsAppDefaultTrueAndIsActiveTrue();
    }

    @Override
    public List<StandardChargeRule> findActiveChargeRules(long mandiId) {
        return charges.findByMandiIdAndIsActiveTrueOrderBySortOrderAscIdAsc(mandiId);
    }

    @Override
    public List<StandardWeightDeductionRule> findActiveWeightDeductionRules(long mandiId) {
        return weightDeductions.findByMandiIdAndIsActiveTrueOrderByIdAsc(mandiId);
    }

    @Override
    public List<StandardRoundingRule> findActiveRoundingRules(long mandiId) {
        return roundings.findByMandiIdAndIsActiveTrueOrderByIdAsc(mandiId);
    }

    @Override
    public List<StandardCropDefault> findActiveCropDefaults(long mandiId) {
        return cropDefaults.findByMandiIdAndIsActiveTrueOrderByIdAsc(mandiId);
    }

    @Override
    public Optional<Mandi> findByPublicId(UUID publicId) {
        return mandis.findByPublicId(publicId);
    }

    @Override
    public List<Mandi> findAllById(Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : mandis.findByIdIn(ids);
    }

    @Override
    public List<StandardChargeRule> findChargeRulesChangedAfter(long mandiId, int version) {
        return charges.findByMandiIdAndChangedInVersionGreaterThanOrderBySortOrderAscIdAsc(mandiId, version);
    }

    @Override
    public List<StandardWeightDeductionRule> findWeightDeductionRulesChangedAfter(long mandiId, int version) {
        return weightDeductions.findByMandiIdAndChangedInVersionGreaterThanOrderByIdAsc(mandiId, version);
    }

    @Override
    public List<StandardRoundingRule> findRoundingRulesChangedAfter(long mandiId, int version) {
        return roundings.findByMandiIdAndChangedInVersionGreaterThanOrderByIdAsc(mandiId, version);
    }

    @Override
    public List<StandardCropDefault> findCropDefaultsChangedAfter(long mandiId, int version) {
        return cropDefaults.findByMandiIdAndChangedInVersionGreaterThanOrderByIdAsc(mandiId, version);
    }
}
