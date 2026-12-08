package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PrintPurchaseCommand;

/** A purchase bill was printed (PRD 10.3: reprints are logged). */
public interface RecordPurchasePrintUseCase {

    void printed(PrintPurchaseCommand command);
}
