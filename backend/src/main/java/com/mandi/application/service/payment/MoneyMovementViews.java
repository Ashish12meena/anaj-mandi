package com.mandi.application.service.payment;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.mandi.application.port.in.dto.FarmerPaymentResult;
import com.mandi.application.port.in.dto.MoneyTransferResult;
import com.mandi.application.port.in.dto.OwnerMoneyResult;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.money.Payment;

/** Builds the results for owner money and transfers: the payment row with its account names. */
@Component
class MoneyMovementViews {

    private final LedgerRepositoryPort ledger;

    MoneyMovementViews(LedgerRepositoryPort ledger) {
        this.ledger = ledger;
    }

    OwnerMoneyResult owner(long firmId, Payment p) {
        Map<Long, MoneyAccount> accounts = accounts(firmId);
        return new OwnerMoneyResult(p.getPublicId(), p.getVoucherNo(), p.getKind(), p.getPaymentDate(),
                account(accounts.get(p.getMoneyAccountId())), p.getAmount(), p.getMode(), p.getReference(), p.getNotes(),
                p.getStatus(), p.getCreatedAt(), p.getCancelledAt(), p.getCancelReason());
    }

    MoneyTransferResult transfer(long firmId, Payment p) {
        Map<Long, MoneyAccount> accounts = accounts(firmId);
        return new MoneyTransferResult(p.getPublicId(), p.getVoucherNo(), p.getPaymentDate(),
                account(accounts.get(p.getMoneyAccountId())), account(accounts.get(p.getToMoneyAccountId())), p.getAmount(),
                p.getMode(), p.getReference(), p.getNotes(), p.getStatus(), p.getCreatedAt(), p.getCancelledAt(),
                p.getCancelReason());
    }

    private Map<Long, MoneyAccount> accounts(long firmId) {
        return ledger.findMoneyAccounts(firmId).stream().collect(Collectors.toMap(MoneyAccount::getId, Function.identity()));
    }

    private static FarmerPaymentResult.Account account(MoneyAccount a) {
        return a == null ? null : new FarmerPaymentResult.Account(a.getPublicId(), a.getName(), a.getType());
    }
}
