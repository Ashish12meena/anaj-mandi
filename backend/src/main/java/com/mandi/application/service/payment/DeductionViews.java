package com.mandi.application.service.payment;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.mandi.application.port.in.dto.DeductionResult;
import com.mandi.application.port.in.dto.FarmerPaymentResult;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.port.out.UserRepositoryPort;
import com.mandi.domain.entity.identity.User;
import com.mandi.domain.entity.money.FarmerAdjustmentRequest;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.purchase.Purchase;

/** Builds deduction results: the request with its farmer, purchase and people by name, in a few reads. */
@Component
class DeductionViews {

    private final PartyRepositoryPort parties;
    private final PurchaseRepositoryPort purchases;
    private final UserRepositoryPort users;

    DeductionViews(PartyRepositoryPort parties, PurchaseRepositoryPort purchases, UserRepositoryPort users) {
        this.parties = parties;
        this.purchases = purchases;
        this.users = users;
    }

    DeductionResult one(long firmId, FarmerAdjustmentRequest r) {
        return all(firmId, List.of(r)).getFirst();
    }

    List<DeductionResult> all(long firmId, Collection<FarmerAdjustmentRequest> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Set<Long> farmerIds = new HashSet<>();
        Set<Long> purchaseIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (FarmerAdjustmentRequest r : list) {
            farmerIds.add(r.getFarmerId());
            addIf(purchaseIds, r.getPurchaseId());
            addIf(userIds, r.getRequestedBy());
            addIf(userIds, r.getDecidedBy());
            addIf(userIds, r.getCancelledBy());
        }
        Map<Long, Party> farmers = byId(parties.findAllById(firmId, farmerIds), Party::getId);
        Map<Long, Purchase> bills = purchaseIds.isEmpty() ? Map.of() : byId(purchases.findAllById(firmId, purchaseIds), Purchase::getId);
        Map<Long, User> people = userIds.isEmpty() ? Map.of() : byId(users.findAllById(userIds), User::getId);
        return list.stream().map(r -> {
            Party f = farmers.get(r.getFarmerId());
            Purchase p = r.getPurchaseId() == null ? null : bills.get(r.getPurchaseId());
            return new DeductionResult(r.getPublicId(), r.getRequestDate(),
                    f == null ? null : new FarmerPaymentResult.Farmer(f.getPublicId(), f.getName(), f.getVillageCity()),
                    p == null ? null : new DeductionResult.Bill(p.getPublicId(), p.getPurchaseNo()),
                    r.getAmount(), r.getReason(), r.getStatus(), name(people, r.getRequestedBy()), r.getRequestedAt(),
                    name(people, r.getDecidedBy()), r.getDecidedAt(), r.getDecisionNote(), r.getEffectiveDate(),
                    name(people, r.getCancelledBy()), r.getCancelledAt(), r.getCancelReason());
        }).toList();
    }

    private static String name(Map<Long, User> people, Long id) {
        User u = id == null ? null : people.get(id);
        return u == null ? null : u.getName();
    }

    private static void addIf(Set<Long> ids, Long id) {
        if (id != null) {
            ids.add(id);
        }
    }

    private static <T> Map<Long, T> byId(Collection<T> items, Function<T, Long> id) {
        return items.stream().collect(Collectors.toMap(id, Function.identity()));
    }
}
