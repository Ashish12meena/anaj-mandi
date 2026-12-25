package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.StandardUpdateQuery;
import com.mandi.application.port.in.dto.StandardUpdateResult;

/** Preview the standard settings update. */
public interface GetStandardUpdateUseCase {

    StandardUpdateResult get(StandardUpdateQuery query);
}
