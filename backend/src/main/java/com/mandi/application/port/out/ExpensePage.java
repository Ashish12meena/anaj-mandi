package com.mandi.application.port.out;

import java.math.BigDecimal;
import java.util.List;

import com.mandi.domain.entity.money.Expense;

/**
 * One page of expenses and, over everything that matches: how many, the total of the active ones
 * (cancelled expenses cost nothing), and the total and number of the active unpaid ones.
 */
public record ExpensePage(List<Expense> items, long total, BigDecimal activeAmount, BigDecimal unpaidAmount,
                          long unpaidCount) {
}
