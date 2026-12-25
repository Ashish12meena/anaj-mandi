package com.mandi.api.v1.purchase.mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.purchase.dto.request.CancelPurchaseRequest;
import com.mandi.api.v1.purchase.dto.request.ConfirmPurchaseRequest;
import com.mandi.api.v1.purchase.dto.request.PrintPurchaseRequest;
import com.mandi.api.v1.purchase.dto.request.PurchaseDetailsRequest;
import com.mandi.api.v1.purchase.dto.request.ReceiveStockRequest;
import com.mandi.api.v1.purchase.dto.request.SavePurchaseRequest;
import com.mandi.api.v1.purchase.dto.response.PurchaseListResponse;
import com.mandi.api.v1.purchase.dto.response.PurchaseResponse;
import com.mandi.api.v1.purchase.dto.response.PurchaseSettingsBundleResponse;
import com.mandi.api.v1.purchase.dto.response.PurchaseSettingsResponse;
import com.mandi.api.v1.purchase.dto.response.SameParchiResponse;
import com.mandi.application.port.in.dto.CancelPurchaseCommand;
import com.mandi.application.port.in.dto.CancelStockReceiptCommand;
import com.mandi.application.port.in.dto.ConfirmPurchaseCommand;
import com.mandi.application.port.in.dto.PrintPurchaseCommand;
import com.mandi.application.port.in.dto.PurchaseListResult;
import com.mandi.application.port.in.dto.PurchaseResult;
import com.mandi.application.port.in.dto.PurchaseSettingsBundleResult;
import com.mandi.application.port.in.dto.PurchaseSettingsResult;
import com.mandi.application.port.in.dto.ReceiveStockCommand;
import com.mandi.application.port.in.dto.SameParchiResult;
import com.mandi.application.port.in.dto.SavePurchaseCommand;
import com.mandi.application.port.in.dto.UpdatePurchaseDetailsCommand;

@Component
public class PurchaseApiMapper {

    // ---- requests --------------------------------------------------------------

    public SavePurchaseCommand toCommand(SavePurchaseRequest r, long actorUserId, Long firmId, UUID purchaseId) {
        List<SavePurchaseCommand.OneOff> oneOffs = r.oneOffs() == null ? List.of() : r.oneOffs().stream()
                .map(o -> new SavePurchaseCommand.OneOff(o.key(), o.nameEn(), o.nameHi(), o.amount(), o.treatment(),
                        o.expenseCategoryId()))
                .toList();
        List<SavePurchaseCommand.LineChoice> lines = r.lines() == null ? List.of() : r.lines().stream()
                .map(l -> new SavePurchaseCommand.LineChoice(l.ruleId(), l.removed(), l.overrideAmount(), l.overrideReason()))
                .toList();
        return new SavePurchaseCommand(firmId, actorUserId, purchaseId, r.purchaseDate(), r.mandiId(), r.farmerId(),
                r.cropId(), r.godownId(), r.weightMode(), r.bagCount(), r.bagWeightKg(), r.extraWeightKg(),
                r.actualWeightKg(), r.rate(), r.rateUnit(), r.vehicleCount(), r.addedRuleIds(), oneOffs, lines,
                r.variety(), r.moisturePercent(), r.qualityNote(), r.lotRef(), r.vehicleNo(), r.weighmentRef(), r.notes());
    }

    public ConfirmPurchaseCommand toCommand(ConfirmPurchaseRequest r, long actorUserId, Long firmId, UUID purchaseId) {
        return new ConfirmPurchaseCommand(firmId, actorUserId, purchaseId, r.expectedNetPayable(),
                r.expenseMoneyAccountId(), r.expensePaymentMode());
    }

    public CancelPurchaseCommand toCommand(CancelPurchaseRequest r, long actorUserId, Long firmId, UUID purchaseId) {
        return new CancelPurchaseCommand(firmId, actorUserId, purchaseId, r.reason());
    }

