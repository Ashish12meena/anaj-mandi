package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.MoneyAccountsQuery;
import com.mandi.application.port.in.dto.MoneyAccountListResult;

/** The firm's cash and bank accounts (PRD 13.2). Any member. */
public interface ListMoneyAccountsUseCase {

    MoneyAccountListResult list(MoneyAccountsQuery query);
}
