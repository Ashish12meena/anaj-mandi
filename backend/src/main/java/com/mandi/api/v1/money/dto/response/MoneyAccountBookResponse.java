package com.mandi.api.v1.money.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.api.v1.payment.dto.response.FarmerPaymentResponse;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.RecordStatus;

/**
 * A cash or bank book for a period, oldest first. {@code change}: + money in, - money out;
 * {@code balance}: the account's balance after the line. {@code account.balance} is the balance today.
 */
public record MoneyAccountBookResponse(MoneyAccountResponse account, LocalDate from, LocalDate to, String openingBalance,
                                       String closingBalance, List<Entry> entries) {

    public record Entry(LocalDate date, JournalSourceType source, PaymentKind paymentKind, boolean reversal,
                        String voucherNo, String detail, Party party, FarmerPaymentResponse.Account otherAccount,
                        UUID recordId, RecordStatus recordStatus, String change, String balance) {
    }

    public record Party(UUID id, String name, PartyType type) {
    }
}
