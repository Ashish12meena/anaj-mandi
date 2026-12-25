package com.mandi.application.port.in;

import com.mandi.application.port.in.dto.ActivityQuery;
import com.mandi.application.port.in.dto.ActivityResult;

/** What each person of the firm did in a period, counted from the audit log (docs/permissions-plan.md). */
public interface GetActivityUseCase {

    ActivityResult activity(ActivityQuery q);
}
