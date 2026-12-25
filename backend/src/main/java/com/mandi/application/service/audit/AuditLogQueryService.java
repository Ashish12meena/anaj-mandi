package com.mandi.application.service.audit;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.ListAuditLogUseCase;
import com.mandi.application.port.in.dto.AuditChangeResult;
import com.mandi.application.port.in.dto.AuditEventResult;
import com.mandi.application.port.in.dto.AuditLinkResult;
import com.mandi.application.port.in.dto.AuditLogQuery;
import com.mandi.application.port.in.dto.AuditLogResult;
import com.mandi.application.port.in.dto.AuditMemberResult;
import com.mandi.application.port.out.AuditLogPage;
import com.mandi.application.port.out.AuditLogRepositoryPort;
import com.mandi.application.port.out.AuditLogRow;
import com.mandi.application.port.out.AuditLogSearchCriteria;
import com.mandi.application.port.out.AuditNameKind;
import com.mandi.application.port.out.AuditRecordRef;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.UserRepositoryPort;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.entity.identity.User;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.Permission;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * The firm's audit log (guideline 8.22, PRD 20.1), owner only like the rest of Settings. Read-only:
 * nothing here, or anywhere, changes or removes an entry.
 *
 * <p>Each entry is shown with the record it is about (its number or name, the farmer or client, and
 * where to open it) read from that record now, and with its stored old / new values, internal ids
 * replaced by names. A record that no longer exists (a deleted draft) is named from the stored values.
 */
@Service
class AuditLogQueryService implements ListAuditLogUseCase {

    private static final int DEFAULT_PAGE_SIZE = 25;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<AuditAction> LOCK_ACTIONS = Set.of(AuditAction.LOCK, AuditAction.UNLOCK, AuditAction.YEAR_CLOSE);

    private final AuditLogRepositoryPort auditLog;
    private final FirmRepositoryPort firms;
    private final UserRepositoryPort users;
    private final FirmAccess access;
    private final AppProperties properties;

    AuditLogQueryService(AuditLogRepositoryPort auditLog, FirmRepositoryPort firms, UserRepositoryPort users,
                         FirmAccess access, AppProperties properties) {
        this.auditLog = auditLog;
        this.firms = firms;
        this.users = users;
        this.access = access;
        this.properties = properties;
    }

    @Override
    @Transactional(readOnly = true)
    public AuditLogResult list(AuditLogQuery q) {
        Long firmId = q.firmId();
        access.require(firmId, q.actorUserId(), Permission.SETTINGS_AUDIT_LOG);
        int page = q.page() == null || q.page() < 1 ? 1 : q.page();
        int size = q.size() == null || q.size() < 1 ? DEFAULT_PAGE_SIZE : Math.min(q.size(), MAX_PAGE_SIZE);
        List<FirmMembership> memberships = firms.findMemberships(firmId);
        List<AuditMemberResult> members = members(memberships);

        // A person who is not a member of this firm has done nothing here.
        Long userId = null;
        if (q.memberId() != null) {
            Optional<FirmMembership> member = memberships.stream().filter(m -> q.memberId().equals(m.getPublicId())).findFirst();
            if (member.isEmpty()) {
                return new AuditLogResult(List.of(), 0, page, size, members);
            }
            userId = member.get().getUserId();
        }
        // Business dates are India time: "to 10-12-2026" ends at midnight after the 10th there.
        ZoneId zone = properties.businessTimeZone();
        Instant from = q.from() == null ? null : q.from().atStartOfDay(zone).toInstant();
        Instant to = q.to() == null ? null : q.to().plusDays(1).atStartOfDay(zone).toInstant();
        AuditLogPage found = auditLog.search(firmId, new AuditLogSearchCriteria(from, to, userId, q.type(), q.action(), q.activity(),
                page - 1, size));
        return new AuditLogResult(events(firmId, found.items()), found.total(), page, size, members);
    }

