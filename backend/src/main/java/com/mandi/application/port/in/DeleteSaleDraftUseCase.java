package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SaleRefCommand;

/** Delete a draft (its creator or an owner, PRD 20.2). */
public interface DeleteSaleDraftUseCase {
    void delete(SaleRefCommand command);
}
