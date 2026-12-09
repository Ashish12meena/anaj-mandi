package com.mandi.application.port.out;

import java.util.List;

/** One page of stock movements and how many match in all. */
public record StockMovementPage(List<StockMovementView> items, long total) {
}
