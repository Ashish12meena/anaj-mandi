package com.mandi.api.v1.payment.mapper;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.payment.dto.request.ApproveDeductionRequest;
import com.mandi.api.v1.payment.dto.request.CancelDeductionRequest;
import com.mandi.api.v1.payment.dto.request.RejectDeductionRequest;
import com.mandi.api.v1.payment.dto.request.RequestDeductionRequest;
import com.mandi.api.v1.payment.dto.response.DeductionListResponse;
import com.mandi.api.v1.payment.dto.response.DeductionResponse;
import com.mandi.api.v1.payment.dto.response.FarmerPaymentResponse;
import com.mandi.application.port.in.dto.ApproveDeductionCommand;
import com.mandi.application.port.in.dto.CancelDeductionCommand;
import com.mandi.application.port.in.dto.DeductionListResult;
import com.mandi.application.port.in.dto.DeductionResult;
import com.mandi.application.port.in.dto.RejectDeductionCommand;
import com.mandi.application.port.in.dto.RequestDeductionCommand;

@Component
public class DeductionApiMapper {

    public RequestDeductionCommand toCommand(RequestDeductionRequest r, long actorUserId, Long firmId) {
        return new RequestDeductionCommand(firmId, actorUserId, r.farmerId(), r.requestDate(), r.amount(), r.reason(),
                r.purchaseId());
    }

    public ApproveDeductionCommand toCommand(ApproveDeductionRequest r, long actorUserId, Long firmId, UUID id) {
        return new ApproveDeductionCommand(firmId, actorUserId, id, r == null ? null : r.effectiveDate(),
                r == null ? null : r.note());
    }

    public RejectDeductionCommand toCommand(RejectDeductionRequest r, long actorUserId, Long firmId, UUID id) {
        return new RejectDeductionCommand(firmId, actorUserId, id, r == null ? null : r.note());
    }

    public CancelDeductionCommand toCommand(CancelDeductionRequest r, long actorUserId, Long firmId, UUID id) {
        return new CancelDeductionCommand(firmId, actorUserId, id, r.reason());
    }

    public DeductionListResponse toResponse(DeductionListResult r) {
        return new DeductionListResponse(r.role(), r.items().stream().map(this::toResponse).toList(), r.total(), r.page(),
                r.size(), r.pendingCount(), r.pendingAmount().toPlainString());
    }

    public DeductionResponse toResponse(DeductionResult d) {
        return new DeductionResponse(d.id(), d.requestDate(),
                d.farmer() == null ? null
                        : new FarmerPaymentResponse.Party(d.farmer().id(), d.farmer().name(), d.farmer().village()),
                d.purchase() == null ? null : new DeductionResponse.Bill(d.purchase().id(), d.purchase().number()),
                d.amount().toPlainString(), d.reason(), d.status(), d.requestedBy(), d.requestedAt(), d.decidedBy(),
                d.decidedAt(), d.decisionNote(), d.effectiveDate(), d.cancelledBy(), d.cancelledAt(), d.cancelReason());
    }
}
