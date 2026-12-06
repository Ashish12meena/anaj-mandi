package com.mandi.application.port.in.dto;

import java.util.List;

/** Cash first, then banks, by name. */
public record MoneyAccountListResult(List<MoneyAccountResult> accounts) {
}
