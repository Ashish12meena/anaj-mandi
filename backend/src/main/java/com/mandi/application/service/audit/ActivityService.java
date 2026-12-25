package com.mandi.application.service.audit;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.GetActivityUseCase;
import com.mandi.application.port.in.dto.ActivityCountResult;
import com.mandi.application.port.in.dto.ActivityQuery;
import com.mandi.application.port.in.dto.ActivityResult;
import com.mandi.application.port.in.dto.PersonActivityResult;
import com.mandi.application.port.out.ActivityCountRow;
import com.mandi.application.port.out.AuditLogRepositoryPort;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.UserRepositoryPort;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.entity.identity.User;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MembershipStatus;
import com.mandi.domain.enums.Permission;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Settings → Activity: the audit log counted per person, for those who may see the audit log. The day
 * is the day the work was done, not the date on the bill. Everyone with access is listed, also with
 * nothing done; a person whose access was taken away, or who never signed in, only if they did something.
 */
@Service
class ActivityService implements GetActivityUseCase {

    private final AuditLogRepositoryPort auditLog;
    private final FirmRepositoryPort firms;
    private final UserRepositoryPort users;
    private final FirmAccess access;
    private final AppProperties properties;
    private final Clock clock;

    ActivityService(AuditLogRepositoryPort auditLog, FirmRepositoryPort firms, UserRepositoryPort users, FirmAccess access,
                    AppProperties properties, Clock clock) {
        this.auditLog = auditLog;
        this.firms = firms;
        this.users = users;
        this.access = access;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public ActivityResult activity(ActivityQuery q) {
        Long firmId = q.firmId();
        access.require(firmId, q.actorUserId(), Permission.SETTINGS_AUDIT_LOG);
        ZoneId zone = properties.businessTimeZone();
        LocalDate today = LocalDate.now(clock.withZone(zone));
        LocalDate to = q.to() == null ? today : q.to();
        LocalDate from = q.from() == null ? to : q.from();

        Map<Long, List<ActivityCountRow>> counts = auditLog.activity(firmId, from.atStartOfDay(zone).toInstant(),
                to.plusDays(1).atStartOfDay(zone).toInstant()).stream().collect(Collectors.groupingBy(ActivityCountRow::userId));
        Map<Long, Instant> latest = auditLog.latestEntries(firmId);
        List<FirmMembership> memberships = firms.findMemberships(firmId);
        Map<Long, String> names = users.findAllById(memberships.stream().map(FirmMembership::getUserId).toList()).stream()
                .collect(Collectors.toMap(User::getId, User::getName));
        List<PersonActivityResult> people = memberships.stream()
                .filter(m -> m.getStatus() == MembershipStatus.ACTIVE || counts.containsKey(m.getUserId()))
                .map(m -> new PersonActivityResult(m.getPublicId(), names.getOrDefault(m.getUserId(), ""), m.getRole(),
                        m.getStatus(), latest.get(m.getUserId()),
                        counts.getOrDefault(m.getUserId(), List.of()).stream()
                                .map(c -> new ActivityCountResult(c.activity(), c.count(), c.value()))
                                .sorted(Comparator.comparing(ActivityCountResult::activity)).toList()))
                .sorted(Comparator.comparing((PersonActivityResult p) -> p.role() != MembershipRole.OWNER)
                        .thenComparing(p -> p.name().toLowerCase(Locale.ROOT)))
                .toList();
        return new ActivityResult(from, to, people);
    }
}
