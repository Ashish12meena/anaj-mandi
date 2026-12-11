package com.mandi.application.service.audit;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

import com.mandi.application.port.in.dto.AuditChangeResult;
import com.mandi.application.port.out.AuditNameKind;

/**
 * Turns an audit entry's stored {@code before} / {@code after} values into the old / new values the
 * Audit Log shows (PRD 20.1: original and new values for every change).
 *
 * <p>The stored values may hold internal ids ({@code cropId: 12}). Those never leave the backend
 * (architecture 6.3): a known one becomes the thing's name ({@code crop: Wheat}); any other key that
 * ends in {@code Id} is left out.
 */
final class AuditChanges {

    /** A stored id key, the name it is shown under, and the kind of thing it points to. */
    private record IdKey(String field, AuditNameKind kind) {
    }

    private static final Map<String, IdKey> ID_KEYS = Map.ofEntries(
            Map.entry("cropId", new IdKey("crop", AuditNameKind.CROP)),
            Map.entry("godownId", new IdKey("godown", AuditNameKind.GODOWN)),
            Map.entry("fromGodownId", new IdKey("fromGodown", AuditNameKind.GODOWN)),
            Map.entry("toGodownId", new IdKey("toGodown", AuditNameKind.GODOWN)),
            Map.entry("moneyAccountId", new IdKey("account", AuditNameKind.MONEY_ACCOUNT)),
            Map.entry("fromAccountId", new IdKey("fromAccount", AuditNameKind.MONEY_ACCOUNT)),
            Map.entry("toAccountId", new IdKey("toAccount", AuditNameKind.MONEY_ACCOUNT)),
            Map.entry("farmerId", new IdKey("farmer", AuditNameKind.PARTY)),
            Map.entry("clientId", new IdKey("client", AuditNameKind.PARTY)),
            Map.entry("partyId", new IdKey("party", AuditNameKind.PARTY)),
            Map.entry("expenseCategoryId", new IdKey("category", AuditNameKind.EXPENSE_CATEGORY)),
            Map.entry("categoryId", new IdKey("category", AuditNameKind.EXPENSE_CATEGORY)),
            Map.entry("firmMandiId", new IdKey("mandi", AuditNameKind.FIRM_MANDI)),
            Map.entry("mandiId", new IdKey("mandi", AuditNameKind.MANDI)),
            Map.entry("userId", new IdKey("user", AuditNameKind.USER)),
            Map.entry("purchaseId", new IdKey("purchase", AuditNameKind.PURCHASE)),
            Map.entry("saleId", new IdKey("sale", AuditNameKind.SALE)));

    private AuditChanges() {
    }

    /** The internal ids these values hold, by kind, so their names can be read in one go. */
    static Map<AuditNameKind, Set<Long>> ids(Collection<Map<String, Object>> values) {
        Map<AuditNameKind, Set<Long>> ids = new EnumMap<>(AuditNameKind.class);
        for (Map<String, Object> map : values) {
            if (map == null) {
                continue;
            }
            map.forEach((key, value) -> {
                IdKey id = ID_KEYS.get(key);
                Long n = id == null ? null : asLong(value);
                if (n != null) {
                    ids.computeIfAbsent(id.kind(), k -> new HashSet<>()).add(n);
                }
            });
        }
        return ids;
    }

    /**
     * The values to show, in the order they were stored. Where both sides were stored, only what
     * differs; where one side only (a new record, a deleted draft), every value of that side.
     *
     * @param name the name of an internal id, or null when it is not known
     */
    static List<AuditChangeResult> of(Map<String, Object> before, Map<String, Object> after,
                                      BiFunction<AuditNameKind, Long, String> name) {
        Set<String> keys = new LinkedHashSet<>();
        if (after != null) {
            keys.addAll(after.keySet());
        }
        if (before != null) {
            keys.addAll(before.keySet());
        }
        List<AuditChangeResult> changes = new ArrayList<>();
        for (String key : keys) {
            Object old = before == null ? null : before.get(key);
            Object now = after == null ? null : after.get(key);
            if (before != null && after != null && Objects.equals(old, now)) {
                continue;
            }
            IdKey id = ID_KEYS.get(key);
            if (id != null) {
                String a = nameOf(id, old, name);
                String b = nameOf(id, now, name);
                if (a != null || b != null) {
                    changes.add(new AuditChangeResult(id.field(), a, b));
                }
            } else if (!isInternalId(key)) {
                String a = text(key, old);
                String b = text(key, now);
                if (a != null || b != null) {
                    changes.add(new AuditChangeResult(key, a, b));
                }
            }
        }
        return changes;
    }

    private static String nameOf(IdKey id, Object value, BiFunction<AuditNameKind, Long, String> name) {
        Long n = asLong(value);
        return n == null ? null : name.apply(id.kind(), n);
    }

    private static boolean isInternalId(String key) {
        return key.equals("id") || key.endsWith("Id") || key.endsWith("Ids");
    }

    /** A value as text: lists and maps (e.g. the bills a payment settled) on one line; status in lower case. */
    static String text(String key, Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Map<?, ?> map) {
            String joined = map.entrySet().stream()
                    .filter(e -> !isInternalId(String.valueOf(e.getKey())))
                    .map(e -> e.getKey() + ": " + text("", e.getValue()))
                    .collect(Collectors.joining(", "));
            return joined.isEmpty() ? null : joined;
        }
        if (value instanceof Collection<?> list) {
            return list.isEmpty() ? null : list.stream().map(v -> text("", v)).collect(Collectors.joining(", "));
        }
        String s = String.valueOf(value);
        return key.equals("status") ? s.toLowerCase(Locale.ROOT) : s;
    }

    private static Long asLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        if (value instanceof String s && s.matches("\\d{1,18}")) {
            return Long.parseLong(s);
        }
        return null;
    }
}
