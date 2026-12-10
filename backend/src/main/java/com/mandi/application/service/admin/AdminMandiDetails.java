package com.mandi.application.service.admin;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.mandi.application.port.in.dto.AdminMandiDetailResult;
import com.mandi.application.port.in.dto.AdminMandiDetailResult.BagWeight;
import com.mandi.application.port.in.dto.AdminMandiDetailResult.Charge;
import com.mandi.application.port.in.dto.AdminMandiDetailResult.CropRef;
import com.mandi.application.port.in.dto.AdminMandiDetailResult.Rounding;
import com.mandi.application.port.in.dto.AdminMandiDetailResult.WeightRule;
import com.mandi.application.port.out.AdminMandiRepositoryPort;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.MandiRepositoryPort;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.entity.masters.StandardChargeRule;
import com.mandi.domain.entity.masters.StandardCropDefault;
import com.mandi.domain.entity.masters.StandardRoundingRule;
import com.mandi.domain.entity.masters.StandardWeightDeductionRule;

/** A supported mandi with its current standard settings, as the admin screens show it. Call inside a transaction. */
@Component
class AdminMandiDetails {

    private final AdminMandiRepositoryPort mandis;
    private final MandiRepositoryPort standard;
    private final CropRepositoryPort crops;

    AdminMandiDetails(AdminMandiRepositoryPort mandis, MandiRepositoryPort standard, CropRepositoryPort crops) {
        this.mandis = mandis;
        this.standard = standard;
        this.crops = crops;
    }

    AdminMandiDetailResult of(Mandi mandi) {
        long id = mandi.getId();
        List<StandardChargeRule> charges = standard.findActiveChargeRules(id).stream()
                .sorted(Comparator.comparing((StandardChargeRule c) -> c.getAppliesTo().ordinal())
                        .thenComparing(c -> c.getSortOrder() == null ? 0 : c.getSortOrder())
                        .thenComparing(StandardChargeRule::getId))
                .toList();
        List<StandardWeightDeductionRule> weights = standard.findActiveWeightDeductionRules(id);
        List<StandardRoundingRule> roundings = standard.findActiveRoundingRules(id);
        List<StandardCropDefault> bags = standard.findActiveCropDefaults(id);

        Set<Long> cropIds = new HashSet<>();
        charges.forEach(c -> cropIds.add(c.getCropId()));
        weights.forEach(w -> cropIds.add(w.getCropId()));
        bags.forEach(b -> cropIds.add(b.getCropId()));
        cropIds.remove(null);
        Map<Long, CropRef> cropRefs = crops.findAllById(cropIds).stream()
                .collect(Collectors.toMap(Crop::getId, c -> new CropRef(c.getPublicId(), c.getNameEn(), c.getNameHi())));
        Function<Long, CropRef> crop = cropId -> cropId == null ? null : cropRefs.get(cropId);

        return new AdminMandiDetailResult(
                mandis.findView(mandi.getPublicId()).map(AdminMandiService::toResult)
                        .orElseThrow(() -> ApiException.of(MandiErrorCode.MANDI_NOT_FOUND)),
                mandi.getAmountWeightBasis(), mandi.getPartBagMode(), mandi.getPartBagMinKg(),
                charges.stream().map(c -> new Charge(c.getPublicId(), c.getAppliesTo(), crop.apply(c.getCropId()), c.getNameEn(),
                        c.getNameHi(), c.getDescription(), c.getBasis(), c.getRate(), c.getTreatment(), c.getExpenseCategoryKey(),
                        c.isAutoApply(), c.getSortOrder() == null ? 0 : c.getSortOrder())).toList(),
                weights.stream().map(w -> new WeightRule(w.getPublicId(), crop.apply(w.getCropId()), w.getBasis(), w.getValue())).toList(),
                roundings.stream().map(r -> new Rounding(r.getPublicId(), r.getTarget(), r.getPrecision(), r.getMode())).toList(),
                bags.stream().map(b -> new BagWeight(b.getPublicId(), crop.apply(b.getCropId()), b.getBagWeightKg())).toList());
    }
}
