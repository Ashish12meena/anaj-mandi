package com.mandi.api.v1.sales.mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.purchase.dto.response.PurchaseResponse;
import com.mandi.api.v1.purchase.dto.response.PurchaseSettingsResponse;
import com.mandi.api.v1.sales.dto.request.CancelSaleRequest;
import com.mandi.api.v1.sales.dto.request.ConfirmSaleRequest;
import com.mandi.api.v1.sales.dto.request.PrintSaleRequest;
import com.mandi.api.v1.sales.dto.request.SaleDetailsRequest;
import com.mandi.api.v1.sales.dto.request.SaveSaleRequest;
import com.mandi.api.v1.sales.dto.response.SaleListResponse;
import com.mandi.api.v1.sales.dto.response.SaleResponse;
import com.mandi.api.v1.sales.dto.response.SaleSettingsResponse;
import com.mandi.application.port.in.dto.CancelSaleCommand;
import com.mandi.application.port.in.dto.ConfirmSaleCommand;
import com.mandi.application.port.in.dto.PrintSaleCommand;
import com.mandi.application.port.in.dto.PurchaseResult;
import com.mandi.application.port.in.dto.SaleListResult;
import com.mandi.application.port.in.dto.SaleResult;
import com.mandi.application.port.in.dto.SaleSettingsResult;
import com.mandi.application.port.in.dto.SavePurchaseCommand;
import com.mandi.application.port.in.dto.SaveSaleCommand;
import com.mandi.application.port.in.dto.UpdateSaleDetailsCommand;

@Component
public class SaleApiMapper {

    // ---- requests --------------------------------------------------------------

    public SaveSaleCommand toCommand(SaveSaleRequest r, long actorUserId, Long firmId, UUID saleId) {
        List<SavePurchaseCommand.OneOff> oneOffs = r.oneOffs() == null ? List.of() : r.oneOffs().stream()
                .map(o -> new SavePurchaseCommand.OneOff(o.key(), o.nameEn(), o.nameHi(), o.amount(), o.treatment(),
                        o.expenseCategoryId()))
                .toList();
        List<SavePurchaseCommand.LineChoice> lines = r.lines() == null ? List.of() : r.lines().stream()
                .map(l -> new SavePurchaseCommand.LineChoice(l.ruleId(), l.removed(), l.overrideAmount(), l.overrideReason()))
                .toList();
        return new SaveSaleCommand(firmId, actorUserId, saleId, r.saleDate(), r.clientId(), r.cropId(), r.godownId(),
                r.mandiId(), r.quantityKg(), r.rate(), r.rateUnit(), r.bagCount(), r.addedRuleIds(), oneOffs, lines,
                r.vehicleNo(), r.clientRef(), r.notes());
    }

    public ConfirmSaleCommand toCommand(ConfirmSaleRequest r, long actorUserId, Long firmId, UUID saleId) {
        return new ConfirmSaleCommand(firmId, actorUserId, saleId, r.expectedNetReceivable(), r.expenseMoneyAccountId(),
                r.expensePaymentMode());
    }

    public CancelSaleCommand toCommand(CancelSaleRequest r, long actorUserId, Long firmId, UUID saleId) {
        return new CancelSaleCommand(firmId, actorUserId, saleId, r.reason());
    }

    public UpdateSaleDetailsCommand toCommand(SaleDetailsRequest r, long actorUserId, Long firmId, UUID saleId) {
        return new UpdateSaleDetailsCommand(firmId, actorUserId, saleId, r.vehicleNo(), r.clientRef(), r.notes());
    }

    public PrintSaleCommand toCommand(PrintSaleRequest r, long actorUserId, Long firmId, UUID saleId) {
        return new PrintSaleCommand(firmId, actorUserId, saleId, r == null ? null : r.language(), r == null ? null : r.format());
    }

    // ---- responses -------------------------------------------------------------

    public SaleSettingsResponse toResponse(SaleSettingsResult r) {
        return new SaleSettingsResponse(r.mandiId(), r.cropId(), r.godownId(), r.date(),
                r.charges().stream().map(c -> new PurchaseSettingsResponse.Charge(c.id(), c.nameEn(), c.nameHi(), c.basis(),
                        text(c.rate()), c.treatment(), c.autoApply(), c.expenseCategoryId())).toList(),
                stock(r.stock()), text(r.awaitingKg()));
    }

