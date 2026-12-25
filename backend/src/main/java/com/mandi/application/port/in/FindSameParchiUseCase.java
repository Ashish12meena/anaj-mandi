package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SameParchiQuery;
import com.mandi.application.port.in.dto.SameParchiResult;

/** A Boli Parchi No. already used on another purchase: a warning only, one parchi may be split into two bills. */
public interface FindSameParchiUseCase {

    SameParchiResult find(SameParchiQuery query);
}
