package com.mandi.api.v1.opening;

import java.net.URI;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.opening.dto.request.AddOpeningBalanceRequest;
import com.mandi.api.v1.opening.dto.request.CancelOpeningBalanceRequest;
import com.mandi.api.v1.opening.dto.response.OpeningBalanceResponse;
import com.mandi.api.v1.opening.dto.response.OpeningBalancesResponse;
import com.mandi.api.v1.opening.mapper.OpeningBalanceApiMapper;
import com.mandi.application.port.in.AddOpeningBalanceUseCase;
import com.mandi.application.port.in.CancelOpeningBalanceUseCase;
import com.mandi.application.port.in.GetOpeningBalancesUseCase;
import com.mandi.application.port.in.dto.OpeningBalanceResult;
import com.mandi.application.port.in.dto.OpeningBalancesQuery;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Opening balances of the active firm (PRD 16). Any member reads; owners add and cancel. */
@RestController
@RequestMapping(OpeningBalanceController.PATH)
@Tag(name = "Opening balances")
public class OpeningBalanceController {

    static final String PATH = "/api/v1/opening-balances";

    private final GetOpeningBalancesUseCase get;
    private final AddOpeningBalanceUseCase add;
    private final CancelOpeningBalanceUseCase cancel;
    private final SessionAuth session;
    private final OpeningBalanceApiMapper mapper;

    public OpeningBalanceController(GetOpeningBalancesUseCase get, AddOpeningBalanceUseCase add,
                                    CancelOpeningBalanceUseCase cancel, SessionAuth session, OpeningBalanceApiMapper mapper) {
        this.get = get;
        this.add = add;
        this.cancel = cancel;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "Every opening balance (active and cancelled), whether they can still change, and expense categories")
    public ResponseEntity<ApiEnvelope<OpeningBalancesResponse>> get(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(get.get(new OpeningBalancesQuery(userId, session.activeFirmId(http)))));
    }

    @PostMapping
    @Operation(summary = "Enter an opening balance on the go-live date and post it (owner only)")
    public ResponseEntity<ApiEnvelope<OpeningBalanceResponse>> add(@Valid @RequestBody AddOpeningBalanceRequest request,
                                                                   HttpServletRequest http) {
        long userId = session.requireUserId();
        OpeningBalanceResult added = add.add(mapper.toCommand(request, userId, session.activeFirmId(http)));
        return Responses.created(URI.create(PATH + "/" + added.id()), mapper.toResponse(added));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel a wrong opening balance with a reason: its postings are reversed (owner only)")
    public ResponseEntity<ApiEnvelope<OpeningBalanceResponse>> cancel(@PathVariable UUID id,
                                                                      @Valid @RequestBody CancelOpeningBalanceRequest request,
                                                                      HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(cancel.cancel(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }
}
