package com.mandi.application.service.purchase;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.mandi.application.port.in.dto.PurchaseListResult;
import com.mandi.application.port.in.dto.PurchaseResult;
import com.mandi.application.port.in.dto.SavePurchaseCommand;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MandiRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.port.out.UserRepositoryPort;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.identity.User;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.purchase.PurchaseChargeLine;
import com.mandi.domain.entity.settings.ChargeRule;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.enums.WeightInputMode;

/**
 * Purchases as the screens show them: the register's rows and one purchase in full, with the
 * names of everything they point at, read once per call. Runs inside the caller's transaction.
 */
@Service
class PurchaseViews {

    private final FirmSettingsRepositoryPort firmSettings;
    private final MandiRepositoryPort mandis;
    private final PartyRepositoryPort parties;
    private final CropRepositoryPort crops;
    private final GodownRepositoryPort godowns;
    private final UserRepositoryPort users;
    private final PurchaseRepositoryPort purchases;
    private final MoneyRepositoryPort money;
    private final LedgerRepositoryPort ledger;
    private final PeriodGuard periods;
    private final PurchaseCalculations calculations;

    PurchaseViews(FirmSettingsRepositoryPort firmSettings, MandiRepositoryPort mandis, PartyRepositoryPort parties,
                  CropRepositoryPort crops, GodownRepositoryPort godowns, UserRepositoryPort users,
                  PurchaseRepositoryPort purchases, MoneyRepositoryPort money, LedgerRepositoryPort ledger,
                  PeriodGuard periods, PurchaseCalculations calculations) {
        this.firmSettings = firmSettings;
        this.mandis = mandis;
        this.parties = parties;
        this.crops = crops;
        this.godowns = godowns;
        this.users = users;
        this.purchases = purchases;
        this.money = money;
        this.ledger = ledger;
        this.periods = periods;
        this.calculations = calculations;
    }

    /** A draft its creator may change or delete, or anyone who may change other people's drafts. */
    static boolean editable(Purchase p, FirmAccess.Member member, long actor) {
        return p.isDraft() && (member.can(Permission.PURCHASE_EDIT_OTHERS_DRAFTS)
                || Objects.equals(p.getCreatedBy(), actor));
    }

    // ---- the register ----------------------------------------------------------

    List<PurchaseListResult.Item> items(long firmId, List<Purchase> list, FirmAccess.Member member, long actor) {
        Names n = names(firmId, list);
        List<Long> confirmed = list.stream().filter(Purchase::isConfirmed).map(Purchase::getId).toList();
        Map<Long, BigDecimal> paid = confirmed.isEmpty() ? Map.of() : purchases.settledAmounts(firmId, confirmed);
        return list.stream().map(p -> new PurchaseListResult.Item(p.getPublicId(), p.getPurchaseNo(), p.getLotRef(), p.getPurchaseDate(),
                p.getStatus(), p.getPaymentStatus(), p.getStockStatus(), n.mandi(p.getFirmMandiId()), n.farmer(p.getFarmerId()),
                n.crop(p.getCropId()), p.getVariety(), p.getBagCount(), p.getGrossWeightKg(), p.getWeightDeductionKg(),
                p.getNetWeightKg(), p.getRate(), p.getRateUnit(), p.getGrossAmount(),
                p.getFarmerDeductionsTotal(), p.getNetPayable(),
                p.isConfirmed() ? p.getNetPayable().subtract(paid.getOrDefault(p.getId(), BigDecimal.ZERO)) : null,
                editable(p, member, actor))).toList();
    }

    // ---- one purchase ----------------------------------------------------------

