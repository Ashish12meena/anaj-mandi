package com.mandi.application.service.opening;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.AddOpeningBalanceUseCase;
import com.mandi.application.port.in.CancelOpeningBalanceUseCase;
import com.mandi.application.port.in.GetOpeningBalancesUseCase;
import com.mandi.application.port.in.dto.AddOpeningBalanceCommand;
import com.mandi.application.port.in.dto.CancelOpeningBalanceCommand;
import com.mandi.application.port.in.dto.OpeningBalanceResult;
import com.mandi.application.port.in.dto.OpeningBalancesQuery;
import com.mandi.application.port.in.dto.OpeningBalancesResult;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.CropView;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.OpeningBalanceRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.application.service.ledger.JournalPoster;
import com.mandi.application.service.period.PeriodGuard;
import com.mandi.application.service.stock.StockLedger;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.ledger.ExpenseCategory;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.opening.OpeningBalanceEntry;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MovementType;
import com.mandi.domain.enums.OpeningEntryType;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.enums.RecordStatus;
import com.mandi.domain.enums.StockSourceType;

/**
 * Opening balances (PRD 16, Data Model 7.11 and 8.3). Any member sees them; only an owner adds or
 * cancels, and only while the go-live date is not locked (DATE_LOCKED).
 *
 * <ul>
 *   <li>Every entry is dated on the go-live date, even when added later (a forgotten farmer).</li>
 *   <li>One active entry per cash/bank account and per godown + crop; farmers, clients and unpaid
 *       expenses may have several (OPENING_ALREADY_ENTERED).</li>
 *   <li>Each entry posts against Opening balance equity. Stock also comes in through the stock ledger
 *       at its cost per kg.</li>
 *   <li>A wrong entry is cancelled and entered again, never edited. Cancelling posts the mirror
 *       entry, takes the stock back out (refused when it is no longer in the godown), and releases any
 *       payments that settled it, so they become advances again.</li>
 * </ul>
 */
@Service
class OpeningBalanceService implements GetOpeningBalancesUseCase, AddOpeningBalanceUseCase, CancelOpeningBalanceUseCase {

    private static final String ENTITY = "opening_balance_entry";
    private static final String NARRATION = "Opening balance";
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private static final BigDecimal MAX_QUANTITY = new BigDecimal("99999999999.999");

    private final OpeningBalanceRepositoryPort openings;
    private final FirmRepositoryPort firms;
    private final LedgerRepositoryPort ledger;
    private final PartyRepositoryPort parties;
    private final GodownRepositoryPort godowns;
    private final CropRepositoryPort crops;
    private final FirmAccess access;
    private final PeriodGuard periods;
    private final JournalPoster journal;
    private final StockLedger stock;
    private final AuditRecorder audit;
    private final Clock clock;

    OpeningBalanceService(OpeningBalanceRepositoryPort openings, FirmRepositoryPort firms, LedgerRepositoryPort ledger,
                          PartyRepositoryPort parties, GodownRepositoryPort godowns, CropRepositoryPort crops,
                          FirmAccess access, PeriodGuard periods, JournalPoster journal, StockLedger stock,
                          AuditRecorder audit, Clock clock) {
        this.openings = openings;
        this.firms = firms;
        this.ledger = ledger;
        this.parties = parties;
        this.godowns = godowns;
        this.crops = crops;
        this.access = access;
        this.periods = periods;
        this.journal = journal;
        this.stock = stock;
        this.audit = audit;
        this.clock = clock;
    }

    // ---- reading ---------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public OpeningBalancesResult get(OpeningBalancesQuery query) {
        Long firmId = query.firmId();
        MembershipRole role = access.roleOf(firmId, query.actorUserId());
        Firm firm = firms.findFirm(firmId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
        Names names = names(firmId, openings.findAll(firmId));
        List<OpeningBalanceResult> entries = names.entries().stream().map(e -> toResult(e, names)).toList();
        List<OpeningBalancesResult.Category> categories = ledger.findCategories(firmId).stream()
                .map(c -> new OpeningBalancesResult.Category(c.getPublicId(), c.getNameEn(), c.getNameHi(),
                        c.getSystemKey(), c.isActive()))
                .toList();
        return new OpeningBalancesResult(role, firm.getGoLiveDate(), firm.getLockDate(),
                !periods.isLocked(firmId, firm.getGoLiveDate()), entries, categories);
    }

