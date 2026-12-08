package com.mandi.api.v1.money.mapper;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.money.dto.request.AddMoneyAccountRequest;
import com.mandi.api.v1.money.dto.response.MoneyAccountListResponse;
import com.mandi.api.v1.money.dto.response.MoneyAccountResponse;
import com.mandi.application.port.in.dto.AddMoneyAccountCommand;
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
                m.balance().toPlainString());
    }
}
