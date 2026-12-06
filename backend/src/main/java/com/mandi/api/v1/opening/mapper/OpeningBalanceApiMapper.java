package com.mandi.api.v1.opening.mapper;

import java.math.BigDecimal;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.opening.dto.request.AddOpeningBalanceRequest;
import com.mandi.api.v1.opening.dto.request.CancelOpeningBalanceRequest;
import com.mandi.api.v1.opening.dto.response.OpeningBalanceResponse;
import com.mandi.api.v1.opening.dto.response.OpeningBalancesResponse;
import com.mandi.application.port.in.dto.AddOpeningBalanceCommand;
import com.mandi.application.port.in.dto.CancelOpeningBalanceCommand;
import com.mandi.application.port.in.dto.OpeningBalanceResult;
import com.mandi.application.port.in.dto.OpeningBalancesResult;

@Component
public class OpeningBalanceApiMapper {

    public AddOpeningBalanceCommand toCommand(AddOpeningBalanceRequest r, long actorUserId, Long firmId) {
        return new AddOpeningBalanceCommand(actorUserId, firmId, r.type(), r.moneyAccountId(), r.partyId(), r.godownId(),
                r.cropId(), r.expenseCategoryId(), r.amount(), r.quantityKg(), r.bagCount(), r.costPerKg(),
                r.payeeName(), r.notes());
    }

    public CancelOpeningBalanceCommand toCommand(CancelOpeningBalanceRequest r, long actorUserId, Long firmId, UUID entryId) {
        return new CancelOpeningBalanceCommand(actorUserId, firmId, entryId, r.reason());
    }

    public OpeningBalancesResponse toResponse(OpeningBalancesResult r) {
        return new OpeningBalancesResponse(r.myRole(), r.goLiveDate(), r.lockDate(), r.open(),
                r.entries().stream().map(this::toResponse).toList(),
                r.expenseCategories().stream().map(c -> new OpeningBalancesResponse.CategoryOption(c.id(), c.nameEn(),
                        c.nameHi(), c.key(), c.isActive())).toList());
    }

    public OpeningBalanceResponse toResponse(OpeningBalanceResult e) {
        return new OpeningBalanceResponse(e.id(), e.type(), e.asOfDate(), text(e.amount()), e.status(),
                e.moneyAccountId() == null ? null : new OpeningBalanceResponse.Ref(e.moneyAccountId(), e.moneyAccountName()),
                e.partyId() == null ? null : new OpeningBalanceResponse.PartyRef(e.partyId(), e.partyName(), e.partyVillage()),
                e.godownId() == null ? null : new OpeningBalanceResponse.Ref(e.godownId(), e.godownName()),
                e.cropId() == null ? null : new OpeningBalanceResponse.CropRef(e.cropId(), e.cropNameEn(), e.cropNameHi()),
                e.expenseCategoryId() == null ? null : new OpeningBalanceResponse.CategoryRef(e.expenseCategoryId(),
                        e.categoryNameEn(), e.categoryNameHi(), e.categoryKey()),
                text(e.quantityKg()), e.bagCount(), text(e.costPerKg()), e.payeeName(), e.notes(), e.createdAt(),
                e.cancelledAt(), e.cancelReason(), e.stockShort());
    }

    private static String text(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}