    public SaleListResponse toResponse(SaleListResult r) {
        return new SaleListResponse(r.items().stream().map(i -> new SaleListResponse.Item(i.id(), i.saleNo(),
                i.saleDate(), i.status(), i.paymentStatus(), client(i.client()), ref(i.crop()), godown(i.godown()),
                i.bagCount(), text(i.quantityKg()), text(i.rate()), i.rateUnit(), text(i.grossAmount()), text(i.invoiceDeductionsTotal()),
                text(i.netReceivable()), text(i.margin()), text(i.outstanding()), i.editable())).toList(),
                r.total(), r.page(), r.size());
    }

    public SaleResponse toResponse(SaleResult s) {
        PurchaseResult.Choices c = s.choices();
        return new SaleResponse(s.id(), s.saleNo(), s.financialYear(), s.saleDate(), s.status(), s.paymentStatus(),
                client(s.client()), ref(s.crop()), godown(s.godown()), ref(s.mandi()), s.bagCount(), s.vehicleNo(),
                s.clientRef(), s.notes(), text(s.quantityKg()), text(s.rate()), s.rateUnit(),
                s.grossAmount() == null ? null
                        : new PurchaseResponse.Rounded(text(s.grossAmount().unrounded()), text(s.grossAmount().value())),
                text(s.invoiceDeductionsTotal()), text(s.firmChargesTotal()), text(s.netReceivable()), stock(s.stock()),
                text(s.costPerKg()), text(s.costOfGoods()), text(s.margin()),
                s.lines().stream().map(l -> new PurchaseResponse.Line(l.key(), l.ruleId(), l.nameEn(), l.nameHi(),
                        l.basis(), text(l.rate()), l.treatment(), l.expenseCategoryId(), l.autoApply(), l.oneOff(),
                        text(l.base()), text(l.calculatedUnrounded()), text(l.calculated()), l.removed(), l.overridden(),
                        text(l.overrideAmount()), l.overrideReason(), text(l.finalAmount()), l.includesPartBag())).toList(),
                new PurchaseResponse.Choices(c.addedRuleIds(),
                        c.oneOffs().stream().map(o -> new PurchaseResponse.OneOff(o.key(), o.nameEn(), o.nameHi(),
                                text(o.amount()), o.treatment(), o.expenseCategoryId())).toList(),
                        c.lines().stream().map(l -> new PurchaseResponse.LineChoice(l.ruleId(), l.removed(),
                                text(l.overrideAmount()), l.overrideReason())).toList()),
                text(s.paidAmount()), text(s.outstanding()),
                s.allocations().stream().map(a -> new PurchaseResponse.Allocation(a.paymentId(), a.voucherNo(),
                        a.paymentDate(), text(a.amount()), a.status())).toList(),
                s.expenses().stream().map(e -> new PurchaseResponse.LinkedExpense(e.id(), e.voucherNo(), e.expenseDate(),
                        e.categoryNameEn(), e.categoryNameHi(), text(e.amount()), e.paymentStatus(), e.status())).toList(),
                s.createdByName(), s.createdAt(), s.confirmedByName(), s.confirmedAt(), s.cancelledByName(),
                s.cancelledAt(), s.cancelReason(), s.editable(), s.locked());
    }

    private static SaleSettingsResponse.Stock stock(SaleSettingsResult.Stock s) {
        return s == null ? null : new SaleSettingsResponse.Stock(text(s.availableKg()), text(s.avgCostPerKg()), text(s.value()));
    }

    private static SaleResponse.Client client(SaleResult.Client c) {
        return c == null ? null : new SaleResponse.Client(c.id(), c.name(), c.villageCity(), c.mobile());
    }

    private static PurchaseResponse.Ref ref(PurchaseResult.Ref r) {
        return r == null ? null : new PurchaseResponse.Ref(r.id(), r.nameEn(), r.nameHi());
    }

    private static PurchaseResponse.Godown godown(PurchaseResult.Godown g) {
        return g == null ? null : new PurchaseResponse.Godown(g.id(), g.name());
    }

    private static String text(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}
