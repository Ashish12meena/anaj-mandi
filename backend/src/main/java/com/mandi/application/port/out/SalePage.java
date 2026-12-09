package com.mandi.application.port.out;

import java.util.List;

import com.mandi.domain.entity.sales.Sale;

/** One page of sales and how many match in all. */
public record SalePage(List<Sale> items, long total) {
}
