package com.mandi.application.port.in.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.RecordStatus;

/**
 * A cash or bank book (PRD 17.2): what the account held before {@code from}, every money in and out
 * in the period, oldest first, with the balance after each, and what it held at the end.
 */
public record MoneyAccountBookResult(MoneyAccountResult account, LocalDate from, LocalDate to, BigDecimal openingBalance,
                                     BigDecimal closingBalance, List<Entry> entries) {

    /**
     * @param source       what posted it: PAYMENT (payments, receipts, owner money, transfers, expenses paid later),
     *                     EXPENSE (an expense paid when it was entered) or OPENING_BALANCE_ENTRY
     * @param paymentKind  for a PAYMENT, which kind; otherwise null
     * @param reversal     true for the line a cancellation posted (on the original's date, the other way)
     * @param voucherNo    the voucher (or the expense's number); null for an opening balance
     * @param detail       a note, payee or description to show; may be null
     * @param party        the farmer or client, for their payments and receipts
     * @param otherAccount for a transfer, the account on the other side
     * @param recordId     the payment, expense or opening balance entry
     * @param recordStatus whether that record is still active
     * @param change       + money in, - money out
     * @param balance      the account's balance after this line
     */
    public record Entry(LocalDate date, JournalSourceType source, PaymentKind paymentKind, boolean reversal,
                        String voucherNo, String detail, Party party, FarmerPaymentResult.Account otherAccount,
                        UUID recordId, RecordStatus recordStatus, BigDecimal change, BigDecimal balance) {
    }

    public record Party(UUID id, String name, PartyType type) {
    }
}
