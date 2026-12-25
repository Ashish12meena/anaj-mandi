package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.OwnerMoneyQuery;
import com.mandi.application.port.in.dto.OwnerMoneyResult;

/** One owner money entry. Each action needs its permission. */
public interface GetOwnerMoneyUseCase {

    OwnerMoneyResult get(OwnerMoneyQuery query);
}