    // ---- adding ----------------------------------------------------------------

    @Override
    @Transactional
    public OpeningBalanceResult add(AddOpeningBalanceCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.requireOwner(firmId, actor);
        // One at a time per firm, so "one entry per account / godown + crop" holds.
        Firm firm = firms.lockFirm(firmId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
        periods.requireOpen(firmId, firm.getGoLiveDate());
        checkFields(c);

        OpeningBalanceEntry entry = new OpeningBalanceEntry();
        entry.setFirmId(firmId);
        entry.setAsOfDate(firm.getGoLiveDate());
        entry.setEntryType(require(c.type(), "type"));
        entry.setNotes(tidy(c.notes()));
        entry.setCreatedBy(actor);

        LedgerAccount equity = system(firmId, "opening_balance_equity");
        List<JournalPoster.Line> lines;
        switch (c.type()) {
            case MONEY_ACCOUNT -> {
                MoneyAccount account = ledger.findMoneyAccount(firmId, require(c.moneyAccountId(), "moneyAccountId"))
                        .orElseThrow(() -> ApiException.of(MandiErrorCode.MONEY_ACCOUNT_NOT_FOUND));
                BigDecimal amount = amount(c.amount(), false);
                if (openings.hasActiveForMoneyAccount(firmId, account.getId())) {
                    throw ApiException.of(MandiErrorCode.OPENING_ALREADY_ENTERED);
                }
                entry.setMoneyAccountId(account.getId());
                entry.setAmount(amount);
                lines = pair(account.getLedgerAccountId(), null, equity.getId(), null, amount);
            }
            case FARMER, CLIENT -> {
                PartyType type = c.type() == OpeningEntryType.FARMER ? PartyType.FARMER : PartyType.CLIENT;
                Party party = parties.find(firmId, type, require(c.partyId(), "partyId"))
                        .orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
                BigDecimal amount = amount(c.amount(), false);
                entry.setPartyId(party.getId());
                entry.setAmount(amount);
                lines = type == PartyType.FARMER
                        // + the firm owes the farmer: Dr equity, Cr Farmer payable
                        ? pair(equity.getId(), null, system(firmId, JournalPoster.FARMER_PAYABLE).getId(), party.getId(), amount)
                        // + the client owes the firm: Dr Client receivable, Cr equity
                        : pair(system(firmId, JournalPoster.CLIENT_RECEIVABLE).getId(), party.getId(), equity.getId(), null, amount);
            }
            case STOCK -> {
                Godown godown = godowns.find(firmId, require(c.godownId(), "godownId"))
                        .orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
                if (!godown.isActive()) {
                    throw ApiException.of(MandiErrorCode.GODOWN_INACTIVE);
                }
                CropView crop = crops.findForFirm(firmId, require(c.cropId(), "cropId"))
                        .orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
                BigDecimal quantity = quantity(c.quantityKg());
                BigDecimal cost = cost(c.costPerKg());
                if (c.bagCount() != null && c.bagCount() < 0) {
                    throw invalid("bagCount", FieldErrorCode.OUT_OF_RANGE, "Bags cannot be less than zero.");
                }
                BigDecimal value = StockLedger.value(quantity, cost);
                if (value.signum() <= 0 || value.compareTo(MAX_AMOUNT) > 0) {
                    throw invalid("costPerKg", FieldErrorCode.OUT_OF_RANGE, "The stock value must be more than zero.");
                }
                if (openings.hasActiveForStock(firmId, godown.getId(), crop.cropId())) {
                    throw ApiException.of(MandiErrorCode.OPENING_ALREADY_ENTERED);
                }
                entry.setGodownId(godown.getId());
                entry.setCropId(crop.cropId());
                entry.setQuantityKg(quantity);
                entry.setBagCount(c.bagCount());
                entry.setCostPerKg(cost);
                entry.setAmount(value);
                lines = pair(system(firmId, "stock").getId(), null, equity.getId(), null, value);
            }
            case UNPAID_EXPENSE -> {
                ExpenseCategory category = ledger.findCategory(firmId, require(c.expenseCategoryId(), "expenseCategoryId"))
                        .orElseThrow(() -> ApiException.of(MandiErrorCode.EXPENSE_CATEGORY_NOT_FOUND));
                BigDecimal amount = amount(c.amount(), true);
                entry.setExpenseCategoryId(category.getId());
                entry.setPayeeName(tidy(c.payeeName()));
                entry.setAmount(amount);
                lines = pair(equity.getId(), null, system(firmId, "expenses_payable").getId(), null, amount);
            }
            default -> throw new IllegalStateException("Unknown opening type " + c.type());
        }

        entry = openings.save(entry);
        journal.post(firmId, entry.getAsOfDate(), JournalSourceType.OPENING_BALANCE_ENTRY, entry.getId(), NARRATION,
                actor, lines);
        if (entry.getEntryType() == OpeningEntryType.STOCK) {
            stock.stockIn(firmId, entry.getGodownId(), entry.getCropId(), entry.getAsOfDate(), MovementType.OPENING,
                    entry.getQuantityKg(), entry.getBagCount(), entry.getCostPerKg(),
                    StockSourceType.OPENING_BALANCE_ENTRY, entry.getId(), actor);
        }
        periods.recordedChange(firmId, entry.getAsOfDate());
        Names names = names(firmId, List.of(entry));
        audit.record(firmId, actor, ENTITY, entry.getId(), AuditAction.CREATE, null, snapshot(entry, names), null);
        return toResult(entry, names);
    }

    // ---- cancelling ------------------------------------------------------------

    @Override
    @Transactional
    public OpeningBalanceResult cancel(CancelOpeningBalanceCommand c) {
        Long firmId = c.firmId();
        Long actor = c.actorUserId();
        access.requireOwner(firmId, actor);
        OpeningBalanceEntry entry = openings.findForUpdate(firmId, c.entryId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.OPENING_NOT_FOUND));
        if (entry.getStatus() != RecordStatus.ACTIVE) {
            throw ApiException.of(MandiErrorCode.OPENING_ALREADY_CANCELLED);
        }
        periods.requireOpen(firmId, entry.getAsOfDate());
        String reason = tidy(c.reason());
        if (reason == null) {
            throw invalid("reason", FieldErrorCode.REQUIRED, "Give a reason for cancelling.");
        }

        if (entry.getEntryType() == OpeningEntryType.STOCK) {
            stock.reverse(firmId, StockSourceType.OPENING_BALANCE_ENTRY, entry.getId(), actor);
        }
        journal.reverse(firmId, JournalSourceType.OPENING_BALANCE_ENTRY, entry.getId(), "Cancelled: " + reason, actor);
        openings.releaseAllocations(firmId, entry.getId(), actor, clock.instant());

        Names names = names(firmId, List.of(entry));
        Map<String, Object> before = snapshot(entry, names);
        entry.setStatus(RecordStatus.CANCELLED);
        entry.setCancelledBy(actor);
        entry.setCancelledAt(clock.instant());
        entry.setCancelReason(reason);
        entry.setUpdatedBy(actor);
        entry = openings.save(entry);
        periods.recordedChange(firmId, entry.getAsOfDate());
        audit.record(firmId, actor, ENTITY, entry.getId(), AuditAction.CANCEL, before, Map.of("status", "cancelled"),
                reason);
        return toResult(entry, names);
    }

