package com.mandi.api.v1.money.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.mandi.api.v1.payment.dto.response.FarmerPaymentResponse;
import com.mandi.domain.enums.PaymentMode;
import com.mandi.domain.enums.RecordStatus;

public record MoneyTransferResponse(UUID id, String voucherNo, LocalDate transferDate, FarmerPaymentResponse.Account from,
                                    FarmerPaymentResponse.Account to, String amount, PaymentMode mode, String reference,
                                    String notes, RecordStatus status, Instant createdAt, Instant cancelledAt,
                                    String cancelReason) {
}
