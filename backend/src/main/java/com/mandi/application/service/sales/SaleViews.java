package com.mandi.application.service.sales;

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

import com.mandi.application.port.in.dto.PurchaseResult;
import com.mandi.application.port.in.dto.SaleListResult;
import com.mandi.application.port.in.dto.SaleResult;
import com.mandi.application.port.in.dto.SaleSettingsResult;
import com.mandi.application.port.in.dto.SavePurchaseCommand;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MandiRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.SaleRepositoryPort;
import com.mandi.application.port.out.UserRepositoryPort;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.domain.calculation.SaleInput;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.identity.User;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.entity.money.Expense;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.entity.sales.SaleChargeLine;
import com.mandi.domain.entity.settings.ChargeRule;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.Permission;

/**
 * Sales as the screens show them: the register's rows and one sale in full, with the names of
 * everything they point at, read once per call. Runs inside the caller's transaction.
 */
@Service
class SaleViews {

    private final FirmSettingsRepositoryPort firmSettings;
    private final MandiRepositoryPort mandis;
    private final PartyRepositoryPort parties;
    private final CropRepositoryPort crops;
    private final GodownRepositoryPort godowns;
    private final UserRepositoryPort users;
    private final SaleRepositoryPort sales;
    private final MoneyRepositoryPort money;
    private final LedgerRepositoryPort ledger;
    private final PeriodGuard periods;
    private final SaleCalculations calculations;

    SaleViews(FirmSettingsRepositoryPort firmSettings, MandiRepositoryPort mandis, PartyRepositoryPort parties,
              CropRepositoryPort crops, GodownRepositoryPort godowns, UserRepositoryPort users, SaleRepositoryPort sales,
              MoneyRepositoryPort money, LedgerRepositoryPort ledger, PeriodGuard periods, SaleCalculations calculations) {
        this.firmSettings = firmSettings;
        this.mandis = mandis;
        this.parties = parties;
        this.crops = crops;
        this.godowns = godowns;
        this.users = users;
        this.sales = sales;
        this.money = money;
        this.ledger = ledger;
        this.periods = periods;
        this.calculations = calculations;
    }

    /** A draft its creator may change or delete, or anyone who may change other people's drafts. */
    static boolean editable(Sale s, FirmAccess.Member member, long actor) {
        return s.isDraft() && (member.can(Permission.SALE_EDIT_OTHERS_DRAFTS)
                || Objects.equals(s.getCreatedBy(), actor));
    }

    // ---- the register ----------------------------------------------------------

    List<SaleListResult.Item> items(long firmId, List<Sale> list, FirmAccess.Member member, long actor) {
        Names n = names(firmId, list);
        List<Long> confirmed = list.stream().filter(Sale::isConfirmed).map(Sale::getId).toList();
        Map<Long, BigDecimal> paid = confirmed.isEmpty() ? Map.of() : sales.paidAmounts(firmId, confirmed);
        return list.stream().map(s -> new SaleListResult.Item(s.getPublicId(), s.getSaleNo(), s.getSaleDate(),
                s.getStatus(), s.getPaymentStatus(), n.client(s.getClientId()), n.crop(s.getCropId()),
                n.godown(s.getGodownId()), s.getBagCount(), s.getQuantityKg(), s.getRate(), s.getRateUnit(), s.getGrossAmount(),
                s.getInvoiceDeductionsTotal(), s.getNetReceivable(), s.getMargin(),
                s.isConfirmed() ? s.getNetReceivable().subtract(paid.getOrDefault(s.getId(), BigDecimal.ZERO)) : null,
                editable(s, member, actor))).toList();
    }

    // ---- one sale --------------------------------------------------------------

    SaleResult detail(Sale s, FirmAccess.Member member, long actor) {
        long firmId = s.getFirmId();
        Names n = names(firmId, List.of(s));
        SaleCalculations.Choices choices = calculations.choices(s);
        SaleInput.Stock holding = calculations.savedHolding(s);

        BigDecimal paid = s.isConfirmed()
                ? sales.paidAmounts(firmId, List.of(s.getId())).getOrDefault(s.getId(), BigDecimal.ZERO)
                : BigDecimal.ZERO;
        List<PurchaseResult.Allocation> allocations = sales.findAllocations(firmId, s.getId()).stream()
                .map(a -> new PurchaseResult.Allocation(a.paymentId(), a.voucherNo(), a.paymentDate(), a.amount(), a.status()))
                .toList();

        return new SaleResult(s.getPublicId(), s.getSaleNo(), s.getFinancialYear(), s.getSaleDate(), s.getStatus(),
                s.getPaymentStatus(), n.client(s.getClientId()), n.crop(s.getCropId()), n.godown(s.getGodownId()),
                n.mandi(s.getFirmMandiId()), s.getBagCount(), s.getVehicleNo(), s.getClientRef(), s.getNotes(),
                s.getQuantityKg(), s.getRate(), s.getRateUnit(), grossAmount(s), s.getInvoiceDeductionsTotal(),
                s.getFirmChargesTotal(), s.getNetReceivable(),
                holding == null ? null : new SaleSettingsResult.Stock(holding.availableKg(), holding.avgCostPerKg(),
                        holding.valueRs()),
                s.getCostPerKg(), s.getCostOfGoods(), s.getMargin(), lines(s, choices, n), choices.toResult(),
                paid, s.isConfirmed() ? s.getNetReceivable().subtract(paid) : null, allocations,
                linkedExpenses(firmId, s.getId()),
                n.user(s.getCreatedBy()), s.getCreatedAt(), n.user(s.getConfirmedBy()), s.getConfirmedAt(),
                n.user(s.getCancelledBy()), s.getCancelledAt(), s.getCancelReason(),
                editable(s, member, actor), periods.isLocked(firmId, s.getSaleDate()));
    }

