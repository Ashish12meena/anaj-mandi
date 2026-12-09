package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.RecordStockTransferCommand;
import com.mandi.application.port.in.dto.StockTransferResult;

/** Move a crop from one godown to another; its average cost moves with it (PRD 11.4). */
public interface RecordStockTransferUseCase {

    StockTransferResult record(RecordStockTransferCommand command);
}