    // ---- postings --------------------------------------------------------------

    /**
     * Dr {@code debitAccount}, Cr {@code creditAccount} for a positive amount; the other way round
     * for a negative one (an advance, or an overdrawn bank).
     */
    private static List<JournalPoster.Line> pair(long debitAccount, Long debitParty, long creditAccount, Long creditParty,
                                                 BigDecimal amount) {
        BigDecimal value = amount.abs();
        return amount.signum() > 0
                ? List.of(JournalPoster.Line.debit(debitAccount, debitParty, value),
                        JournalPoster.Line.credit(creditAccount, creditParty, value))
                : List.of(JournalPoster.Line.debit(creditAccount, creditParty, value),
                        JournalPoster.Line.credit(debitAccount, debitParty, value));
    }

    private LedgerAccount system(long firmId, String key) {
        return ledger.findSystemAccount(firmId, key)
                .orElseThrow(() -> new IllegalStateException("Firm " + firmId + " has no " + key + " account"));
    }

    // ---- input -----------------------------------------------------------------

    /**
     * Every missing or badly formed field of the entry's type in one VALIDATION_FAILED, before any
     * lookup, so the dialog can mark them all at once. The checks below then only see good input.
     */
    private static void checkFields(AddOpeningBalanceCommand c) {
        List<FieldViolation> problems = new ArrayList<>();
        Consumer<Runnable> check = rule -> {
            try {
                rule.run();
            } catch (ApiException e) {
                problems.addAll(e.violations());
            }
        };
        check.accept(() -> require(c.type(), "type"));
        if (c.type() != null) {
            switch (c.type()) {
                case MONEY_ACCOUNT -> {
                    check.accept(() -> require(c.moneyAccountId(), "moneyAccountId"));
                    check.accept(() -> amount(c.amount(), false));
                }
                case FARMER, CLIENT -> {
                    check.accept(() -> require(c.partyId(), "partyId"));
                    check.accept(() -> amount(c.amount(), false));
                }
                case STOCK -> {
                    check.accept(() -> require(c.godownId(), "godownId"));
                    check.accept(() -> require(c.cropId(), "cropId"));
                    check.accept(() -> quantity(c.quantityKg()));
                    check.accept(() -> cost(c.costPerKg()));
                    if (c.bagCount() != null && c.bagCount() < 0) {
                        problems.add(new FieldViolation("bagCount", FieldErrorCode.OUT_OF_RANGE, "Bags cannot be less than zero."));
                    }
                }
                case UNPAID_EXPENSE -> {
                    check.accept(() -> require(c.expenseCategoryId(), "expenseCategoryId"));
                    check.accept(() -> amount(c.amount(), true));
                }
                default -> { }
            }
        }
        if (!problems.isEmpty()) {
            throw ApiException.invalid(problems);
        }
    }

