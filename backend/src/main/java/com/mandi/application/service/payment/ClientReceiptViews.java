package com.mandi.application.service.payment;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.mandi.application.port.in.dto.ClientReceiptResult;
import com.mandi.application.port.in.dto.FarmerPaymentResult;
import com.mandi.application.port.out.LedgerRepositoryPort;
import com.mandi.application.port.out.MoneyRepositoryPort;
import com.mandi.application.port.out.OpeningBalanceRepositoryPort;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.SaleRepositoryPort;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.money.PaymentAllocation;
import com.mandi.domain.entity.opening.OpeningBalanceEntry;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.sales.Sale;
import com.mandi.domain.enums.AllocationStatus;
import com.mandi.domain.enums.PaymentTargetType;

/** Client receipts as the screens show them, each with its client, account and the bills it settled. */
@Component
class ClientReceiptViews {

    private final MoneyRepositoryPort money;
    private final PartyRepositoryPort parties;
    private final LedgerRepositoryPort ledger;
    private final SaleRepositoryPort sales;
    private final OpeningBalanceRepositoryPort openings;

    ClientReceiptViews(MoneyRepositoryPort money, PartyRepositoryPort parties, LedgerRepositoryPort ledger,
                       SaleRepositoryPort sales, OpeningBalanceRepositoryPort openings) {
        this.money = money;
        this.parties = parties;
        this.ledger = ledger;
        this.sales = sales;
        this.openings = openings;
    }

    ClientReceiptResult one(long firmId, Payment receipt) {
        return all(firmId, List.of(receipt)).getFirst();
    }

    /** In the order given; a handful of queries for the whole list. */
    List<ClientReceiptResult> all(long firmId, List<Payment> receipts) {
        if (receipts.isEmpty()) {
            return List.of();
        }
        Map<Long, Party> clients = byId(parties.findAllById(firmId, ids(receipts, Payment::getPartyId)), Party::getId);
        Map<Long, MoneyAccount> accounts = byId(ledger.findMoneyAccounts(firmId), MoneyAccount::getId);
        Map<Long, List<PaymentAllocation>> allocations = money.findAllocations(firmId, ids(receipts, Payment::getId))
                .stream().collect(Collectors.groupingBy(PaymentAllocation::getPaymentId));
        List<PaymentAllocation> all = allocations.values().stream().flatMap(List::stream).toList();
        Map<Long, Sale> bills = byId(sales.findAllById(firmId, ids(all, PaymentAllocation::getSaleId)), Sale::getId);
        Map<Long, OpeningBalanceEntry> opening = byId(openings.findAllById(firmId,
                ids(all, PaymentAllocation::getOpeningBalanceEntryId)), OpeningBalanceEntry::getId);

        return receipts.stream().map(p -> {
            Party client = clients.get(p.getPartyId());
            MoneyAccount account = accounts.get(p.getMoneyAccountId());
            List<FarmerPaymentResult.Allocation> applied = allocations.getOrDefault(p.getId(), List.of()).stream()
                    .map(a -> allocation(a, bills, opening))
                    .toList();
            BigDecimal settled = applied.stream().filter(a -> a.status() == AllocationStatus.ACTIVE)
                    .map(FarmerPaymentResult.Allocation::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal advance = p.isActive() ? p.getAmount().subtract(settled) : BigDecimal.ZERO;
            return new ClientReceiptResult(p.getPublicId(), p.getVoucherNo(), p.getPaymentDate(),
                    client == null ? null : new ClientReceiptResult.Client(client.getPublicId(), client.getName(), client.getVillageCity()),
                    p.getAmount(),
                    account == null ? null : new FarmerPaymentResult.Account(account.getPublicId(), account.getName(), account.getType()),
                    p.getMode(), p.getReference(), p.getNotes(), p.getStatus(), settled.setScale(2), advance.setScale(2),
                    applied, p.getCreatedAt(), p.getCancelledAt(), p.getCancelReason());
        }).toList();
    }

    private static FarmerPaymentResult.Allocation allocation(PaymentAllocation a, Map<Long, Sale> bills,
                                                             Map<Long, OpeningBalanceEntry> opening) {
        if (a.getSaleId() != null) {
            Sale s = bills.get(a.getSaleId());
            return new FarmerPaymentResult.Allocation(s.getPublicId(), PaymentTargetType.SALE, s.getSaleNo(),
                    s.getSaleDate(), a.getAmount(), a.getStatus());
        }
        OpeningBalanceEntry e = opening.get(a.getOpeningBalanceEntryId());
        return new FarmerPaymentResult.Allocation(e.getPublicId(), PaymentTargetType.OPENING_BALANCE, null,
                e.getAsOfDate(), a.getAmount(), a.getStatus());
    }

    private static <T> List<Long> ids(Collection<T> items, Function<T, Long> id) {
        return items.stream().map(id).filter(Objects::nonNull).distinct().toList();
    }

    private static <T> Map<Long, T> byId(Collection<T> items, Function<T, Long> id) {
        return items.stream().collect(Collectors.toMap(id, Function.identity(), (a, b) -> a));
    }
}
