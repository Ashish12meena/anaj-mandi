package com.mandi.application.service.payment;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.GetFarmerPaymentUseCase;
import com.mandi.application.port.in.GetFarmerStatementUseCase;
import com.mandi.application.port.in.ListFarmerOpenBillsUseCase;
import com.mandi.application.port.in.ListFarmerPaymentsUseCase;
import com.mandi.application.port.in.dto.FarmerOpenBillsQuery;
import com.mandi.application.port.in.dto.FarmerOpenBillsResult;
import com.mandi.application.port.in.dto.FarmerPaymentListResult;
import com.mandi.application.port.in.dto.FarmerPaymentQuery;
import com.mandi.application.port.in.dto.FarmerPaymentResult;
import com.mandi.application.port.in.dto.FarmerPaymentsQuery;
import com.mandi.application.port.in.dto.FarmerStatementQuery;
import com.mandi.application.port.in.dto.FarmerStatementResult;
import com.mandi.application.port.out.DeductionRepositoryPort;
import com.mandi.application.port.out.JournalRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.OpeningBalanceRepositoryPort;
import com.mandi.application.port.out.PartyLedgerLine;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.PaymentPage;
import com.mandi.application.port.out.PaymentSearchCriteria;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.service.export.ExportRows;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.money.FarmerAdjustmentRequest;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.opening.OpeningBalanceEntry;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.Permission;

/**
 * Reading farmer payments (PRD 12, 19.2), the bills still owed to farmers, and a farmer's ledger
 * (PRD 10.2). Each action needs its permission.
 */
