package com.mandi.api.v1.audit.mapper;

import org.springframework.stereotype.Component;

import com.mandi.api.v1.audit.dto.response.ActivityCountResponse;
import com.mandi.api.v1.audit.dto.response.ActivityResponse;
import com.mandi.api.v1.audit.dto.response.AuditChangeResponse;
import com.mandi.api.v1.audit.dto.response.AuditEventResponse;
import com.mandi.api.v1.audit.dto.response.AuditLinkResponse;
import com.mandi.api.v1.audit.dto.response.AuditLogResponse;
import com.mandi.api.v1.audit.dto.response.AuditMemberResponse;
import com.mandi.api.v1.audit.dto.response.PersonActivityResponse;
import com.mandi.application.port.in.dto.ActivityResult;
import com.mandi.application.port.in.dto.AuditEventResult;
import com.mandi.application.port.in.dto.AuditLogResult;

@Component
public class AuditLogApiMapper {

    public AuditLogResponse toResponse(AuditLogResult r) {
        return new AuditLogResponse(r.items().stream().map(this::toResponse).toList(), r.total(), r.page(), r.size(),
                r.members().stream().map(m -> new AuditMemberResponse(m.id(), m.name())).toList());
    }

    public ActivityResponse toResponse(ActivityResult r) {
        return new ActivityResponse(r.from(), r.to(), r.people().stream()
                .map(p -> new PersonActivityResponse(p.memberId(), p.name(), p.role(), p.status(), p.latestEntry(), p.counts().stream()
                        .map(c -> new ActivityCountResponse(c.activity(), c.count(),
                                c.value() == null ? null : c.value().toPlainString())).toList()))
                .toList());
    }

    private AuditEventResponse toResponse(AuditEventResult e) {
        return new AuditEventResponse(e.at(), e.user(), e.action(), e.type(), e.entity(), e.ref(), e.party(),
                e.link() == null ? null : new AuditLinkResponse(e.link().page(), e.link().id(), e.link().search()),
                e.changes().stream().map(c -> new AuditChangeResponse(c.field(), c.before(), c.after())).toList(),
                e.reason());
    }
}
