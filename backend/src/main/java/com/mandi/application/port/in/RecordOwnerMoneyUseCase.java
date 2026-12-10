package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.RecordOwnerMoneyCommand;
import com.mandi.application.port.in.dto.OwnerMoneyResult;

/** Record money the owner adds to or withdraws from the firm (PRD 13.3). Owner only. */
public interface RecordOwnerMoneyUseCase {

    OwnerMoneyResult record(RecordOwnerMoneyCommand command);
}
