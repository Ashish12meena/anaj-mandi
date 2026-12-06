package com.mandi.api.v1.firm.mapper;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.firm.dto.request.UpdateFirmPreferencesRequest;
import com.mandi.api.v1.firm.dto.request.UpdateFirmProfileRequest;
import com.mandi.api.v1.firm.dto.response.FirmSettingsResponse;
import com.mandi.application.port.in.dto.FirmSettingsResult;
import com.mandi.application.port.in.dto.UpdateFirmPreferencesCommand;
import com.mandi.application.port.in.dto.UpdateFirmProfileCommand;

@Component
public class FirmSettingsApiMapper {

    public UpdateFirmProfileCommand toCommand(UpdateFirmProfileRequest request, long actorUserId, Long firmId) {
        return new UpdateFirmProfileCommand(actorUserId, firmId, request.name(), request.ownerName(),
                request.mobile(), request.email(), request.address(), request.city(), request.district(),
                request.state(), request.pincode(), request.businessInfo());
    }

    public UpdateFirmPreferencesCommand toCommand(UpdateFirmPreferencesRequest request, long actorUserId, Long firmId) {
        return new UpdateFirmPreferencesCommand(actorUserId, firmId, request.stockReceiptMode(),
                request.defaultBillLanguage(), request.defaultGodownId(), request.defaultMandiId());
    }

    public FirmSettingsResponse toResponse(FirmSettingsResult r) {
        return new FirmSettingsResponse(r.id(), r.name(), r.ownerName(), r.mobile(), r.email(), r.address(),
                r.city(), r.district(), r.state(), r.pincode(), r.businessInfo(), r.stockReceiptMode(),
                r.defaultBillLanguage(), r.goLiveDate(), r.fyStartMonth(), r.lockDate(), r.myRole(),
                r.godowns().stream().map(g -> new FirmSettingsResponse.Godown(g.id(), g.name(), g.isDefault())).toList(),
                r.mandis().stream().map(m -> new FirmSettingsResponse.FirmMandi(m.id(), m.nameEn(), m.nameHi(), m.isDefault())).toList(),
                r.financialYear(),
                r.numbering().stream().map(n -> new FirmSettingsResponse.Numbering(n.type(), n.prefix(), n.nextNumber(), n.next())).toList());
    }
}
