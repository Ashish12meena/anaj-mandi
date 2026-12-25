package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.RecordMoneyTransferCommand;
import com.mandi.application.port.in.dto.MoneyTransferResult;

/** Move money between two of the firm's cash and bank accounts (PRD 13.3). Each action needs its permission. */
public interface RecordMoneyTransferUseCase {

    MoneyTransferResult record(RecordMoneyTransferCommand command);
}
