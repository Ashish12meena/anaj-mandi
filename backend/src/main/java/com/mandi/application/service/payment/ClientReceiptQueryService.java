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

import com.mandi.application.port.in.GetClientReceiptUseCase;
import com.mandi.application.port.in.GetClientStatementUseCase;
import com.mandi.application.port.in.ListClientOpenBillsUseCase;
import com.mandi.application.port.in.ListClientReceiptsUseCase;
import com.mandi.application.port.in.dto.ClientOpenBillsQuery;
import com.mandi.application.port.in.dto.ClientOpenBillsResult;
import com.mandi.application.port.in.dto.ClientReceiptListResult;
import com.mandi.application.port.in.dto.ClientReceiptQuery;
import com.mandi.application.port.in.dto.ClientReceiptResult;
import com.mandi.application.port.in.dto.ClientReceiptsQuery;
import com.mandi.application.port.in.dto.ClientStatementQuery;
import com.mandi.application.port.in.dto.ClientStatementResult;
import com.mandi.application.port.in.dto.FarmerStatementResult;
import com.mandi.application.port.out.JournalRepositoryPort;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.OpeningBalanceRepositoryPort;
import com.mandi.application.port.out.PartyLedgerLine;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.PaymentPage;
import com.mandi.application.port.out.PaymentSearchCriteria;
import com.mandi.application.port.out.SaleRepositoryPort;
import com.mandi.application.service.export.ExportRows;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.opening.OpeningBalanceEntry;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.Permission;

/**
 * Reading client receipts (PRD 14.6, 19.2), the bills clients still owe, and a client's ledger. Any
 * member of the firm reads them. The twin of {@link FarmerPaymentQueryService}.
 */
