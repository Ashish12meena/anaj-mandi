package com.mandi.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.entity.masters.StandardChargeRule;
import com.mandi.domain.entity.masters.StandardCropDefault;
import com.mandi.domain.entity.masters.StandardRoundingRule;
import com.mandi.domain.entity.masters.StandardWeightDeductionRule;

/** Supported mandis and their standard settings (sql/v1/03_masters.sql). Read-only for firms. */
public interface MandiRepositoryPort {

    /** Mandis a firm may choose, by English name. */
    List<Mandi> findActive();

    Optional<Mandi> findActiveByPublicId(UUID publicId);

    Optional<Mandi> findAppDefault();

    List<StandardChargeRule> findActiveChargeRules(long mandiId);

    List<StandardWeightDeductionRule> findActiveWeightDeductionRules(long mandiId);

    List<StandardRoundingRule> findActiveRoundingRules(long mandiId);

    List<StandardCropDefault> findActiveCropDefaults(long mandiId);
}
