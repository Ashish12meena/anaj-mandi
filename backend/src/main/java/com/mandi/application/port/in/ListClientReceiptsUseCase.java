package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ClientReceiptsQuery;
import com.mandi.application.port.in.dto.ClientReceiptListResult;

/** The client receipt register (PRD 19.2), one page, newest first. */
public interface ListClientReceiptsUseCase {

    ClientReceiptListResult list(ClientReceiptsQuery query);
}
