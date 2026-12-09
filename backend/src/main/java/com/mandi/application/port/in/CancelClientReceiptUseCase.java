package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CancelClientReceiptCommand;
import com.mandi.application.port.in.dto.ClientReceiptResult;

/** Cancel a client receipt with a reason: the client owes it again and the money is out (PRD 20.3). Owner only. */
public interface CancelClientReceiptUseCase {

    ClientReceiptResult cancel(CancelClientReceiptCommand command);
}
