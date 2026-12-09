package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ClientReceiptQuery;
import com.mandi.application.port.in.dto.ClientReceiptResult;

/** One client receipt with the bills it settled. */
public interface GetClientReceiptUseCase {

    ClientReceiptResult get(ClientReceiptQuery query);
}