    private List<AuditEventResult> events(long firmId, List<AuditLogRow> rows) {
        // What each entry is about, one query per kind of record on the page.
        Map<String, Set<Long>> byType = new HashMap<>();
        rows.stream().filter(r -> r.entityId() != null)
                .forEach(r -> byType.computeIfAbsent(r.entityType(), k -> new HashSet<>()).add(r.entityId()));
        Map<String, Map<Long, AuditRecordRef>> refs = new HashMap<>();
        byType.forEach((type, ids) -> refs.put(type, auditLog.references(firmId, type, ids)));

        // The names behind the internal ids in the stored values, one query per kind.
        List<Map<String, Object>> stored = new ArrayList<>();
        rows.forEach(r -> {
            stored.add(r.before());
            stored.add(r.after());
        });
        Map<AuditNameKind, Map<Long, String>> names = new EnumMap<>(AuditNameKind.class);
        AuditChanges.ids(stored).forEach((kind, ids) -> names.put(kind, auditLog.names(firmId, kind, ids)));

        return rows.stream().map(r -> {
            AuditRecordRef ref = r.entityId() == null ? null
                    : refs.getOrDefault(r.entityType(), Map.of()).get(r.entityId());
            List<AuditChangeResult> changes = AuditChanges.of(r.before(), r.after(),
                    (kind, id) -> names.getOrDefault(kind, Map.of()).get(id));
            String refText = ref != null ? ref.ref() : storedRef(r);
            String party = ref != null ? ref.party() : storedParty(changes);
            return new AuditEventResult(r.at(), r.userName(), r.action(), r.type(), r.entityType(), refText, party,
                    link(r, ref), changes, r.reason());
        }).toList();
    }

    /** A record that is gone (a deleted draft): its number, if the stored values have one. */
    private static String storedRef(AuditLogRow r) {
        for (Map<String, Object> values : Arrays.asList(r.after(), r.before())) {
            if (values == null) {
                continue;
            }
            for (String key : List.of("purchaseNo", "saleNo", "voucherNo", "name")) {
                Object v = values.get(key);
                if (v != null) {
                    return String.valueOf(v);
                }
            }
        }
        return null;
    }

    /** ...and the farmer or client it was for, already turned into a name by {@link AuditChanges}. */
    private static String storedParty(List<AuditChangeResult> changes) {
        return changes.stream().filter(c -> Set.of("farmer", "client", "party").contains(c.field()))
                .map(c -> c.after() != null ? c.after() : c.before()).filter(Objects::nonNull).findFirst().orElse(null);
    }

    /** Where the record is seen in the app; null when it can't be opened (gone, or a page without a record). */
    private static AuditLinkResult link(AuditLogRow r, AuditRecordRef ref) {
        Function<String, AuditLinkResult> page = p -> new AuditLinkResult(p, null, null);
        return switch (r.entityType()) {
            case "purchase", "stock_receipt" -> byId("purchase", ref);
            case "sale" -> byId("sale", ref);
            case "farmer_adjustment_request" -> byId("farmer_deductions", ref);
            case "party" -> ref == null || ref.partyKind() == null ? null
                    : byId(ref.partyKind().toLowerCase(Locale.ROOT), ref);
            case "payment" -> bySearch("farmer_payments", ref);
            case "receipt" -> bySearch("client_receipts", ref);
            case "expense" -> bySearch("expenses", ref);
            case "money_transfer", "owner_money", "money_account" -> page.apply("cash_bank");
            case "stock_transfer", "stock_adjustment", "stock_bag_correction" -> page.apply("stock_movements");
            case "opening_balance_entry" -> page.apply("opening_balances");
            case "godown" -> page.apply("godowns");
            case "crop" -> page.apply("crops");
            case "firm_mandi", "charge_rule", "weight_deduction_rule", "rounding_rule", "mandi_crop_default" ->
                    page.apply("mandis");
            case "firm" -> page.apply(LOCK_ACTIONS.contains(r.action()) ? "lock_date" : "firm_settings");
            case "financial_year_closure" -> page.apply("lock_date");
            case "firm_membership", "firm_role" -> page.apply("users");
            default -> null;
        };
    }

    private static AuditLinkResult byId(String page, AuditRecordRef ref) {
        return ref == null || ref.publicId() == null ? null : new AuditLinkResult(page, ref.publicId(), null);
    }

    private static AuditLinkResult bySearch(String page, AuditRecordRef ref) {
        return ref == null || ref.ref() == null ? new AuditLinkResult(page, null, null)
                : new AuditLinkResult(page, null, ref.ref());
    }

    /** Everyone who has been a member, by name, for the "user" filter. */
    private List<AuditMemberResult> members(List<FirmMembership> memberships) {
        Map<Long, String> nameOf = users.findAllById(memberships.stream().map(FirmMembership::getUserId).toList()).stream()
                .collect(Collectors.toMap(User::getId, User::getName));
        return memberships.stream()
                .map(m -> new AuditMemberResult(m.getPublicId(), nameOf.getOrDefault(m.getUserId(), "")))
                .sorted(Comparator.comparing(m -> m.name().toLowerCase(Locale.ROOT)))
                .toList();
    }
}
