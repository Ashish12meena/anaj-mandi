package com.mandi.domain.policy;

import static com.mandi.domain.enums.Permission.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.mandi.domain.enums.Permission;

/** The permission list and the starter roles (docs/permissions-plan.md). */
class StarterRolesTest {

    /** What only an owner could do before permissions existed (PRD v2 4.6). */
    private static final Set<Permission> OWNER_ONLY_BEFORE = EnumSet.of(
            PURCHASE_EDIT_OTHERS_DRAFTS, SALE_EDIT_OTHERS_DRAFTS,
            PURCHASE_CANCEL, SALE_CANCEL, STOCK_RECEIPT_CANCEL, FARMER_PAYMENT_CANCEL, CLIENT_RECEIPT_CANCEL,
            DEDUCTION_APPROVE, DEDUCTION_CANCEL, EXPENSE_CANCEL,
            MONEY_ADD_ACCOUNT, MONEY_CANCEL_TRANSFER, MONEY_OWNER_MONEY, MONEY_CANCEL_OWNER_MONEY,
            STOCK_ADJUST, STOCK_CANCEL_TRANSFER, STOCK_CANCEL_ADJUSTMENT,
            SETTINGS_FIRM, SETTINGS_MANDIS, SETTINGS_CROPS, SETTINGS_GODOWNS, SETTINGS_OPENING_BALANCES,
            SETTINGS_LOCK, SETTINGS_AUDIT_LOG);

    @Test
    void staffIsExactlyWhatStaffCouldDoBefore() {
        assertThat(StarterRoles.STAFF.permissions()).isEqualTo(EnumSet.complementOf(EnumSet.copyOf(OWNER_ONLY_BEFORE)));
    }

    @Test
    void keysAreUniqueAndFitTheDatabaseCheck() {
        Pattern dbCheck = Pattern.compile("^[a-z_]+\\.[a-z_]+$");
        assertThat(Arrays.stream(Permission.values()).map(Permission::key).distinct().count())
                .isEqualTo(Permission.values().length);
        for (Permission p : Permission.values()) {
            assertThat(p.key()).matches(dbCheck);
            assertThat(Permission.fromKey(p.key())).contains(p);
        }
        assertThat(Permission.fromKey("purchase.delete_everything")).isEmpty();
    }

    @Test
    void seeComesWithTheRest() {
        assertThat(Permission.missingRequirements(List.of(PURCHASE_CONFIRM))).containsExactly(PURCHASE_CONFIRM);
        assertThat(Permission.missingRequirements(List.of(PURCHASE_VIEW, PURCHASE_CONFIRM))).isEmpty();
        assertThat(Permission.missingRequirements(List.of(STOCK_RECEIPT_RECEIVE))).containsExactly(STOCK_RECEIPT_RECEIVE);
        assertThat(Permission.missingRequirements(List.of())).isEmpty();
        // A requirement is always the "see" of an area, which needs nothing itself.
        for (Permission p : Permission.values()) {
            if (p.requires() != null) {
                assertThat(p.requires().requires()).as(p.key()).isNull();
                assertThat(p.requires().key()).as(p.key()).endsWith(".view");
            }
        }
    }

    @Test
    void starterRolesHaveDistinctKeysAndNames() {
        assertThat(StarterRoles.ALL).extracting(StarterRoles.Role::key)
                .containsExactly("staff", "buying_agent", "accountant", "godown_keeper");
        assertThat(StarterRoles.ALL).extracting(StarterRoles.Role::nameEn).doesNotHaveDuplicates();
    }

    /** The one-off script for existing databases lists the same ticks as the code. */
    @Test
    void upgradeScriptMatchesTheStarterRoles() throws IOException {
        String sql = Files.readString(upgradeScript());
        Matcher m = Pattern.compile("\\('(\\w+)', '([a-z_]+\\.[a-z_]+)'\\)").matcher(sql);
        Map<String, Set<String>> inScript = new HashMap<>();
        while (m.find()) {
            inScript.computeIfAbsent(m.group(1), k -> new TreeSet<>()).add(m.group(2));
        }
        Map<String, Set<String>> inCode = new HashMap<>();
        for (StarterRoles.Role role : StarterRoles.ALL) {
            inCode.put(role.key(), new TreeSet<>(role.permissions().stream().map(Permission::key).toList()));
        }
        assertThat(inScript).isEqualTo(inCode);
        assertThat(sql).contains("<> " + StarterRoles.STAFF.permissions().size() + ";");
    }

    private static Path upgradeScript() {
        for (String candidate : List.of("../sql/upgrades/2026-12-24_permissions.sql", "sql/upgrades/2026-12-24_permissions.sql")) {
            Path p = Path.of(candidate);
            if (Files.isRegularFile(p)) {
                return p;
            }
        }
        throw new IllegalStateException("sql/upgrades/2026-12-24_permissions.sql not found from " + Path.of("").toAbsolutePath());
    }
}
