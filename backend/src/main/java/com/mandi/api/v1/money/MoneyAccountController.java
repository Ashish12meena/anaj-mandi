package com.mandi.api.v1.money;

import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mandi.api.support.response.Responses;
import com.mandi.api.support.session.SessionAuth;
import com.mandi.api.v1.money.dto.request.AddMoneyAccountRequest;
import com.mandi.api.v1.money.dto.response.MoneyAccountBookResponse;
import com.mandi.api.v1.money.dto.response.MoneyAccountListResponse;
import com.mandi.api.v1.money.dto.response.MoneyAccountResponse;
import com.mandi.api.v1.money.mapper.MoneyAccountApiMapper;
import com.mandi.application.port.in.AddMoneyAccountUseCase;
import com.mandi.application.port.in.GetMoneyAccountBookUseCase;
import com.mandi.application.port.in.ListMoneyAccountsUseCase;
import com.mandi.application.port.in.dto.MoneyAccountBookQuery;
import com.mandi.application.port.in.dto.MoneyAccountResult;
import com.mandi.application.port.in.dto.MoneyAccountsQuery;
import com.mandi.common.response.ApiEnvelope;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Cash and bank accounts of the active firm (PRD 13.2, 17.2). Any member lists them, without balances; the rest needs permission. */
@RestController
@RequestMapping(MoneyAccountController.PATH)
@Tag(name = "Cash and bank accounts")
public class MoneyAccountController {

    static final String PATH = "/api/v1/money-accounts";

    private final ListMoneyAccountsUseCase list;
    private final AddMoneyAccountUseCase add;
    private final GetMoneyAccountBookUseCase book;
    private final SessionAuth session;
    private final MoneyAccountApiMapper mapper;

    public MoneyAccountController(ListMoneyAccountsUseCase list, AddMoneyAccountUseCase add, GetMoneyAccountBookUseCase book,
                                  SessionAuth session, MoneyAccountApiMapper mapper) {
        this.list = list;
        this.add = add;
        this.book = book;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping
    @Operation(summary = "Every cash and bank account, cash first")
    public ResponseEntity<ApiEnvelope<MoneyAccountListResponse>> list(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new MoneyAccountsQuery(userId, session.activeFirmId(http)))));
    }

    @PostMapping
    @Operation(summary = "Add a cash or bank account; names are unique in the firm")
    public ResponseEntity<ApiEnvelope<MoneyAccountResponse>> add(@Valid @RequestBody AddMoneyAccountRequest request,
                                                                 HttpServletRequest http) {
        long userId = session.requireUserId();
        MoneyAccountResult added = add.add(mapper.toCommand(request, userId, session.activeFirmId(http)));
        return Responses.created(URI.create(PATH + "/" + added.id()), mapper.toResponse(added));
    }

    @GetMapping("/{id}/book")
    @Operation(summary = "The account's book for a period: balance brought forward, every money in and out, closing balance")
    public ResponseEntity<ApiEnvelope<MoneyAccountBookResponse>> book(
            @PathVariable UUID id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(book.get(new MoneyAccountBookQuery(session.activeFirmId(http), userId, id, from, to))));
    }
}
