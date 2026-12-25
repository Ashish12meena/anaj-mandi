package com.mandi.api.v1.money.mapper;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.money.dto.request.AddMoneyAccountRequest;
import com.mandi.api.v1.money.dto.response.MoneyAccountBookResponse;
import com.mandi.api.v1.money.dto.response.MoneyAccountListResponse;
import com.mandi.api.v1.money.dto.response.MoneyAccountResponse;
import com.mandi.application.port.in.dto.AddMoneyAccountCommand;
import com.mandi.application.port.in.dto.MoneyAccountBookResult;
import com.mandi.application.port.in.dto.MoneyAccountListResult;
import com.mandi.application.port.in.dto.MoneyAccountResult;

@Component
public class MoneyAccountApiMapper {

    public AddMoneyAccountCommand toCommand(AddMoneyAccountRequest r, long actorUserId, Long firmId) {
        return new AddMoneyAccountCommand(actorUserId, firmId, r.name(), r.type(), r.bankName(), r.accountNoLast4(), r.ifsc());
    }

    public MoneyAccountListResponse toResponse(MoneyAccountListResult result) {
        return new MoneyAccountListResponse(result.accounts().stream().map(this::toResponse).toList());
    }

    public MoneyAccountResponse toResponse(MoneyAccountResult m) {
        return new MoneyAccountResponse(m.id(), m.name(), m.type(), m.bankName(), m.accountNoLast4(), m.ifsc(), m.isActive(),
                m.balance() == null ? null : m.balance().toPlainString());
    }

    public MoneyAccountBookResponse toResponse(MoneyAccountBookResult b) {
        return new MoneyAccountBookResponse(toResponse(b.account()), b.from(), b.to(), b.openingBalance().toPlainString(),
                b.closingBalance().toPlainString(), b.entries().stream().map(e -> new MoneyAccountBookResponse.Entry(e.date(),
                        e.source(), e.paymentKind(), e.reversal(), e.voucherNo(), e.detail(),
                        e.party() == null ? null : new MoneyAccountBookResponse.Party(e.party().id(), e.party().name(), e.party().type()),
                        MoneyMovementApiMapper.account(e.otherAccount()), e.recordId(), e.recordStatus(),
                        e.change().toPlainString(), e.balance().toPlainString())).toList());
    }
}
