package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.FarmerStatementQuery;
import com.mandi.application.port.in.dto.FarmerStatementResult;

/** A farmer's ledger: every entry that changed their balance (PRD 10.2). */
public interface GetFarmerStatementUseCase {

    FarmerStatementResult get(FarmerStatementQuery query);
}
