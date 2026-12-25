package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.BagCorrectionResult;
import com.mandi.application.port.in.dto.RecordBagCorrectionCommand;

/** Set a godown's bag count to the full bags counted, today; weight, value and books stay (PRD 11.5). */
public interface RecordBagCorrectionUseCase {

    BagCorrectionResult record(RecordBagCorrectionCommand command);
}
