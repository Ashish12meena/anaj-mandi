package com.mandi.api.v1.party.mapper;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.party.dto.request.PartyRequest;
import com.mandi.api.v1.party.dto.response.PartyListResponse;
import com.mandi.api.v1.party.dto.response.PartyResponse;
import com.mandi.api.v1.party.dto.response.SameMobileResponse;
import com.mandi.application.port.in.dto.CreatePartyCommand;
import com.mandi.application.port.in.dto.PartyDetailsCommand;
import com.mandi.application.port.in.dto.PartyListResult;
import com.mandi.application.port.in.dto.PartyResult;
import com.mandi.application.port.in.dto.SameMobileResult;
import com.mandi.application.port.in.dto.UpdatePartyCommand;
import com.mandi.domain.enums.PartyType;

@Component
public class PartyApiMapper {

    public CreatePartyCommand toCreate(PartyRequest request, long actorUserId, Long firmId, PartyType type) {
        return new CreatePartyCommand(actorUserId, firmId, type, details(request));
    }

    public UpdatePartyCommand toUpdate(PartyRequest request, long actorUserId, Long firmId, PartyType type, UUID partyId) {
        return new UpdatePartyCommand(actorUserId, firmId, type, partyId, details(request));
    }

    public PartyListResponse toResponse(PartyListResult result) {
        return new PartyListResponse(result.parties().stream().map(this::toResponse).toList());
    }

    public PartyResponse toResponse(PartyResult p) {
        return new PartyResponse(p.id(), p.type().name(), p.name(), p.mobile(), p.email(), p.villageCity(), p.address(),
                p.district(), p.state(), p.notes(), p.isActive(),
                p.balance() == null ? null : p.balance().toPlainString(), p.lastActivityOn(), p.createdAt());
    }

    public SameMobileResponse toResponse(SameMobileResult result) {
        return new SameMobileResponse(result.parties().stream()
                .map(m -> new SameMobileResponse.Match(m.id(), m.type().name(), m.name(), m.villageCity(), m.isActive()))
                .toList());
    }

    private static PartyDetailsCommand details(PartyRequest r) {
        return new PartyDetailsCommand(r.name(), r.mobile(), r.email(), r.villageCity(), r.address(), r.district(),
                r.state(), r.notes());
    }
}
