package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.RecordClientReceiptCommand;
import com.mandi.application.port.in.dto.ClientReceiptResult;

/** Record money received from a client and apply it to their bills (PRD 14.6). */
public interface RecordClientReceiptUseCase {

    ClientReceiptResult record(RecordClientReceiptCommand command);
}