    /** The gross amount with its unrounded value, from the saved calculation (money only rounds here). */
    private static PurchaseResult.Rounded grossAmount(Sale s) {
        if (s.getGrossAmount() == null || s.getQuantityKg() == null || s.getRate() == null || s.getRateUnit() == null) {
            return null;
        }
        BigDecimal exact = switch (s.getRateUnit()) {
            case PER_QUINTAL -> s.getQuantityKg().multiply(s.getRate()).divide(BigDecimal.valueOf(100));
            case PER_KG -> s.getQuantityKg().multiply(s.getRate());
            case PER_BAG -> s.getGrossAmount();
        };
        return new PurchaseResult.Rounded(exact, s.getGrossAmount());
    }

    /** The stored lines; a one-off line gets back the key the user's choices know it by. */
    private List<PurchaseResult.Line> lines(Sale s, SaleCalculations.Choices choices, Names n) {
        List<SavePurchaseCommand.OneOff> unmatched = new ArrayList<>(choices.oneOffs());
        List<PurchaseResult.Line> out = new ArrayList<>();
        for (SaleChargeLine l : s.getChargeLines()) {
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
                    l.getOverrideAmount(), l.getOverrideReason(), l.getFinalAmount(), false));
        }
        return out;
    }

    private List<PurchaseResult.LinkedExpense> linkedExpenses(long firmId, long saleId) {
        Map<Long, ExpenseCategory> categories = byId(ledger.findCategories(firmId), ExpenseCategory::getId);
        return money.findExpensesOfSale(firmId, saleId).stream()
                .map((Expense e) -> {
                    ExpenseCategory c = categories.get(e.getExpenseCategoryId());
                    return new PurchaseResult.LinkedExpense(e.getPublicId(), e.getVoucherNo(), e.getExpenseDate(),
                            c == null ? null : c.getNameEn(), c == null ? null : c.getNameHi(), e.getAmount(),
                            e.getPaymentStatus(), e.getStatus());
                })
                .toList();
    }

    // ---- names -----------------------------------------------------------------

    private record Names(Map<Long, PurchaseResult.Ref> mandis, Map<Long, Party> clients, Map<Long, Crop> crops,
                         Map<Long, Godown> godowns, Map<Long, User> users, Map<Long, ChargeRule> rules,
                         Map<Long, ExpenseCategory> categories) {

        PurchaseResult.Ref mandi(Long firmMandiId) {
            return firmMandiId == null ? null : mandis.get(firmMandiId);
        }

        SaleResult.Client client(Long id) {
            Party c = id == null ? null : clients.get(id);
            return c == null ? null : new SaleResult.Client(c.getPublicId(), c.getName(), c.getVillageCity(), c.getMobile());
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

    private Names names(long firmId, Collection<Sale> list) {
        Set<Long> clientIds = new HashSet<>();
        Set<Long> cropIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        Set<Long> firmMandiIds = new HashSet<>();
        for (Sale s : list) {
            addIf(clientIds, s.getClientId());
            addIf(cropIds, s.getCropId());
            addIf(userIds, s.getCreatedBy());
            addIf(userIds, s.getConfirmedBy());
            addIf(userIds, s.getCancelledBy());
            addIf(firmMandiIds, s.getFirmMandiId());
        }

        Map<Long, PurchaseResult.Ref> mandiRefs = new HashMap<>();
        if (!firmMandiIds.isEmpty()) {
            Map<Long, FirmMandi> firmMandis = firmSettings.findFirmMandis(firmId).stream()
                    .filter(fm -> firmMandiIds.contains(fm.getId()))
                    .collect(Collectors.toMap(FirmMandi::getId, Function.identity()));
            Map<Long, Mandi> mandiById = byId(mandis.findAllById(firmMandis.values().stream().map(FirmMandi::getMandiId).toList()),
                    Mandi::getId);
            firmMandis.forEach((id, fm) -> {
                Mandi m = mandiById.get(fm.getMandiId());
                if (m != null) {
                    mandiRefs.put(id, new PurchaseResult.Ref(m.getPublicId(), m.getNameEn(), m.getNameHi()));
                }
            });
        }

        boolean anyLines = list.stream().anyMatch(s -> !s.getChargeLines().isEmpty());
        Map<Long, ChargeRule> rules = new HashMap<>();
        Map<Long, ExpenseCategory> categories = Map.of();
        if (anyLines) {
            for (Long fm : firmMandiIds) {
                firmSettings.findChargeRules(fm).forEach(r -> rules.put(r.getId(), r));
            }
            categories = byId(ledger.findCategories(firmId), ExpenseCategory::getId);
        }

        return new Names(mandiRefs,
                clientIds.isEmpty() ? Map.of() : byId(parties.findAllById(firmId, clientIds), Party::getId),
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
