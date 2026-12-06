package com.mandi.application.service.masters;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.ListSupportedMandisUseCase;
import com.mandi.application.port.in.dto.SupportedMandiResult;
import com.mandi.application.port.out.MandiRepositoryPort;

@Service
class MandiQueryService implements ListSupportedMandisUseCase {

    private final MandiRepositoryPort mandis;

    MandiQueryService(MandiRepositoryPort mandis) {
        this.mandis = mandis;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupportedMandiResult> list() {
        return mandis.findActive().stream()
                .map(m -> new SupportedMandiResult(m.getPublicId(), m.getNameEn(), m.getNameHi(), m.getDistrict(),
                        m.getState(), m.isAppDefault()))
                .toList();
    }
}
