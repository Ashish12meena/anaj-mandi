package com.mandi.api.v1.money.dto.response;

import java.util.List;

/** Cash first, then banks, by name. */
public record MoneyAccountListResponse(List<MoneyAccountResponse> accounts) {
}
