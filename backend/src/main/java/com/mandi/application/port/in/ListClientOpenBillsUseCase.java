package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ClientOpenBillsQuery;
import com.mandi.application.port.in.dto.ClientOpenBillsResult;

/** Bills clients still owe, oldest first: what a receipt can settle (PRD 14.6). */
public interface ListClientOpenBillsUseCase {

    ClientOpenBillsResult list(ClientOpenBillsQuery query);
}
