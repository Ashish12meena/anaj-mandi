package com.mandi.api.v1.expense.mapper;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.expense.dto.request.CancelExpenseRequest;
import com.mandi.api.v1.expense.dto.request.PayExpenseRequest;
import com.mandi.api.v1.expense.dto.request.RecordExpenseRequest;
import com.mandi.api.v1.expense.dto.response.ExpenseCategoriesResponse;
import com.mandi.api.v1.expense.dto.response.ExpenseListResponse;
import com.mandi.api.v1.expense.dto.response.ExpenseResponse;
import com.mandi.application.port.in.dto.CancelExpenseCommand;
import com.mandi.application.port.in.dto.ExpenseCategoriesResult;
import com.mandi.application.port.in.dto.ExpenseListResult;
import com.mandi.application.port.in.dto.ExpenseResult;
import com.mandi.application.port.in.dto.PayExpenseCommand;
import com.mandi.application.port.in.dto.RecordExpenseCommand;

@Component
public class ExpenseApiMapper {

    public RecordExpenseCommand toCommand(RecordExpenseRequest r, long actorUserId, Long firmId) {
        return new RecordExpenseCommand(firmId, actorUserId, r.expenseDate(), r.categoryId(), r.amount(), r.payeeName(),
                r.paidNow(), r.moneyAccountId(), r.mode(), r.reference(), r.purchaseId(), r.saleId(), r.godownId(),
                r.description());
    }

    public PayExpenseCommand toCommand(PayExpenseRequest r, long actorUserId, Long firmId, UUID id) {
        return new PayExpenseCommand(firmId, actorUserId, id, r.paymentDate(), r.moneyAccountId(), r.mode(), r.reference());
    }

    public CancelExpenseCommand toCommand(CancelExpenseRequest r, long actorUserId, Long firmId, UUID id) {
        return new CancelExpenseCommand(firmId, actorUserId, id, r.reason());
    }

    public ExpenseListResponse toResponse(ExpenseListResult r) {
        return new ExpenseListResponse(r.role(), r.items().stream().map(this::toResponse).toList(), r.total(), r.page(),
                r.size(), text(r.totalAmount()), text(r.unpaidAmount()), r.unpaidCount());
    }

    public ExpenseResponse toResponse(ExpenseResult e) {
        ExpenseResult.Payment p = e.payment();
        return new ExpenseResponse(e.id(), e.voucherNo(), e.expenseDate(),
                new ExpenseResponse.Category(e.category().id(), e.category().nameEn(), e.category().nameHi(),
                        e.category().systemKey()),
                text(e.amount()), e.payeeName(), e.description(), e.paymentStatus(),
                p == null ? null : new ExpenseResponse.Payment(p.id(), p.voucherNo(), p.paymentDate(),
                        p.account() == null ? null : new ExpenseResponse.Account(p.account().id(), p.account().name(),
                                p.account().type()),
                        p.mode(), p.reference()),
                bill(e.purchase()), bill(e.sale()),
                e.godown() == null ? null : new ExpenseResponse.Godown(e.godown().id(), e.godown().name()),
                e.fromBill(), e.status(), e.createdAt(), e.cancelledAt(), e.cancelReason());
    }

    public ExpenseCategoriesResponse toResponse(ExpenseCategoriesResult r) {
        return new ExpenseCategoriesResponse(r.categories().stream().map(c -> new ExpenseCategoriesResponse.Category(c.id(),
                c.nameEn(), c.nameHi(), c.systemKey(), c.isActive())).toList());
    }

    private static ExpenseResponse.Bill bill(ExpenseResult.Bill b) {
        return b == null ? null : new ExpenseResponse.Bill(b.id(), b.number());
    }

    private static String text(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}
