package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.LockStatusResult;
import com.mandi.application.port.in.dto.SetLockDateCommand;

/** Lock the books up to a date, or move the lock earlier (unlock, with a reason). Owner only (PRD 20.4). */
public interface SetLockDateUseCase {

    LockStatusResult set(SetLockDateCommand command);
}