    private static <T> T require(T value, String field) {
        if (value == null) {
            throw invalid(field, FieldErrorCode.REQUIRED, "This is required.");
        }
        return value;
    }

    /** Rupees and paise, not zero; {@code positive} for amounts that cannot be an advance. */
    private static BigDecimal amount(BigDecimal amount, boolean positive) {
        require(amount, "amount");
        if (amount.stripTrailingZeros().scale() > 2) {
            throw invalid("amount", FieldErrorCode.INVALID_FORMAT, "Enter rupees and paise (at most 2 decimals).");
        }
        if (amount.signum() == 0 || (positive && amount.signum() < 0) || amount.abs().compareTo(MAX_AMOUNT) > 0) {
            throw invalid("amount", FieldErrorCode.OUT_OF_RANGE, "Enter an amount other than zero.");
        }
        return amount.setScale(2);
    }

    private static BigDecimal quantity(BigDecimal quantity) {
        require(quantity, "quantityKg");
        if (quantity.stripTrailingZeros().scale() > 3) {
            throw invalid("quantityKg", FieldErrorCode.INVALID_FORMAT, "Enter kg with at most 3 decimals.");
        }
        if (quantity.signum() <= 0 || quantity.compareTo(MAX_QUANTITY) > 0) {
            throw invalid("quantityKg", FieldErrorCode.OUT_OF_RANGE, "Enter a quantity above zero.");
        }
        return quantity.setScale(3);
    }

    private static BigDecimal cost(BigDecimal cost) {
        require(cost, "costPerKg");
        if (cost.stripTrailingZeros().scale() > 4) {
            throw invalid("costPerKg", FieldErrorCode.INVALID_FORMAT, "Enter the cost per kg with at most 4 decimals.");
        }
        if (cost.signum() <= 0 || cost.compareTo(MAX_AMOUNT) > 0) {
            throw invalid("costPerKg", FieldErrorCode.OUT_OF_RANGE, "Enter a cost per kg above zero.");
        }
        return cost.setScale(4);
    }

    private static ApiException invalid(String field, FieldErrorCode code, String message) {
        return ApiException.invalid(List.of(new FieldViolation(field, code, message)));
    }

    private static String tidy(String text) {
        if (text == null) {
            return null;
        }
        String t = text.strip().replaceAll("\\s+", " ");
        return t.isEmpty() ? null : t;
    }

    // ---- output ----------------------------------------------------------------

    /** The entries and the names of everything they point at, read once. */
    private record Names(List<OpeningBalanceEntry> entries, Map<Long, MoneyAccount> accounts, Map<Long, Party> parties,
                         Map<Long, Godown> godowns, Map<Long, Crop> crops, Map<Long, ExpenseCategory> categories,
                         Map<Long, Boolean> stockShort) {
    }

