package com.mandi.api.v1.period.mapper;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.period.dto.request.CloseYearRequest;
import com.mandi.api.v1.period.dto.request.SetLockDateRequest;
import com.mandi.api.v1.period.dto.response.LockStatusResponse;
import com.mandi.application.port.in.dto.CloseYearCommand;
import com.mandi.application.port.in.dto.LockStatusResult;
import com.mandi.application.port.in.dto.SetLockDateCommand;

@Component
public class LockApiMapper {

    public SetLockDateCommand toCommand(SetLockDateRequest request, long actorUserId, Long firmId) {
        return new SetLockDateCommand(actorUserId, firmId, request.lockDate(), request.reason());
    }

    public CloseYearCommand toCommand(CloseYearRequest request, long actorUserId, Long firmId) {
        return new CloseYearCommand(actorUserId, firmId, request.financialYear());
    }

    public LockStatusResponse toResponse(LockStatusResult r) {
        return new LockStatusResponse(r.myRole(), r.today(), r.goLiveDate(), r.lockDate(),
                r.years().stream().map(y -> new LockStatusResponse.YearResponse(y.financialYear(), y.from(), y.to(),
                        y.ended(), y.closed(), y.closedAt(), y.closedBy(), y.changedAfterClose(),
                        new LockStatusResponse.OpenItems(y.drafts(), y.pendingDeductions(), y.awaitingStock()))).toList(),
                r.history().stream().map(c -> new LockStatusResponse.ChangeResponse(c.type(), c.oldLockDate(),
                        c.newLockDate(), c.financialYear(), c.reason(), c.userName(), c.at())).toList());
    }
}