@Service
class ClientReceiptQueryService implements ListClientReceiptsUseCase, GetClientReceiptUseCase,
        ListClientOpenBillsUseCase, GetClientStatementUseCase {

    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 200;

    private final MoneyRepositoryPort money;
    private final PartyRepositoryPort parties;
    private final LedgerRepositoryPort ledger;
    private final JournalRepositoryPort journal;
    private final SaleRepositoryPort sales;
    private final OpeningBalanceRepositoryPort openings;
    private final ClientBills bills;
    private final ClientReceiptViews views;
    private final FirmAccess access;

    ClientReceiptQueryService(MoneyRepositoryPort money, PartyRepositoryPort parties, LedgerRepositoryPort ledger,
                              JournalRepositoryPort journal, SaleRepositoryPort sales,
                              OpeningBalanceRepositoryPort openings, ClientBills bills, ClientReceiptViews views,
                              FirmAccess access) {
        this.money = money;
        this.parties = parties;
        this.ledger = ledger;
        this.journal = journal;
        this.sales = sales;
        this.openings = openings;
        this.bills = bills;
        this.views = views;
        this.access = access;
    }

    @Override
    @Transactional(readOnly = true)
    public ClientReceiptListResult list(ClientReceiptsQuery q) {
        Long firmId = q.firmId();
        access.require(firmId, q.actorUserId(), Permission.CLIENT_RECEIPT_VIEW);
        if (q.export()) {
            access.require(firmId, q.actorUserId(), Permission.REPORT_EXPORT);
        }
        int page = q.export() || q.page() == null || q.page() < 1 ? 1 : q.page();
        int size = q.export() ? ExportRows.MAX
                : q.size() == null || q.size() < 1 ? DEFAULT_PAGE_SIZE : Math.min(q.size(), MAX_PAGE_SIZE);
        BigDecimal none = BigDecimal.ZERO.setScale(2);

        // A filter on something the firm does not have matches nothing.
        Optional<Long> clientId = q.clientId() == null ? Optional.empty()
                : parties.find(firmId, PartyType.CLIENT, q.clientId()).map(Party::getId);
        Optional<Long> accountId = q.moneyAccountId() == null ? Optional.empty()
                : ledger.findMoneyAccount(firmId, q.moneyAccountId()).map(MoneyAccount::getId);
        if ((q.clientId() != null && clientId.isEmpty()) || (q.moneyAccountId() != null && accountId.isEmpty())) {
            return new ClientReceiptListResult(List.of(), 0, page, size, none);
        }
        String search = q.search() == null || q.search().isBlank() ? null : q.search().strip();
        PaymentPage found = money.searchPayments(firmId, new PaymentSearchCriteria(PaymentKind.CLIENT_RECEIPT, q.from(),
                q.to(), clientId.orElse(null), search, accountId.orElse(null), q.mode(), q.status(), page - 1, size));
        if (q.export()) {
            ExportRows.check(found.total());
        }
        return new ClientReceiptListResult(views.all(firmId, found.items()), found.total(), page, size,
                found.activeAmount().setScale(2));
    }

    @Override
    @Transactional(readOnly = true)
    public ClientReceiptResult get(ClientReceiptQuery q) {
        access.require(q.firmId(), q.actorUserId(), Permission.CLIENT_RECEIPT_VIEW);
        Payment p = money.findPayment(q.firmId(), PaymentKind.CLIENT_RECEIPT, q.receiptId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.RECEIPT_NOT_FOUND));
        return views.one(q.firmId(), p);
    }

    @Override
    @Transactional(readOnly = true)
    public ClientOpenBillsResult list(ClientOpenBillsQuery q) {
        Long firmId = q.firmId();
        access.requireAny(firmId, q.actorUserId(), Permission.CLIENT_RECEIPT_VIEW, Permission.CLIENT_VIEW);
        Long clientId = null;
        if (q.clientId() != null) {
            clientId = parties.find(firmId, PartyType.CLIENT, q.clientId()).map(Party::getId)
                    .orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
        }
        List<ClientBills.Bill> open = bills.open(firmId, clientId);
        Map<Long, Party> clients = parties.findAllById(firmId, open.stream().map(ClientBills.Bill::clientId).distinct().toList())
                .stream().collect(Collectors.toMap(Party::getId, Function.identity()));
        return new ClientOpenBillsResult(open.stream().map(b -> {
            Party c = clients.get(b.clientId());
            return new ClientOpenBillsResult.Bill(b.publicId(), b.kind(), b.ref(), b.date(), b.amount(), b.paid().setScale(2),
                    b.outstanding().setScale(2), new ClientReceiptResult.Client(c.getPublicId(), c.getName(), c.getVillageCity()));
        }).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ClientStatementResult get(ClientStatementQuery q) {
        Long firmId = q.firmId();
        access.requireAny(firmId, q.actorUserId(), Permission.CLIENT_STATEMENT, Permission.REPORT_PARTY_LEDGER);
        Party client = parties.find(firmId, PartyType.CLIENT, q.clientId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
        List<PartyLedgerLine> lines = journal.findPartyLines(firmId, client.getId());

        Map<Long, Sale> sold = sales.findAllById(firmId, sources(lines, JournalSourceType.SALE)).stream()
                .collect(Collectors.toMap(Sale::getId, Function.identity()));
        Map<Long, Payment> received = money.findPayments(firmId, sources(lines, JournalSourceType.PAYMENT)).stream()
                .collect(Collectors.toMap(Payment::getId, Function.identity()));
        Map<Long, OpeningBalanceEntry> opening = openings.findAllById(firmId,
                sources(lines, JournalSourceType.OPENING_BALANCE_ENTRY)).stream()
                .collect(Collectors.toMap(OpeningBalanceEntry::getId, Function.identity()));

        List<FarmerStatementResult.Entry> entries = new ArrayList<>();
        BigDecimal balance = BigDecimal.ZERO;
        for (PartyLedgerLine l : lines) {
            BigDecimal change = l.debit().subtract(l.credit());   // a client owes the firm: debit side
            balance = balance.add(change);
            String ref = null;
            UUID sourceId = null;
            switch (l.sourceType()) {
                case SALE -> {
                    Sale s = sold.get(l.sourceId());
                    ref = s == null ? null : s.getSaleNo();
                    sourceId = s == null ? null : s.getPublicId();
                }
                case PAYMENT -> {
                    Payment p = received.get(l.sourceId());
                    ref = p == null ? null : p.getVoucherNo();
                    sourceId = p == null ? null : p.getPublicId();
                }
                case OPENING_BALANCE_ENTRY -> {
                    OpeningBalanceEntry e = opening.get(l.sourceId());
                    ref = e == null ? null : e.getNotes();
                    sourceId = e == null ? null : e.getPublicId();
                }
                default -> {
                    // Nothing else posts to a client today.
                }
            }
            entries.add(new FarmerStatementResult.Entry(l.entryDate(), l.sourceType(), l.reversal(), ref, null, sourceId,
                    change.setScale(2)));
        }
        return new ClientStatementResult(client.getPublicId(), balance.setScale(2), entries);
    }

    private static List<Long> sources(List<PartyLedgerLine> lines, JournalSourceType type) {
        return lines.stream().filter(l -> l.sourceType() == type).map(PartyLedgerLine::sourceId)
                .filter(Objects::nonNull).distinct().toList();
    }
}
