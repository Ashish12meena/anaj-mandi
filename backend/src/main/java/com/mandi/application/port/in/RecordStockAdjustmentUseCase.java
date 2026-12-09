package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.RecordStockAdjustmentCommand;
import com.mandi.application.port.in.dto.StockAdjustmentResult;

/** Correct a godown's stock up or down at its average cost: a stock gain or loss (PRD 11.5). Owner only. */
public interface RecordStockAdjustmentUseCase {

    StockAdjustmentResult record(RecordStockAdjustmentCommand command);
}
