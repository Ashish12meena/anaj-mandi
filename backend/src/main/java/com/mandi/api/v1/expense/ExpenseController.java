package com.mandi.api.v1.expense;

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
import com.mandi.api.v1.expense.dto.request.CancelExpenseRequest;
import com.mandi.api.v1.expense.dto.request.PayExpenseRequest;
import com.mandi.api.v1.expense.dto.request.RecordExpenseRequest;
import com.mandi.api.v1.expense.dto.response.ExpenseCategoriesResponse;
import com.mandi.api.v1.expense.dto.response.ExpenseListResponse;
import com.mandi.api.v1.expense.dto.response.ExpenseResponse;
import com.mandi.api.v1.expense.mapper.ExpenseApiMapper;
import com.mandi.application.port.in.CancelExpenseUseCase;
import com.mandi.application.port.in.ListExpenseCategoriesUseCase;
import com.mandi.application.port.in.ListExpensesUseCase;
import com.mandi.application.port.in.PayExpenseUseCase;
import com.mandi.application.port.in.RecordExpenseUseCase;
import com.mandi.application.port.in.dto.ExpenseCategoriesQuery;
import com.mandi.application.port.in.dto.ExpenseResult;
import com.mandi.application.port.in.dto.ExpensesQuery;
import com.mandi.common.response.ApiEnvelope;
import com.mandi.common.web.Idempotent;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Expenses of the active firm (PRD 15): the register, recording (paid now or unpaid), paying an
 * unpaid one later (any member), and cancelling. Also the firm's expense categories.
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Expenses")
public class ExpenseController {

    static final String PATH = "/api/v1/expenses";

    private final ListExpensesUseCase list;
    private final ListExpenseCategoriesUseCase categories;
    private final RecordExpenseUseCase record;
    private final PayExpenseUseCase pay;
    private final CancelExpenseUseCase cancel;
    private final SessionAuth session;
    private final ExpenseApiMapper mapper;

    public ExpenseController(ListExpensesUseCase list, ListExpenseCategoriesUseCase categories, RecordExpenseUseCase record,
                             PayExpenseUseCase pay, CancelExpenseUseCase cancel, SessionAuth session,
                             ExpenseApiMapper mapper) {
        this.list = list;
        this.categories = categories;
        this.record = record;
        this.pay = pay;
        this.cancel = cancel;
        this.session = session;
        this.mapper = mapper;
    }

    @GetMapping("/expenses")
    @Operation(summary = "One page of the expense register, newest first, filtered; export=true: every row that matches (at most 10,000), with totals")
    public ResponseEntity<ApiEnvelope<ExpenseListResponse>> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID categoryId, @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID accountId, @RequestParam(required = false) ExpensesQuery.State state,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
            @RequestParam(defaultValue = "false") boolean export,
            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(list.list(new ExpensesQuery(session.activeFirmId(http), userId, from, to,
                categoryId, q, accountId, state, page, size, export))));
    }

    @PostMapping("/expenses")
    @Idempotent
    @Operation(summary = "Record an expense, paid now or unpaid")
    public ResponseEntity<ApiEnvelope<ExpenseResponse>> record(@Valid @RequestBody RecordExpenseRequest request,
                                                               HttpServletRequest http) {
        long userId = session.requireUserId();
        ExpenseResult saved = record.record(mapper.toCommand(request, userId, session.activeFirmId(http)));
        return Responses.created(URI.create(PATH + "/" + saved.id()), mapper.toResponse(saved));
    }

    @PostMapping("/expenses/{id}/pay")
    @Idempotent
    @Operation(summary = "Record the payment of an unpaid expense, in full")
    public ResponseEntity<ApiEnvelope<ExpenseResponse>> pay(@PathVariable UUID id, @Valid @RequestBody PayExpenseRequest request,
                                                            HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(pay.pay(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @PostMapping("/expenses/{id}/cancel")
    @Idempotent
    @Operation(summary = "Cancel an expense and its payment with a reason")
    public ResponseEntity<ApiEnvelope<ExpenseResponse>> cancel(@PathVariable UUID id,
                                                               @Valid @RequestBody CancelExpenseRequest request,
                                                               HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(cancel.cancel(mapper.toCommand(request, userId, session.activeFirmId(http), id))));
    }

    @GetMapping("/expense-categories")
    @Operation(summary = "The firm's expense categories")
    public ResponseEntity<ApiEnvelope<ExpenseCategoriesResponse>> categories(HttpServletRequest http) {
        long userId = session.requireUserId();
        return Responses.ok(mapper.toResponse(categories.list(new ExpenseCategoriesQuery(session.activeFirmId(http), userId))));
    }
}
