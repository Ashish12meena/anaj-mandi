package com.mandi.application.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.entity.masters.StandardChargeRule;
import com.mandi.domain.entity.masters.StandardCropDefault;
import com.mandi.domain.entity.masters.StandardRoundingRule;
import com.mandi.domain.entity.masters.StandardWeightDeductionRule;

/** Supported mandis and their standard settings (db/migration/V1_03__masters.sql). Read-only for firms. */
public interface MandiRepositoryPort {

    /** Mandis a firm may choose, by English name. */
    List<Mandi> findActive();

    Optional<Mandi> findActiveByPublicId(UUID publicId);

    Optional<Mandi> findAppDefault();

    List<StandardChargeRule> findActiveChargeRules(long mandiId);

    List<StandardWeightDeductionRule> findActiveWeightDeductionRules(long mandiId);

    List<StandardRoundingRule> findActiveRoundingRules(long mandiId);

    List<StandardCropDefault> findActiveCropDefaults(long mandiId);

    /** Any mandi, active or not: a firm keeps using a mandi the administrator has deactivated. */
    Optional<Mandi> findByPublicId(UUID publicId);

    List<Mandi> findAllById(Collection<Long> ids);

    /**
     * Standard rules changed in a version after {@code version}, deactivated ones included
     * (a deactivated standard rule ends the firm's copy when the update is applied).
     */
    List<StandardChargeRule> findChargeRulesChangedAfter(long mandiId, int version);

    List<StandardWeightDeductionRule> findWeightDeductionRulesChangedAfter(long mandiId, int version);

    List<StandardRoundingRule> findRoundingRulesChangedAfter(long mandiId, int version);

    List<StandardCropDefault> findCropDefaultsChangedAfter(long mandiId, int version);
}
