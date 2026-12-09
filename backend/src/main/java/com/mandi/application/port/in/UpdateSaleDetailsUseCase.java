package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SaleResult;
import com.mandi.application.port.in.dto.UpdateSaleDetailsCommand;

/** Change the record-only details of a confirmed sale: vehicle, client's reference, notes. */
public interface UpdateSaleDetailsUseCase {
    SaleResult update(UpdateSaleDetailsCommand command);
}
