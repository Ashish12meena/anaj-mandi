package com.mandi.application.port.out;

import java.util.List;

import com.mandi.domain.entity.purchase.Purchase;

/** One page of purchases and how many match in all. */
public record PurchasePage(List<Purchase> items, long total) {
}
