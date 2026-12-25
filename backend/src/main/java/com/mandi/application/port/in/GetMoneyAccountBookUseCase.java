package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.MoneyAccountBookQuery;
import com.mandi.application.port.in.dto.MoneyAccountBookResult;

/** A cash or bank book for a period (PRD 17.2). Each action needs its permission. */
public interface GetMoneyAccountBookUseCase {

    MoneyAccountBookResult get(MoneyAccountBookQuery query);
}
