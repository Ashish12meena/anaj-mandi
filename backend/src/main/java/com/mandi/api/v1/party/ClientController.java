package com.mandi.api.v1.party;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.party.mapper.PartyApiMapper;
import com.mandi.domain.enums.PartyType;

import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Clients and mills of the active firm (PRD 7.2, 7.5). Balance: what the client owes the firm;
 * negative = advance from the client (PRD 14.6).
 */
@RestController
@RequestMapping(ClientController.PATH)
@Tag(name = "Clients")
public class ClientController extends PartyEndpoints {

    static final String PATH = "/api/v1/clients";

    public ClientController(PartyUseCases useCases, SessionAuth session, PartyApiMapper mapper) {
        super(PartyType.CLIENT, PATH, useCases, session, mapper);
    }
}
