package com.mandi.api.v1.payment.mapper;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.payment.dto.request.CancelFarmerPaymentRequest;
import com.mandi.api.v1.payment.dto.request.RecordFarmerPaymentRequest;
import com.mandi.api.v1.payment.dto.response.FarmerOpenBillsResponse;
import com.mandi.api.v1.payment.dto.response.FarmerPaymentListResponse;
import com.mandi.api.v1.payment.dto.response.FarmerPaymentResponse;
import com.mandi.api.v1.payment.dto.response.FarmerStatementResponse;
import com.mandi.application.port.in.dto.CancelFarmerPaymentCommand;
import com.mandi.application.port.in.dto.FarmerOpenBillsResult;
import com.mandi.application.port.in.dto.FarmerPaymentListResult;
import com.mandi.application.port.in.dto.FarmerPaymentResult;
import com.mandi.application.port.in.dto.FarmerStatementResult;
import com.mandi.application.port.in.dto.RecordFarmerPaymentCommand;

@Component
public class FarmerPaymentApiMapper {

    public RecordFarmerPaymentCommand toCommand(RecordFarmerPaymentRequest r, long actorUserId, Long firmId) {
        return new RecordFarmerPaymentCommand(firmId, actorUserId, r.farmerId(), r.paymentDate(), r.amount(),
                r.moneyAccountId(), r.mode(), r.reference(), r.notes(),
                r.allocations() == null ? null : r.allocations().stream()
                        .map(a -> a == null ? null : new RecordFarmerPaymentCommand.Allocation(a.billId(), a.amount()))
                        .toList());
    }

    public CancelFarmerPaymentCommand toCommand(CancelFarmerPaymentRequest r, long actorUserId, Long firmId, UUID paymentId) {
        return new CancelFarmerPaymentCommand(firmId, actorUserId, paymentId, r.reason());
    }

    public FarmerPaymentResponse toResponse(FarmerPaymentResult p) {
        return new FarmerPaymentResponse(p.id(), p.voucherNo(), p.paymentDate(), party(p.farmer()), text(p.amount()),
                p.account() == null ? null : new FarmerPaymentResponse.Account(p.account().id(), p.account().name(),
                        p.account().type()),
                p.mode(), p.reference(), p.notes(), p.status(), text(p.applied()), text(p.advance()),
                p.allocations().stream().map(a -> new FarmerPaymentResponse.Allocation(a.billId(), a.billKind(),
                        a.billRef(), a.billDate(), text(a.amount()), a.status())).toList(),
                p.createdAt(), p.cancelledAt(), p.cancelReason());
    }

    public FarmerPaymentListResponse toResponse(FarmerPaymentListResult r) {
        return new FarmerPaymentListResponse(r.items().stream().map(this::toResponse).toList(), r.total(),
                r.page(), r.size(), text(r.totalAmount()));
    }

    public FarmerOpenBillsResponse toResponse(FarmerOpenBillsResult r) {
        return new FarmerOpenBillsResponse(r.bills().stream().map(b -> new FarmerOpenBillsResponse.Bill(b.id(), b.kind(),
                b.ref(), b.lotRef(), b.date(), text(b.amount()), text(b.paid()), text(b.outstanding()), party(b.farmer()))).toList());
    }

    public FarmerStatementResponse toResponse(FarmerStatementResult r) {
        return new FarmerStatementResponse(r.farmerId(), text(r.balance()), r.entries().stream()
                .map(e -> new FarmerStatementResponse.Entry(e.date(), e.source(), e.cancelled(), e.ref(), e.lotRef(), e.sourceId(),
                        text(e.change()))).toList());
    }

    private static FarmerPaymentResponse.Party party(FarmerPaymentResult.Farmer f) {
        return f == null ? null : new FarmerPaymentResponse.Party(f.id(), f.name(), f.village());
    }

    private static String text(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}