    public ReceiveStockCommand toCommand(ReceiveStockRequest r, long actorUserId, Long firmId, UUID purchaseId) {
        return new ReceiveStockCommand(firmId, actorUserId, purchaseId, r.receiptDate(), r.godownId(), r.quantityKg(),
                r.bagCount(), r.notes());
    }

    /** Cancelling a stock receipt takes the same body as cancelling a purchase: a reason. */
    public CancelStockReceiptCommand toReceiptCommand(CancelPurchaseRequest r, long actorUserId, Long firmId, UUID purchaseId,
                                                      UUID receiptId) {
        return new CancelStockReceiptCommand(firmId, actorUserId, purchaseId, receiptId, r.reason());
    }

    public UpdatePurchaseDetailsCommand toCommand(PurchaseDetailsRequest r, long actorUserId, Long firmId, UUID purchaseId) {
        return new UpdatePurchaseDetailsCommand(firmId, actorUserId, purchaseId, r.variety(), r.qualityNote(), r.lotRef(),
                r.vehicleNo(), r.weighmentRef(), r.notes());
    }

    public PrintPurchaseCommand toCommand(PrintPurchaseRequest r, long actorUserId, Long firmId, UUID purchaseId) {
        return new PrintPurchaseCommand(firmId, actorUserId, purchaseId, r == null ? null : r.language(),
                r == null ? null : r.format());
    }

    // ---- responses -------------------------------------------------------------

    public PurchaseSettingsBundleResponse toResponse(PurchaseSettingsBundleResult r) {
        return new PurchaseSettingsBundleResponse(r.firmId(), r.firmName(), r.settingsChangedAt(), r.date(),
                r.mandis().stream().map(m -> new PurchaseSettingsBundleResponse.Mandi(m.id(), m.nameEn(), m.nameHi(), m.isDefault()))
                        .toList(),
                r.crops().stream().map(c -> new PurchaseSettingsBundleResponse.Crop(c.id(), c.nameEn(), c.nameHi())).toList(),
                r.settings().stream().map(this::toResponse).toList());
    }

    public PurchaseSettingsResponse toResponse(PurchaseSettingsResult r) {
        return new PurchaseSettingsResponse(r.mandiId(), r.cropId(), r.date(),
                r.bagWeightDefault() == null ? null
                        : new PurchaseSettingsResponse.BagWeightDefault(text(r.bagWeightDefault().value()), r.bagWeightDefault().source()),
                r.weightDeductions().stream().map(w -> new PurchaseSettingsResponse.WeightDeduction(w.basis(), text(w.value()))).toList(),
                r.amountWeightBasis(),
                r.charges().stream().map(c -> new PurchaseSettingsResponse.Charge(c.id(), c.nameEn(), c.nameHi(), c.basis(),
                        text(c.rate()), c.treatment(), c.autoApply(), c.expenseCategoryId())).toList(),
                r.rounding().stream().map(x -> new PurchaseSettingsResponse.Rounding(x.target(), text(x.precision()), x.mode())).toList(),
                new PurchaseSettingsResponse.PartBag(r.partBagMode(), text(r.partBagMinKg())));
    }

    public PurchaseListResponse toResponse(PurchaseListResult r) {
        return new PurchaseListResponse(r.items().stream().map(i -> new PurchaseListResponse.Item(i.id(),
                i.purchaseNo(), i.lotRef(), i.purchaseDate(), i.status(), i.paymentStatus(), i.stockStatus(), ref(i.mandi()),
                farmer(i.farmer()), ref(i.crop()), i.variety(), i.bagCount(), text(i.grossWeightKg()),
                text(i.weightDeductionKg()), text(i.netWeightKg()), text(i.rate()), i.rateUnit(),
                text(i.grossAmount()), text(i.farmerDeductionsTotal()), text(i.netPayable()), text(i.outstanding()),
                i.editable())).toList(), r.total(), r.page(), r.size());
    }

    public SameParchiResponse toResponse(SameParchiResult r) {
        return new SameParchiResponse(r.purchases().stream().map(p -> new SameParchiResponse.Item(p.id(), p.purchaseNo(),
                p.purchaseDate(), p.status(), p.farmerName())).toList());
    }

