package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.CropListResult;
import com.mandi.application.port.in.dto.CropsQuery;

/** Active system crops and the firm's own crops, with the firm's bag weights (PRD 5.7, 6). Any member. */
public interface ListCropsUseCase {

    CropListResult list(CropsQuery query);
}