    PurchaseResult detail(Purchase p, FirmAccess.Member member, long actor) {
        long firmId = p.getFirmId();
        Names n = names(firmId, List.of(p));
        PurchaseCalculations.Choices choices = calculations.choices(p);
        PurchaseCalculations.PartBag partBag = partBag(p);

        BigDecimal paid = p.isConfirmed()
                ? purchases.paidAmounts(firmId, List.of(p.getId())).getOrDefault(p.getId(), BigDecimal.ZERO)
                : BigDecimal.ZERO;
        BigDecimal deducted = p.isConfirmed()
                ? purchases.deductedAmounts(firmId, List.of(p.getId())).getOrDefault(p.getId(), BigDecimal.ZERO)
                : BigDecimal.ZERO;
        List<PurchaseResult.Receipt> receipts = p.getId() == null ? List.of() : purchases.findReceipts(firmId, p.getId())
                .stream()
                .map(r -> new PurchaseResult.Receipt(r.getPublicId(), r.getReceiptDate(), n.godown(r.getGodownId()),
                        r.getQuantityKg(), r.getBagCount(), r.getNotes(), r.getStatus(), r.getCancelReason()))
                .toList();
        List<PurchaseResult.Allocation> allocations = p.getId() == null ? List.of() : purchases.findAllocations(firmId, p.getId())
                .stream()
                .map(a -> new PurchaseResult.Allocation(a.paymentId(), a.voucherNo(), a.paymentDate(), a.amount(), a.status()))
                .toList();
        List<PurchaseResult.LinkedExpense> expenses = p.getId() == null ? List.of() : linkedExpenses(firmId, p.getId());

        return new PurchaseResult(p.getPublicId(), p.getPurchaseNo(), p.getFinancialYear(), p.getPurchaseDate(),
                p.getStatus(), p.getStockStatus(), p.getPaymentStatus(),
                n.mandi(p.getFirmMandiId()), n.farmer(p.getFarmerId()), n.crop(p.getCropId()), n.godown(p.getGodownId()),
                p.getVariety(), p.getMoisturePercent(), p.getQualityNote(), p.getLotRef(), p.getVehicleNo(),
                p.getVehicleCount() == null ? 1 : p.getVehicleCount(), p.getWeighmentRef(), p.getNotes(),
                p.getWeightInputMode(), p.getBagCount(), p.getBagWeightKg(), p.getBagWeightSource(), partBag.extraWeightKg(),
                p.getActualWeightKg(),
                rounded(p.getGrossWeightKgUnrounded(), p.getGrossWeightKg()),
                rounded(p.getWeightDeductionKgUnrounded(), p.getWeightDeductionKg()),
                rounded(p.getNetWeightKgUnrounded(), p.getNetWeightKg()),
                p.getAmountWeightKg(), p.getRate(), p.getRateUnit(),
                rounded(p.getGrossAmountUnrounded(), p.getGrossAmount()),
                p.getFarmerDeductionsTotal(), p.getFirmChargesTotal(),
                rounded(p.getNetPayableUnrounded(), p.getNetPayable()),
                p.getCostPerKg(), partBag.counted(), partBag.chargeBagCount(),
                lines(p, choices, n, partBag.counted()), choices.toResult(),
                paid, deducted, p.isConfirmed() ? p.getNetPayable().subtract(paid).subtract(deducted) : null,
                receipts, allocations, expenses,
                n.user(p.getCreatedBy()), p.getCreatedAt(), n.user(p.getConfirmedBy()), p.getConfirmedAt(),
                n.user(p.getCancelledBy()), p.getCancelledAt(), p.getCancelReason(),
                editable(p, member, actor), periods.isLocked(firmId, p.getPurchaseDate()));
    }

    private static PurchaseResult.Rounded rounded(BigDecimal unrounded, BigDecimal value) {
        return value == null ? null : new PurchaseResult.Rounded(unrounded == null ? value : unrounded, value);
    }

    /** Bags mode: from the stored columns. An actual weight: as its saved calculation worked it out. */
    private PurchaseCalculations.PartBag partBag(Purchase p) {
        return p.getWeightInputMode() == WeightInputMode.ACTUAL ? calculations.partBag(p)
                : new PurchaseCalculations.PartBag(p.getExtraWeightKg(), partBagCounted(p), chargeBagCount(p));
    }

    private static boolean partBagCounted(Purchase p) {
        return p.getChargeLines().stream().anyMatch(l -> l.getBasis() == ChargeBasis.PER_BAG
                && p.getBagCount() != null && l.getBaseValue().compareTo(BigDecimal.valueOf(p.getBagCount())) > 0);
    }

    private static BigDecimal chargeBagCount(Purchase p) {
        if (p.getBagCount() == null) {
            return null;
        }
        return BigDecimal.valueOf(p.getBagCount()).add(partBagCounted(p) ? BigDecimal.ONE : BigDecimal.ZERO);
    }

    /** The stored lines; a one-off line gets back the key the user's choices know it by. */
    private List<PurchaseResult.Line> lines(Purchase p, PurchaseCalculations.Choices choices, Names n,
                                            boolean partBag) {
        List<SavePurchaseCommand.OneOff> unmatched = new ArrayList<>(choices.oneOffs());
        List<PurchaseResult.Line> out = new ArrayList<>();
        for (PurchaseChargeLine l : p.getChargeLines()) {
            ChargeRule rule = l.getChargeRuleId() == null ? null : n.rules().get(l.getChargeRuleId());
            String key;
            if (rule != null) {
                key = rule.getPublicId().toString();
            } else {
                SavePurchaseCommand.OneOff match = unmatched.stream()
                        .filter(o -> o.nameEn().equals(l.getNameEn()) && o.treatment() == l.getTreatment())
                        .findFirst().orElse(null);
                unmatched.remove(match);
                key = match == null ? "one-off-" + l.getSortOrder() : match.key();
            }
            ExpenseCategory category = l.getExpenseCategoryId() == null ? null : n.categories().get(l.getExpenseCategoryId());
            out.add(new PurchaseResult.Line(key, rule == null ? null : rule.getPublicId(), l.getNameEn(), l.getNameHi(),
                    l.getBasis(), l.getRate(), l.getTreatment(), category == null ? null : category.getPublicId(),
                    rule == null || rule.isAutoApply(), rule == null,
                    l.getBasis() == ChargeBasis.FIXED ? null : l.getBaseValue(),
                    l.getCalculatedAmountUnrounded(), l.getCalculatedAmount(), l.isRemoved(), l.isOverridden(),
                    l.getOverrideAmount(), l.getOverrideReason(), l.getFinalAmount(),
                    l.getBasis() == ChargeBasis.PER_BAG && partBag));
        }
        return out;
    }