    private Names names(long firmId, List<OpeningBalanceEntry> entries) {
        Map<Long, Party> partyMap = Stream.of(PartyType.FARMER, PartyType.CLIENT)
                .flatMap(t -> parties.findAll(firmId, t).stream())
                .collect(Collectors.toMap(Party::getId, Function.identity()));
        List<Long> cropIds = entries.stream().map(OpeningBalanceEntry::getCropId).filter(Objects::nonNull).distinct().toList();
        Map<Long, Boolean> stockShort = new LinkedHashMap<>();
        for (OpeningBalanceEntry e : entries) {
            if (e.getEntryType() == OpeningEntryType.STOCK && e.getStatus() == RecordStatus.ACTIVE && e.getId() != null) {
                stockShort.put(e.getId(), !stock.canReverse(firmId, StockSourceType.OPENING_BALANCE_ENTRY, e.getId()));
            }
        }
        return new Names(entries,
                byId(ledger.findMoneyAccounts(firmId), MoneyAccount::getId),
                partyMap,
                byId(godowns.findAll(firmId), Godown::getId),
                byId(cropIds.isEmpty() ? List.of() : crops.findAllById(cropIds), Crop::getId),
                byId(ledger.findCategories(firmId), ExpenseCategory::getId),
                stockShort);
    }

    private static <T> Map<Long, T> byId(List<T> items, Function<T, Long> id) {
        return items.stream().collect(Collectors.toMap(id, Function.identity()));
    }

    private static OpeningBalanceResult toResult(OpeningBalanceEntry e, Names n) {
        MoneyAccount account = e.getMoneyAccountId() == null ? null : n.accounts().get(e.getMoneyAccountId());
        Party party = e.getPartyId() == null ? null : n.parties().get(e.getPartyId());
        Godown godown = e.getGodownId() == null ? null : n.godowns().get(e.getGodownId());
        Crop crop = e.getCropId() == null ? null : n.crops().get(e.getCropId());
        ExpenseCategory category = e.getExpenseCategoryId() == null ? null : n.categories().get(e.getExpenseCategoryId());
        return new OpeningBalanceResult(e.getPublicId(), e.getEntryType(), e.getAsOfDate(), e.getAmount(), e.getStatus(),
                account == null ? null : account.getPublicId(), account == null ? null : account.getName(),
                party == null ? null : party.getPublicId(), party == null ? null : party.getName(),
                party == null ? null : party.getVillageCity(),
                godown == null ? null : godown.getPublicId(), godown == null ? null : godown.getName(),
                crop == null ? null : crop.getPublicId(), crop == null ? null : crop.getNameEn(),
                crop == null ? null : crop.getNameHi(),
                category == null ? null : category.getPublicId(), category == null ? null : category.getNameEn(),
                category == null ? null : category.getNameHi(), category == null ? null : category.getSystemKey(),
                e.getQuantityKg(), e.getBagCount(), e.getCostPerKg(), e.getPayeeName(), e.getNotes(), e.getCreatedAt(),
                e.getCancelledAt(), e.getCancelReason(), n.stockShort().getOrDefault(e.getId(), false));
    }

    private static Map<String, Object> snapshot(OpeningBalanceEntry e, Names n) {
        OpeningBalanceResult r = toResult(e, n);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("type", e.getEntryType().name());
        map.put("asOfDate", e.getAsOfDate().toString());
        map.put("amount", e.getAmount().toPlainString());
        putIf(map, "moneyAccount", r.moneyAccountName());
        putIf(map, "party", r.partyName());
        putIf(map, "godown", r.godownName());
        putIf(map, "crop", r.cropNameEn());
        putIf(map, "category", r.categoryNameEn());
        putIf(map, "quantityKg", e.getQuantityKg() == null ? null : e.getQuantityKg().toPlainString());
        putIf(map, "costPerKg", e.getCostPerKg() == null ? null : e.getCostPerKg().toPlainString());
        putIf(map, "bagCount", e.getBagCount());
        putIf(map, "payeeName", e.getPayeeName());
        putIf(map, "notes", e.getNotes());
        return map;
    }

    private static void putIf(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }
}
