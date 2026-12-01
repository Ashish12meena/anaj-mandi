package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.SystemInfoResult;

/** Application name, business time zone, today's business date and financial year. */
public interface GetSystemInfoUseCase {

    SystemInfoResult get();
}
