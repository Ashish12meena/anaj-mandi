package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.BagCorrectionResult;
import com.mandi.application.port.in.dto.CancelBagCorrectionCommand;

/** Cancel a bag count correction with a reason: the difference it made is taken back (PRD 20.3). */
public interface CancelBagCorrectionUseCase {

    BagCorrectionResult cancel(CancelBagCorrectionCommand command);
}