@Service
class FarmerPaymentQueryService implements ListFarmerPaymentsUseCase, GetFarmerPaymentUseCase,
        ListFarmerOpenBillsUseCase, GetFarmerStatementUseCase {

    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 200;

    private final MoneyRepositoryPort money;
    private final PartyRepositoryPort parties;
    private final LedgerRepositoryPort ledger;
    private final JournalRepositoryPort journal;
    private final PurchaseRepositoryPort purchases;
    private final OpeningBalanceRepositoryPort openings;
    private final DeductionRepositoryPort deductions;
    private final FarmerBills bills;
    private final FarmerPaymentViews views;
    private final FirmAccess access;

    FarmerPaymentQueryService(MoneyRepositoryPort money, PartyRepositoryPort parties, LedgerRepositoryPort ledger,
                              JournalRepositoryPort journal, PurchaseRepositoryPort purchases,
                              OpeningBalanceRepositoryPort openings, DeductionRepositoryPort deductions, FarmerBills bills,
                              FarmerPaymentViews views, FirmAccess access) {
        this.money = money;
        this.parties = parties;
        this.ledger = ledger;
        this.journal = journal;
        this.purchases = purchases;
        this.openings = openings;
        this.deductions = deductions;
        this.bills = bills;
        this.views = views;
        this.access = access;
    }

    @Override
    @Transactional(readOnly = true)
    public FarmerPaymentListResult list(FarmerPaymentsQuery q) {
        Long firmId = q.firmId();
        access.require(firmId, q.actorUserId(), Permission.FARMER_PAYMENT_VIEW);
        if (q.export()) {
            access.require(firmId, q.actorUserId(), Permission.REPORT_EXPORT);
        }
        int page = q.export() || q.page() == null || q.page() < 1 ? 1 : q.page();
        int size = q.export() ? ExportRows.MAX
                : q.size() == null || q.size() < 1 ? DEFAULT_PAGE_SIZE : Math.min(q.size(), MAX_PAGE_SIZE);
        BigDecimal none = BigDecimal.ZERO.setScale(2);

        // A filter on something the firm does not have matches nothing.
        Optional<Long> farmerId = q.farmerId() == null ? Optional.empty()
                : parties.find(firmId, PartyType.FARMER, q.farmerId()).map(Party::getId);
        Optional<Long> accountId = q.moneyAccountId() == null ? Optional.empty()
                : ledger.findMoneyAccount(firmId, q.moneyAccountId()).map(MoneyAccount::getId);
        if ((q.farmerId() != null && farmerId.isEmpty()) || (q.moneyAccountId() != null && accountId.isEmpty())) {
            return new FarmerPaymentListResult(List.of(), 0, page, size, none);
        }
        String search = q.search() == null || q.search().isBlank() ? null : q.search().strip();
        PaymentPage found = money.searchPayments(firmId, new PaymentSearchCriteria(PaymentKind.FARMER_PAYMENT, q.from(),
                q.to(), farmerId.orElse(null), search, accountId.orElse(null), q.mode(), q.status(), page - 1, size));
        if (q.export()) {
            ExportRows.check(found.total());
        }
        return new FarmerPaymentListResult(views.all(firmId, found.items()), found.total(), page, size,
                found.activeAmount().setScale(2));
    }

    @Override
    @Transactional(readOnly = true)
    public FarmerPaymentResult get(FarmerPaymentQuery q) {
        access.require(q.firmId(), q.actorUserId(), Permission.FARMER_PAYMENT_VIEW);
        Payment p = money.findPayment(q.firmId(), PaymentKind.FARMER_PAYMENT, q.paymentId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PAYMENT_NOT_FOUND));
        return views.one(q.firmId(), p);
    }

    @Override
    @Transactional(readOnly = true)
    public FarmerOpenBillsResult list(FarmerOpenBillsQuery q) {
        Long firmId = q.firmId();
        access.requireAny(firmId, q.actorUserId(), Permission.FARMER_PAYMENT_VIEW, Permission.FARMER_VIEW);
        Long farmerId = null;
        if (q.farmerId() != null) {
            farmerId = parties.find(firmId, PartyType.FARMER, q.farmerId()).map(Party::getId)
                    .orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
        }
        List<FarmerBills.Bill> open = bills.open(firmId, farmerId);
        Map<Long, Party> farmers = parties.findAllById(firmId, open.stream().map(FarmerBills.Bill::farmerId).distinct().toList())
                .stream().collect(Collectors.toMap(Party::getId, Function.identity()));
        return new FarmerOpenBillsResult(open.stream().map(b -> {
            Party f = farmers.get(b.farmerId());
            return new FarmerOpenBillsResult.Bill(b.publicId(), b.kind(), b.ref(), b.lotRef(), b.date(), b.amount(), b.paid().setScale(2),
                    b.outstanding().setScale(2), new FarmerPaymentResult.Farmer(f.getPublicId(), f.getName(), f.getVillageCity()));
        }).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public FarmerStatementResult get(FarmerStatementQuery q) {
        Long firmId = q.firmId();
        access.requireAny(firmId, q.actorUserId(), Permission.FARMER_STATEMENT, Permission.REPORT_PARTY_LEDGER);
        Party farmer = parties.find(firmId, PartyType.FARMER, q.farmerId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
        List<PartyLedgerLine> lines = journal.findPartyLines(firmId, farmer.getId());

        Map<Long, Purchase> bought = purchases.findAllById(firmId, sources(lines, JournalSourceType.PURCHASE)).stream()
                .collect(Collectors.toMap(Purchase::getId, Function.identity()));
        Map<Long, Payment> paid = money.findPayments(firmId, sources(lines, JournalSourceType.PAYMENT)).stream()
                .collect(Collectors.toMap(Payment::getId, Function.identity()));
        Map<Long, OpeningBalanceEntry> opening = openings.findAllById(firmId,
                sources(lines, JournalSourceType.OPENING_BALANCE_ENTRY)).stream()
                .collect(Collectors.toMap(OpeningBalanceEntry::getId, Function.identity()));
        Map<Long, FarmerAdjustmentRequest> deducted = deductions.findAllById(firmId,
                sources(lines, JournalSourceType.FARMER_ADJUSTMENT_REQUEST)).stream()
                .collect(Collectors.toMap(FarmerAdjustmentRequest::getId, Function.identity()));

        List<FarmerStatementResult.Entry> entries = new ArrayList<>();
        BigDecimal balance = BigDecimal.ZERO;
        for (PartyLedgerLine l : lines) {
            BigDecimal change = l.credit().subtract(l.debit());
            balance = balance.add(change);
            String ref = null;
            String lotRef = null;
            UUID sourceId = null;
            switch (l.sourceType()) {
                case PURCHASE -> {
                    Purchase p = bought.get(l.sourceId());
                    ref = p == null ? null : p.getPurchaseNo();
                    lotRef = p == null ? null : p.getLotRef();
                    sourceId = p == null ? null : p.getPublicId();
                }
                case PAYMENT -> {
                    Payment p = paid.get(l.sourceId());
                    ref = p == null ? null : p.getVoucherNo();
                    sourceId = p == null ? null : p.getPublicId();
                }
                case OPENING_BALANCE_ENTRY -> {
                    OpeningBalanceEntry e = opening.get(l.sourceId());
                    ref = e == null ? null : e.getNotes();
                    sourceId = e == null ? null : e.getPublicId();
                }
                case FARMER_ADJUSTMENT_REQUEST -> {
                    FarmerAdjustmentRequest r = deducted.get(l.sourceId());
                    ref = r == null ? null : r.getReason();
                    sourceId = r == null ? null : r.getPublicId();
                }
                default -> {
                    // Nothing else posts to a farmer.
                }
            }
            entries.add(new FarmerStatementResult.Entry(l.entryDate(), l.sourceType(), l.reversal(), ref, lotRef, sourceId,
                    change.setScale(2)));
        }
        return new FarmerStatementResult(farmer.getPublicId(), balance.setScale(2), entries);
    }

    private static List<Long> sources(List<PartyLedgerLine> lines, JournalSourceType type) {
        return lines.stream().filter(l -> l.sourceType() == type).map(PartyLedgerLine::sourceId)
                .filter(Objects::nonNull).distinct().toList();
    }
}
