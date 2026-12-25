package com.mandi.api.v1.payment.mapper;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.payment.dto.request.CancelClientReceiptRequest;
import com.mandi.api.v1.payment.dto.request.RecordClientReceiptRequest;
import com.mandi.api.v1.payment.dto.response.ClientOpenBillsResponse;
import com.mandi.api.v1.payment.dto.response.ClientReceiptListResponse;
import com.mandi.api.v1.payment.dto.response.ClientReceiptResponse;
import com.mandi.api.v1.payment.dto.response.ClientStatementResponse;
import com.mandi.api.v1.payment.dto.response.FarmerPaymentResponse;
import com.mandi.api.v1.payment.dto.response.FarmerStatementResponse;
import com.mandi.application.port.in.dto.CancelClientReceiptCommand;
import com.mandi.application.port.in.dto.ClientOpenBillsResult;
import com.mandi.application.port.in.dto.ClientReceiptListResult;
import com.mandi.application.port.in.dto.ClientReceiptResult;
import com.mandi.application.port.in.dto.ClientStatementResult;
import com.mandi.application.port.in.dto.RecordClientReceiptCommand;

@Component
public class ClientReceiptApiMapper {

    public RecordClientReceiptCommand toCommand(RecordClientReceiptRequest r, long actorUserId, Long firmId) {
        return new RecordClientReceiptCommand(firmId, actorUserId, r.clientId(), r.receiptDate(), r.amount(),
                r.moneyAccountId(), r.mode(), r.reference(), r.notes(),
                r.allocations() == null ? null : r.allocations().stream()
                        .map(a -> a == null ? null : new RecordClientReceiptCommand.Allocation(a.billId(), a.amount()))
                        .toList());
    }

    public CancelClientReceiptCommand toCommand(CancelClientReceiptRequest r, long actorUserId, Long firmId, UUID receiptId) {
        return new CancelClientReceiptCommand(firmId, actorUserId, receiptId, r.reason());
    }

    public ClientReceiptResponse toResponse(ClientReceiptResult p) {
        return new ClientReceiptResponse(p.id(), p.voucherNo(), p.receiptDate(), party(p.client()), text(p.amount()),
                p.account() == null ? null : new FarmerPaymentResponse.Account(p.account().id(), p.account().name(),
                        p.account().type()),
                p.mode(), p.reference(), p.notes(), p.status(), text(p.applied()), text(p.advance()),
                p.allocations().stream().map(a -> new FarmerPaymentResponse.Allocation(a.billId(), a.billKind(),
                        a.billRef(), a.billDate(), text(a.amount()), a.status())).toList(),
                p.createdAt(), p.cancelledAt(), p.cancelReason());
    }

    public ClientReceiptListResponse toResponse(ClientReceiptListResult r) {
        return new ClientReceiptListResponse(r.items().stream().map(this::toResponse).toList(), r.total(),
                r.page(), r.size(), text(r.totalAmount()));
    }

    public ClientOpenBillsResponse toResponse(ClientOpenBillsResult r) {
        return new ClientOpenBillsResponse(r.bills().stream().map(b -> new ClientOpenBillsResponse.Bill(b.id(), b.kind(),
                b.ref(), b.date(), text(b.amount()), text(b.paid()), text(b.outstanding()), party(b.client()))).toList());
    }

    public ClientStatementResponse toResponse(ClientStatementResult r) {
        return new ClientStatementResponse(r.clientId(), text(r.balance()), r.entries().stream()
                .map(e -> new FarmerStatementResponse.Entry(e.date(), e.source(), e.cancelled(), e.ref(), e.lotRef(), e.sourceId(),
                        text(e.change()))).toList());
    }

    private static FarmerPaymentResponse.Party party(ClientReceiptResult.Client c) {
        return c == null ? null : new FarmerPaymentResponse.Party(c.id(), c.name(), c.village());
    }

    private static String text(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}
