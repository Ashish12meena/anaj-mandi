package com.mandi.application.port.in;

import java.util.List;

import com.mandi.application.port.in.dto.SupportedMandiResult;

/** The supported mandis a firm may choose (PRD 5.1), with the app default marked. */
public interface ListSupportedMandisUseCase {
    List<SupportedMandiResult> list();
}
