package com.mandi.application.service.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

import org.junit.jupiter.api.Test;

import com.mandi.application.port.in.dto.AuditChangeResult;
import com.mandi.application.port.out.AuditNameKind;

/** PRD 20.1 (old and new values) and architecture 6.3 (no internal id leaves the backend). */
class AuditChangesTest {

    private static final BiFunction<AuditNameKind, Long, String> NAMES = (kind, id) -> switch (kind) {
        case CROP -> id == 12L ? "Wheat" : null;
        case PARTY -> id == 7L ? "Ramesh Kumar" : null;
        case GODOWN -> id == 3L ? "Main godown" : id == 4L ? "Shed 2" : null;
        default -> null;
    };

    @Test
    void a_new_record_shows_every_stored_value_as_new_and_ids_as_names() {
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("status", "CONFIRMED");
        after.put("purchaseNo", "P/2026-27/0001");
        after.put("farmerId", 7);
        after.put("cropId", 12);
        after.put("netPayable", "121864.00");

        List<AuditChangeResult> changes = AuditChanges.of(null, after, NAMES);

        assertThat(changes).containsExactly(
                new AuditChangeResult("status", null, "confirmed"),
                new AuditChangeResult("purchaseNo", null, "P/2026-27/0001"),
                new AuditChangeResult("farmer", null, "Ramesh Kumar"),
                new AuditChangeResult("crop", null, "Wheat"),
                new AuditChangeResult("netPayable", null, "121864.00"));
    }

    @Test
    void a_change_shows_only_what_differs() {
        Map<String, Object> before = Map.of("name", "Main godown", "godownId", 3, "isActive", true);
        Map<String, Object> after = Map.of("name", "Main godown", "godownId", 4, "isActive", false);

        List<AuditChangeResult> changes = AuditChanges.of(before, after, NAMES);

        assertThat(changes).containsExactlyInAnyOrder(
                new AuditChangeResult("godown", "Main godown", "Shed 2"),
                new AuditChangeResult("isActive", "true", "false"));
    }

    @Test
    void an_unknown_internal_id_never_comes_out() {
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("sourceStandardRuleId", 991);
        after.put("id", 5);
        after.put("applied", Map.of("P/2026-27/0001", "5000.00", "purchaseId", 44));
        after.put("cropId", 999);   // no name found

        List<AuditChangeResult> changes = AuditChanges.of(null, after, NAMES);

        assertThat(changes).containsExactly(new AuditChangeResult("applied", null, "P/2026-27/0001: 5000.00"));
        assertThat(changes.toString()).doesNotContain("991").doesNotContain("44").doesNotContain("999");
    }

    @Test
    void ids_are_collected_by_kind_for_one_lookup_each() {
        Map<AuditNameKind, Set<Long>> ids = AuditChanges.ids(List.of(
                Map.of("cropId", 12, "godownId", 3),
                Map.of("toGodownId", 4, "farmerId", 7, "note", "x")));

        assertThat(ids).containsOnlyKeys(AuditNameKind.CROP, AuditNameKind.GODOWN, AuditNameKind.PARTY);
        assertThat(ids.get(AuditNameKind.GODOWN)).containsExactlyInAnyOrder(3L, 4L);
    }
}
