package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.MoneyTransferQuery;
import com.mandi.application.port.in.dto.MoneyTransferResult;

/** One transfer between cash and bank accounts. Each action needs its permission. */
public interface GetMoneyTransferUseCase {

    MoneyTransferResult get(MoneyTransferQuery query);
}
