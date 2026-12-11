package com.mandi.api.v1.audit.mapper;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.audit.dto.response.AuditChangeResponse;
import com.mandi.api.v1.audit.dto.response.AuditEventResponse;
import com.mandi.api.v1.audit.dto.response.AuditLinkResponse;
import com.mandi.api.v1.audit.dto.response.AuditLogResponse;
import com.mandi.api.v1.audit.dto.response.AuditMemberResponse;
import com.mandi.application.port.in.dto.AuditEventResult;
import com.mandi.application.port.in.dto.AuditLogResult;

@Component
public class AuditLogApiMapper {

    public AuditLogResponse toResponse(AuditLogResult r) {
        return new AuditLogResponse(r.items().stream().map(this::toResponse).toList(), r.total(), r.page(), r.size(),
                r.members().stream().map(m -> new AuditMemberResponse(m.id(), m.name())).toList());
    }

    private AuditEventResponse toResponse(AuditEventResult e) {
        return new AuditEventResponse(e.at(), e.user(), e.action(), e.type(), e.entity(), e.ref(), e.party(),
                e.link() == null ? null : new AuditLinkResponse(e.link().page(), e.link().id(), e.link().search()),
                e.changes().stream().map(c -> new AuditChangeResponse(c.field(), c.before(), c.after())).toList(),
                e.reason());
    }
}
