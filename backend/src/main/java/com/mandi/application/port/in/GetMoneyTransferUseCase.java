package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.MoneyTransferQuery;
import com.mandi.application.port.in.dto.MoneyTransferResult;

/** One transfer between cash and bank accounts. Any member. */
public interface GetMoneyTransferUseCase {

    MoneyTransferResult get(MoneyTransferQuery query);
}
