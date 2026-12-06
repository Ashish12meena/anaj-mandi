package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.LockStatusQuery;
import com.mandi.application.port.in.dto.LockStatusResult;

/** The lock date, the firm's financial years with their open items, and the lock history (PRD 20.4). Any member. */
public interface GetLockStatusUseCase {

    LockStatusResult get(LockStatusQuery query);
}
