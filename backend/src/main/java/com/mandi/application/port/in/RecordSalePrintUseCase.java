package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.PrintSaleCommand;

/** Log a print or reprint of the sale bill (PRD 10.3). */
public interface RecordSalePrintUseCase {
    void printed(PrintSaleCommand command);
}
