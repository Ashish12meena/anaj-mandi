package com.mandi.api.v1.money.mapper;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.money.dto.request.CancelMoneyTransferRequest;
import com.mandi.api.v1.money.dto.request.CancelOwnerMoneyRequest;
import com.mandi.api.v1.money.dto.request.RecordMoneyTransferRequest;
import com.mandi.api.v1.money.dto.request.RecordOwnerMoneyRequest;
import com.mandi.api.v1.money.dto.response.MoneyTransferResponse;
import com.mandi.api.v1.money.dto.response.OwnerMoneyResponse;
import com.mandi.api.v1.payment.dto.response.FarmerPaymentResponse;
import com.mandi.application.port.in.dto.CancelMoneyTransferCommand;
import com.mandi.application.port.in.dto.CancelOwnerMoneyCommand;
import com.mandi.application.port.in.dto.FarmerPaymentResult;
import com.mandi.application.port.in.dto.MoneyTransferResult;
import com.mandi.application.port.in.dto.OwnerMoneyResult;
import com.mandi.application.port.in.dto.RecordMoneyTransferCommand;
import com.mandi.application.port.in.dto.RecordOwnerMoneyCommand;

/** Owner money and transfers between cash and bank: wire ↔ command / result. */
@Component
public class MoneyMovementApiMapper {

    public RecordOwnerMoneyCommand toCommand(RecordOwnerMoneyRequest r, long actorUserId, Long firmId) {
        return new RecordOwnerMoneyCommand(firmId, actorUserId, r.kind(), r.entryDate(), r.amount(), r.moneyAccountId(),
                r.mode(), r.reference(), r.notes());
    }

    public CancelOwnerMoneyCommand toCommand(CancelOwnerMoneyRequest r, long actorUserId, Long firmId, UUID entryId) {
        return new CancelOwnerMoneyCommand(firmId, actorUserId, entryId, r.reason());
    }

    public RecordMoneyTransferCommand toCommand(RecordMoneyTransferRequest r, long actorUserId, Long firmId) {
        return new RecordMoneyTransferCommand(firmId, actorUserId, r.transferDate(), r.fromAccountId(), r.toAccountId(),
                r.amount(), r.mode(), r.reference(), r.notes());
    }

    public CancelMoneyTransferCommand toCommand(CancelMoneyTransferRequest r, long actorUserId, Long firmId, UUID transferId) {
        return new CancelMoneyTransferCommand(firmId, actorUserId, transferId, r.reason());
    }

    public OwnerMoneyResponse toResponse(OwnerMoneyResult o) {
        return new OwnerMoneyResponse(o.id(), o.voucherNo(), o.kind(), o.entryDate(), account(o.account()),
                o.amount().toPlainString(), o.mode(), o.reference(), o.notes(), o.status(), o.createdAt(), o.cancelledAt(),
                o.cancelReason());
    }

    public MoneyTransferResponse toResponse(MoneyTransferResult t) {
        return new MoneyTransferResponse(t.id(), t.voucherNo(), t.transferDate(), account(t.from()), account(t.to()),
                t.amount().toPlainString(), t.mode(), t.reference(), t.notes(), t.status(), t.createdAt(), t.cancelledAt(),
                t.cancelReason());
    }

    static FarmerPaymentResponse.Account account(FarmerPaymentResult.Account a) {
        return a == null ? null : new FarmerPaymentResponse.Account(a.id(), a.name(), a.type());
    }
}
