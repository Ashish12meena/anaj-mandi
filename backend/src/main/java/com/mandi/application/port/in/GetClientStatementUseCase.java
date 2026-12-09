package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ClientStatementQuery;
import com.mandi.application.port.in.dto.ClientStatementResult;

/** A client's ledger: every entry that changed their balance (PRD 14.6). */
public interface GetClientStatementUseCase {

    ClientStatementResult get(ClientStatementQuery query);
}
