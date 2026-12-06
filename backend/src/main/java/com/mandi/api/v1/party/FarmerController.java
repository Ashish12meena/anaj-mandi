package com.mandi.api.v1.party;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.party.mapper.PartyApiMapper;
import com.mandi.domain.enums.PartyType;

import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Farmers of the active firm (PRD 7.1, 7.5). Balance: what the firm owes the farmer; negative =
 * advance with the farmer (PRD 12.1).
 */
@RestController
@RequestMapping(FarmerController.PATH)
@Tag(name = "Farmers")
public class FarmerController extends PartyEndpoints {

    static final String PATH = "/api/v1/farmers";

    public FarmerController(PartyUseCases useCases, SessionAuth session, PartyApiMapper mapper) {
        super(PartyType.FARMER, PATH, useCases, session, mapper);
    }
}
