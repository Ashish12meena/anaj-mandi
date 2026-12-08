package com.mandi.infrastructure.persistence;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import com.mandi.application.port.out.AdminMandiRepositoryPort;
import com.mandi.application.port.out.AdminMandiView;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.enums.ChargeAppliesTo;
import com.mandi.infrastructure.persistence.jpa.MandiCommandRepository;

@Component
class AdminMandiRepositoryAdapter implements AdminMandiRepositoryPort {

    private static final String NAME_INDEX = "mandis_name_uq";

    private final MandiCommandRepository mandis;

    AdminMandiRepositoryAdapter(MandiCommandRepository mandis) {
        this.mandis = mandis;
    }

    @Override
    public List<AdminMandiView> findAll() {
        return mandis.findAllViews(ChargeAppliesTo.PURCHASE, ChargeAppliesTo.SALE);
    }

    @Override
    public Optional<AdminMandiView> findView(UUID publicId) {
        return mandis.findView(Objects.requireNonNull(publicId, "publicId"), ChargeAppliesTo.PURCHASE, ChargeAppliesTo.SALE);
    }

    @Override
    public Optional<Mandi> find(UUID publicId) {
        return mandis.findByPublic(Objects.requireNonNull(publicId, "publicId"));
    }

    @Override
    public Optional<Mandi> findAppDefault() {
        return mandis.findAppDefault();
    }

    @Override
    public Mandi save(Mandi mandi) {
        try {
            return mandis.saveAndFlush(mandi);
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(NAME_INDEX)) {
                throw ApiException.of(MandiErrorCode.MANDI_NAME_TAKEN, e);
            }
            throw e;
        }
    }

    @Override
    public boolean nameTaken(String nameEn, String district, String state, Long exceptMandiId) {
        return mandis.nameTaken(nameEn, district == null ? "" : district, state == null ? "" : state, exceptMandiId);
    }
}