    private List<PurchaseResult.LinkedExpense> linkedExpenses(long firmId, long purchaseId) {
        Map<Long, ExpenseCategory> categories = byId(ledger.findCategories(firmId), ExpenseCategory::getId);
        return money.findExpensesOfPurchase(firmId, purchaseId).stream()
                .map((Expense e) -> {
                    ExpenseCategory c = categories.get(e.getExpenseCategoryId());
                    return new PurchaseResult.LinkedExpense(e.getPublicId(), e.getVoucherNo(), e.getExpenseDate(),
                            c == null ? null : c.getNameEn(), c == null ? null : c.getNameHi(), e.getAmount(),
                            e.getPaymentStatus(), e.getStatus());
                })
                .toList();
    }

    // ---- names -----------------------------------------------------------------

    private record Names(Map<Long, PurchaseResult.Ref> mandis, Map<Long, Party> farmers, Map<Long, Crop> crops,
                         Map<Long, Godown> godowns, Map<Long, User> users, Map<Long, ChargeRule> rules,
                         Map<Long, ExpenseCategory> categories) {

        PurchaseResult.Ref mandi(Long firmMandiId) {
            return firmMandiId == null ? null : mandis.get(firmMandiId);
        }

        PurchaseResult.Farmer farmer(Long id) {
            Party f = id == null ? null : farmers.get(id);
            return f == null ? null : new PurchaseResult.Farmer(f.getPublicId(), f.getName(), f.getVillageCity(), f.getMobile());
        }

        PurchaseResult.Ref crop(Long id) {
            Crop c = id == null ? null : crops.get(id);
            return c == null ? null : new PurchaseResult.Ref(c.getPublicId(), c.getNameEn(), c.getNameHi());
        }

        PurchaseResult.Godown godown(Long id) {
            Godown g = id == null ? null : godowns.get(id);
            return g == null ? null : new PurchaseResult.Godown(g.getPublicId(), g.getName());
        }

        String user(Long id) {
            User u = id == null ? null : users.get(id);
            return u == null ? null : u.getName();
        }
    }

    private Names names(long firmId, Collection<Purchase> list) {
        Set<Long> farmerIds = new HashSet<>();
        Set<Long> cropIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        Set<Long> firmMandiIds = new HashSet<>();
        for (Purchase p : list) {
            addIf(farmerIds, p.getFarmerId());
            addIf(cropIds, p.getCropId());
            addIf(userIds, p.getCreatedBy());
            addIf(userIds, p.getConfirmedBy());
            addIf(userIds, p.getCancelledBy());
            addIf(firmMandiIds, p.getFirmMandiId());
        }

        Map<Long, FirmMandi> firmMandis = firmSettings.findFirmMandis(firmId).stream()
                .filter(fm -> firmMandiIds.contains(fm.getId()))
                .collect(Collectors.toMap(FirmMandi::getId, Function.identity()));
        Map<Long, Mandi> mandiById = byId(mandis.findAllById(firmMandis.values().stream().map(FirmMandi::getMandiId).toList()),
                Mandi::getId);
        Map<Long, PurchaseResult.Ref> mandiRefs = new HashMap<>();
        firmMandis.forEach((id, fm) -> {
            Mandi m = mandiById.get(fm.getMandiId());
            if (m != null) {
                mandiRefs.put(id, new PurchaseResult.Ref(m.getPublicId(), m.getNameEn(), m.getNameHi()));
            }
        });

        boolean anyLines = list.stream().anyMatch(p -> !p.getChargeLines().isEmpty());
        Map<Long, ChargeRule> rules = new HashMap<>();
        Map<Long, ExpenseCategory> categories = Map.of();
        if (anyLines) {
            for (Long fm : firmMandiIds) {
                firmSettings.findChargeRules(fm).forEach(r -> rules.put(r.getId(), r));
            }
            categories = byId(ledger.findCategories(firmId), ExpenseCategory::getId);
        }

        return new Names(mandiRefs,
                farmerIds.isEmpty() ? Map.of() : byId(parties.findAllById(firmId, farmerIds), Party::getId),
                cropIds.isEmpty() ? Map.of() : byId(crops.findAllById(cropIds), Crop::getId),
                byId(godowns.findAll(firmId), Godown::getId),
                userIds.isEmpty() ? Map.of() : byId(users.findAllById(userIds), User::getId),
                rules, categories);
    }

    private static void addIf(Set<Long> ids, Long id) {
        if (id != null) {
            ids.add(id);
        }
    }

    private static <T> Map<Long, T> byId(List<T> items, Function<T, Long> id) {
        return items.stream().collect(Collectors.toMap(id, Function.identity(), (a, b) -> a));
    }
}