    public PurchaseResponse toResponse(PurchaseResult p) {
        PurchaseResult.Choices c = p.choices();
        return new PurchaseResponse(p.id(), p.purchaseNo(), p.financialYear(), p.purchaseDate(), p.status(),
                p.stockStatus(), p.paymentStatus(), ref(p.mandi()), farmer(p.farmer()), ref(p.crop()), godown(p.godown()),
                p.variety(), text(p.moisturePercent()), p.qualityNote(), p.lotRef(), p.vehicleNo(), p.vehicleCount(),
                p.weighmentRef(), p.notes(), p.weightMode(), p.bagCount(), text(p.bagWeightKg()), p.bagWeightSource(),
                text(p.extraWeightKg()), text(p.actualWeightKg()), rounded(p.grossWeightKg()),
                rounded(p.weightDeductionKg()), rounded(p.netWeightKg()), text(p.amountWeightKg()), text(p.rate()),
                p.rateUnit(), rounded(p.grossAmount()), text(p.farmerDeductionsTotal()), text(p.firmChargesTotal()),
                rounded(p.netPayable()), text(p.costPerKg()), p.partBagCounted(), text(p.chargeBagCount()),
                p.lines().stream().map(l -> new PurchaseResponse.Line(l.key(), l.ruleId(), l.nameEn(), l.nameHi(),
                        l.basis(), text(l.rate()), l.treatment(), l.expenseCategoryId(), l.autoApply(), l.oneOff(),
                        text(l.base()), text(l.calculatedUnrounded()), text(l.calculated()), l.removed(), l.overridden(),
                        text(l.overrideAmount()), l.overrideReason(), text(l.finalAmount()), l.includesPartBag())).toList(),
                new PurchaseResponse.Choices(c.addedRuleIds(),
                        c.oneOffs().stream().map(o -> new PurchaseResponse.OneOff(o.key(), o.nameEn(), o.nameHi(),
                                text(o.amount()), o.treatment(), o.expenseCategoryId())).toList(),
                        c.lines().stream().map(l -> new PurchaseResponse.LineChoice(l.ruleId(), l.removed(),
                                text(l.overrideAmount()), l.overrideReason())).toList()),
                text(p.paidAmount()), text(p.deductedAmount()), text(p.outstanding()),
                p.receipts().stream().map(r -> new PurchaseResponse.Receipt(r.id(), r.receiptDate(), godown(r.godown()),
                        text(r.quantityKg()), r.bagCount(), r.notes(), r.status(), r.cancelReason())).toList(),
                p.allocations().stream().map(a -> new PurchaseResponse.Allocation(a.paymentId(), a.voucherNo(),
                        a.paymentDate(), text(a.amount()), a.status())).toList(),
                p.expenses().stream().map(e -> new PurchaseResponse.LinkedExpense(e.id(), e.voucherNo(), e.expenseDate(),
                        e.categoryNameEn(), e.categoryNameHi(), text(e.amount()), e.paymentStatus(), e.status())).toList(),
                p.createdByName(), p.createdAt(), p.confirmedByName(), p.confirmedAt(), p.cancelledByName(),
                p.cancelledAt(), p.cancelReason(), p.editable(), p.locked());
    }

    private static PurchaseResponse.Ref ref(PurchaseResult.Ref r) {
        return r == null ? null : new PurchaseResponse.Ref(r.id(), r.nameEn(), r.nameHi());
    }

    private static PurchaseResponse.Farmer farmer(PurchaseResult.Farmer f) {
        return f == null ? null : new PurchaseResponse.Farmer(f.id(), f.name(), f.villageCity(), f.mobile());
    }

    private static PurchaseResponse.Godown godown(PurchaseResult.Godown g) {
        return g == null ? null : new PurchaseResponse.Godown(g.id(), g.name());
    }

    private static PurchaseResponse.Rounded rounded(PurchaseResult.Rounded r) {
        return r == null ? null : new PurchaseResponse.Rounded(text(r.unrounded()), text(r.value()));
    }

    private static String text(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}
