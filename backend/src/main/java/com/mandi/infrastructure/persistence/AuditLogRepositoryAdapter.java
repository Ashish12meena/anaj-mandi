package com.mandi.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

import com.mandi.application.port.out.ActivityCountRow;
import com.mandi.application.port.out.AuditEntry;
import com.mandi.application.port.out.AuditLogPage;
import com.mandi.application.port.out.AuditLogRepositoryPort;
import com.mandi.application.port.out.AuditLogRow;
import com.mandi.application.port.out.AuditLogSearchCriteria;
import com.mandi.application.port.out.AuditNameKind;
import com.mandi.application.port.out.AuditRecordRef;
import com.mandi.domain.entity.audit.AuditLog;
import com.mandi.domain.entity.audit.PrintLog;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.AuditActivity;
import com.mandi.domain.enums.AuditRecordType;
import com.mandi.infrastructure.persistence.jpa.AuditLogCommandRepository;
import com.mandi.infrastructure.persistence.jpa.PrintLogCommandRepository;

/**
 * Writes go through JPA (append-only). Reads for the Audit Log screen are plain SQL: one entry can be
 * about any of twenty tables, picked by a text column, which JPQL cannot join. Every read is limited to
 * the firm, and so to the firm's own entries (never the platform-level rows, whose {@code firm_id} is null).
 */
@Component
class AuditLogRepositoryAdapter implements AuditLogRepositoryPort {

    /**
     * The group of each entity type (AuditRecordType). One expression, used for the filter and for the
     * rows, so they always agree. Lock and unlock are stored on the firm row; they are lock events.
     */
    private static final String RECORD_TYPE = """
            CASE
              WHEN a.entity_type IN ('purchase', 'stock_receipt') THEN 'PURCHASE'
              WHEN a.entity_type = 'sale' THEN 'SALE'
              WHEN a.entity_type = 'payment' THEN 'FARMER_PAYMENT'
              WHEN a.entity_type = 'receipt' THEN 'CLIENT_RECEIPT'
              WHEN a.entity_type = 'farmer_adjustment_request' THEN 'DEDUCTION'
              WHEN a.entity_type = 'expense' THEN 'EXPENSE'
              WHEN a.entity_type IN ('stock_transfer', 'stock_adjustment', 'stock_bag_correction') THEN 'STOCK'
              WHEN a.entity_type IN ('money_transfer', 'owner_money', 'money_account') THEN 'CASH_BANK'
              WHEN a.entity_type = 'opening_balance_entry' THEN 'OPENING_BALANCE'
              WHEN a.entity_type = 'party' THEN 'PARTY'
              WHEN a.entity_type = 'financial_year_closure'
                OR (a.entity_type = 'firm' AND a.action IN ('lock', 'unlock', 'year_close')) THEN 'LOCK'
              WHEN a.entity_type IN ('firm', 'godown', 'crop', 'firm_mandi', 'charge_rule', 'weight_deduction_rule',
                                     'rounding_rule', 'mandi_crop_default') THEN 'SETTINGS'
              WHEN a.entity_type IN ('firm_membership', 'firm_role') THEN 'USER'
              WHEN a.entity_type = 'export' THEN 'EXPORT'
              ELSE 'OTHER'
            END""";

    /**
     * What the person did (AuditActivity): each entry is exactly one kind. One expression, used for the counts
     * of the Activity screen and for the audit log's filter, so a count and the entries it opens always agree.
     */
    private static final String ACTIVITY = """
            CASE
              WHEN a.action = 'cancel' THEN 'CANCELLED'
              WHEN a.action IN ('override', 'remove_line') THEN 'CHARGE_OVERRIDDEN'
              WHEN a.action = 'print' THEN 'PRINTED'
              WHEN a.action = 'export' THEN 'EXPORTED'
              WHEN a.entity_type = 'purchase' AND a.action = 'create' THEN 'PURCHASE_DRAFTED'
              WHEN a.entity_type = 'purchase' AND a.action = 'confirm' THEN 'PURCHASE_CONFIRMED'
              WHEN a.entity_type = 'sale' AND a.action = 'create' THEN 'SALE_DRAFTED'
              WHEN a.entity_type = 'sale' AND a.action = 'confirm' THEN 'SALE_CONFIRMED'
              WHEN a.entity_type = 'stock_receipt' AND a.action = 'create' THEN 'STOCK_RECEIVED'
              WHEN a.entity_type = 'stock_transfer' AND a.action = 'create' THEN 'STOCK_TRANSFERRED'
              WHEN a.entity_type IN ('stock_adjustment', 'stock_bag_correction') AND a.action = 'create' THEN 'STOCK_ADJUSTED'
              WHEN a.entity_type = 'payment' AND a.action = 'create' THEN 'FARMER_PAID'
              WHEN a.entity_type = 'receipt' AND a.action = 'create' THEN 'CLIENT_RECEIVED'
              WHEN a.entity_type = 'expense' AND a.action = 'create' THEN 'EXPENSE_RECORDED'
              WHEN a.entity_type IN ('money_transfer', 'owner_money') AND a.action = 'create' THEN 'MONEY_MOVED'
              WHEN a.entity_type = 'farmer_adjustment_request' AND a.action = 'create' THEN 'DEDUCTION_REQUESTED'
              WHEN a.entity_type = 'farmer_adjustment_request' AND a.action IN ('approve', 'reject') THEN 'DEDUCTION_DECIDED'
              WHEN a.entity_type = 'party' THEN 'PARTY_CHANGED'
              WHEN a.entity_type IN ('firm', 'godown', 'crop', 'firm_mandi', 'charge_rule', 'weight_deduction_rule',
                                     'rounding_rule', 'mandi_crop_default', 'firm_membership', 'firm_role',
                                     'financial_year_closure', 'opening_balance_entry', 'money_account') THEN 'SETTINGS_CHANGED'
              ELSE 'OTHER'
            END""";

    /**
     * Counts per person and kind, with the amounts of the records made or confirmed. A record cancelled since
     * still counts, without its amount: the join finds only records that are still valid.
     */
    private static final String ACTIVITY_COUNTS = """
            SELECT a.user_id, %s AS activity, count(*) AS entries,
                   sum(COALESCE(p.net_payable, s.net_receivable, y.amount, e.amount)) AS total_value
              FROM audit_log a
              LEFT JOIN purchases p ON a.entity_type = 'purchase' AND a.action = 'confirm' AND p.id = a.entity_id
                                   AND p.firm_id = a.firm_id AND p.status = 'confirmed'
              LEFT JOIN sales s ON a.entity_type = 'sale' AND a.action = 'confirm' AND s.id = a.entity_id
                               AND s.firm_id = a.firm_id AND s.status = 'confirmed'
              LEFT JOIN payments y ON a.entity_type IN ('payment', 'receipt', 'money_transfer', 'owner_money')
                                  AND a.action = 'create' AND y.id = a.entity_id AND y.firm_id = a.firm_id AND y.status = 'active'
              LEFT JOIN expenses e ON a.entity_type = 'expense' AND a.action = 'create' AND e.id = a.entity_id
                                  AND e.firm_id = a.firm_id AND e.status = 'active'
             WHERE a.firm_id = :firmId AND a.user_id IS NOT NULL AND a.at >= :from AND a.at < :to
             GROUP BY 1, 2""".formatted(ACTIVITY);

    private static final String ENTRIES = """
            SELECT a.id, a.at, a.user_id, u.name AS user_name, a.entity_type, a.entity_id, a.action,
                   a.before::text AS before_json, a.after::text AS after_json, a.reason, %s AS record_type, %s AS activity
              FROM audit_log a
              LEFT JOIN users u ON u.id = a.user_id
             WHERE a.firm_id = :firmId""".formatted(RECORD_TYPE, ACTIVITY);

    /**
     * Per entity type: {@code id, ref, party, party_kind, public_id} of the records with ids {@code :ids}
     * in firm {@code :firmId}. A type not listed here has nothing to show but its own name.
     */
    private static final Map<String, String> REFERENCES = Map.ofEntries(
            Map.entry("purchase", """
                    SELECT p.id, p.purchase_no AS ref, f.name AS party, NULL AS party_kind, p.public_id
                      FROM purchases p LEFT JOIN parties f ON f.id = p.farmer_id
                     WHERE p.firm_id = :firmId AND p.id IN (:ids)"""),
            Map.entry("sale", """
                    SELECT s.id, s.sale_no AS ref, c.name AS party, NULL AS party_kind, s.public_id
                      FROM sales s LEFT JOIN parties c ON c.id = s.client_id
                     WHERE s.firm_id = :firmId AND s.id IN (:ids)"""),
            Map.entry("stock_receipt", """
                    SELECT r.id, p.purchase_no AS ref, f.name AS party, NULL AS party_kind, p.public_id
                      FROM stock_receipts r JOIN purchases p ON p.id = r.purchase_id
                      LEFT JOIN parties f ON f.id = p.farmer_id
                     WHERE r.firm_id = :firmId AND r.id IN (:ids)"""),
            Map.entry("payment", payments()),
            Map.entry("receipt", payments()),
            Map.entry("money_transfer", payments()),
            Map.entry("owner_money", payments()),
            Map.entry("expense", """
                    SELECT e.id, e.voucher_no AS ref, COALESCE(e.payee_name, pa.name) AS party, NULL AS party_kind,
                           NULL::uuid AS public_id
                      FROM expenses e LEFT JOIN parties pa ON pa.id = e.party_id
                     WHERE e.firm_id = :firmId AND e.id IN (:ids)"""),
            Map.entry("farmer_adjustment_request", """
                    SELECT r.id, p.purchase_no AS ref, f.name AS party, NULL AS party_kind, f.public_id
                      FROM farmer_adjustment_requests r JOIN parties f ON f.id = r.farmer_id
                      LEFT JOIN purchases p ON p.id = r.purchase_id
                     WHERE r.firm_id = :firmId AND r.id IN (:ids)"""),
            Map.entry("stock_transfer", """
                    SELECT t.id, c.name_en AS ref, g1.name || ' → ' || g2.name AS party, NULL AS party_kind,
                           NULL::uuid AS public_id
                      FROM stock_transfers t JOIN crops c ON c.id = t.crop_id
                      JOIN godowns g1 ON g1.id = t.from_godown_id JOIN godowns g2 ON g2.id = t.to_godown_id
                     WHERE t.firm_id = :firmId AND t.id IN (:ids)"""),
            Map.entry("stock_adjustment", """
                    SELECT s.id, c.name_en AS ref, g.name AS party, NULL AS party_kind, NULL::uuid AS public_id
                      FROM stock_adjustments s JOIN crops c ON c.id = s.crop_id JOIN godowns g ON g.id = s.godown_id
                     WHERE s.firm_id = :firmId AND s.id IN (:ids)"""),
            Map.entry("stock_bag_correction", """
                    SELECT s.id, c.name_en AS ref, g.name AS party, NULL AS party_kind, NULL::uuid AS public_id
                      FROM stock_bag_corrections s JOIN crops c ON c.id = s.crop_id JOIN godowns g ON g.id = s.godown_id
                     WHERE s.firm_id = :firmId AND s.id IN (:ids)"""),
            Map.entry("opening_balance_entry", """
                    SELECT o.id, COALESCE(m.name, pa.name, c.name_en, ec.name_en) AS ref,
                           CASE o.entry_type WHEN 'stock' THEN g.name WHEN 'unpaid_expense' THEN o.payee_name END AS party,
                           NULL AS party_kind, NULL::uuid AS public_id
                      FROM opening_balance_entries o
                      LEFT JOIN money_accounts m ON m.id = o.money_account_id
                      LEFT JOIN parties pa ON pa.id = o.party_id
                      LEFT JOIN crops c ON c.id = o.crop_id
                      LEFT JOIN godowns g ON g.id = o.godown_id
                      LEFT JOIN expense_categories ec ON ec.id = o.expense_category_id
                     WHERE o.firm_id = :firmId AND o.id IN (:ids)"""),
            Map.entry("party", """
                    SELECT p.id, p.name AS ref, NULL AS party, p.party_type AS party_kind, p.public_id
                      FROM parties p WHERE p.firm_id = :firmId AND p.id IN (:ids)"""),
            Map.entry("godown", """
                    SELECT g.id, g.name AS ref, NULL AS party, NULL AS party_kind, NULL::uuid AS public_id
                      FROM godowns g WHERE g.firm_id = :firmId AND g.id IN (:ids)"""),
            Map.entry("crop", """
                    SELECT c.id, c.name_en AS ref, NULL AS party, NULL AS party_kind, NULL::uuid AS public_id
                      FROM crops c WHERE (c.firm_id = :firmId OR c.firm_id IS NULL) AND c.id IN (:ids)"""),
            Map.entry("money_account", """
                    SELECT m.id, m.name AS ref, NULL AS party, NULL AS party_kind, NULL::uuid AS public_id
                      FROM money_accounts m WHERE m.firm_id = :firmId AND m.id IN (:ids)"""),
            Map.entry("firm_mandi", """
                    SELECT fm.id, m.name_en AS ref, NULL AS party, NULL AS party_kind, NULL::uuid AS public_id
                      FROM firm_mandis fm JOIN mandis m ON m.id = fm.mandi_id
                     WHERE fm.firm_id = :firmId AND fm.id IN (:ids)"""),
            Map.entry("charge_rule", mandiRule("charge_rules", "r.name_en")),
            Map.entry("weight_deduction_rule", mandiRule("weight_deduction_rules", "c.name_en")),
            Map.entry("rounding_rule", mandiRule("rounding_rules", "NULL")),
            Map.entry("mandi_crop_default", mandiRule("mandi_crop_defaults", "c.name_en")),
            Map.entry("firm", """
                    SELECT f.id, f.name AS ref, NULL AS party, NULL AS party_kind, NULL::uuid AS public_id
                      FROM firms f WHERE f.id = :firmId AND f.id IN (:ids)"""),
            Map.entry("firm_membership", """
                    SELECT fm.id, u.name AS ref, NULL AS party, NULL AS party_kind, NULL::uuid AS public_id
                      FROM firm_memberships fm JOIN users u ON u.id = fm.user_id
                     WHERE fm.firm_id = :firmId AND fm.id IN (:ids)"""),
            Map.entry("firm_role", """
                    SELECT fr.id, fr.name AS ref, NULL AS party, NULL AS party_kind, NULL::uuid AS public_id
                      FROM firm_roles fr WHERE fr.firm_id = :firmId AND fr.id IN (:ids)"""),
            Map.entry("financial_year_closure", """
                    SELECT y.id, y.financial_year AS ref, NULL AS party, NULL AS party_kind, NULL::uuid AS public_id
                      FROM financial_year_closures y WHERE y.firm_id = :firmId AND y.id IN (:ids)"""));

    /** Per kind: {@code id, name} of the things with ids {@code :ids} that firm {@code :firmId} can use. */
    private static final Map<AuditNameKind, String> NAMES = Map.of(
            AuditNameKind.CROP, "SELECT id, name_en AS name FROM crops WHERE (firm_id = :firmId OR firm_id IS NULL) AND id IN (:ids)",
            AuditNameKind.GODOWN, "SELECT id, name FROM godowns WHERE firm_id = :firmId AND id IN (:ids)",
            AuditNameKind.MONEY_ACCOUNT, "SELECT id, name FROM money_accounts WHERE firm_id = :firmId AND id IN (:ids)",
            AuditNameKind.PARTY, "SELECT id, name FROM parties WHERE firm_id = :firmId AND id IN (:ids)",
            AuditNameKind.EXPENSE_CATEGORY, "SELECT id, name_en AS name FROM expense_categories WHERE firm_id = :firmId AND id IN (:ids)",
            AuditNameKind.FIRM_MANDI, """
                    SELECT fm.id, m.name_en AS name FROM firm_mandis fm JOIN mandis m ON m.id = fm.mandi_id
                     WHERE fm.firm_id = :firmId AND fm.id IN (:ids)""",
            // The supported mandi list is the same for every firm (PRD 5.1).
            AuditNameKind.MANDI, "SELECT id, name_en AS name FROM mandis WHERE id IN (:ids)",
            AuditNameKind.USER, """
                    SELECT u.id, u.name FROM users u JOIN firm_memberships fm ON fm.user_id = u.id
                     WHERE fm.firm_id = :firmId AND u.id IN (:ids)""",
            AuditNameKind.PURCHASE, "SELECT id, purchase_no AS name FROM purchases WHERE firm_id = :firmId AND id IN (:ids)",
            AuditNameKind.SALE, "SELECT id, sale_no AS name FROM sales WHERE firm_id = :firmId AND id IN (:ids)");

    private final AuditLogCommandRepository auditLog;
    private final PrintLogCommandRepository printLog;
    private final JsonMapper json;
    private final NamedParameterJdbcTemplate sql;

    AuditLogRepositoryAdapter(AuditLogCommandRepository auditLog, PrintLogCommandRepository printLog, JsonMapper json,
                              JdbcTemplate jdbc) {
        this.auditLog = auditLog;
        this.printLog = printLog;
        this.json = json;
        this.sql = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    public void appendPrint(PrintLog print) {
        printLog.save(print);
    }

    @Override
    public void append(AuditEntry entry) {
        AuditLog row = new AuditLog();
        row.setFirmId(entry.firmId());
        row.setUserId(entry.userId());
        row.setEntityType(entry.entityType());
        row.setEntityId(entry.entityId());
        row.setAction(entry.action());
        row.setBefore(toJson(entry.before()));
        row.setAfter(toJson(entry.after()));
        row.setReason(entry.reason());
        row.setAt(entry.at());
        auditLog.save(row);
    }

    @Override
    public AuditLogPage search(long firmId, AuditLogSearchCriteria c) {
        MapSqlParameterSource params = new MapSqlParameterSource("firmId", firmId);
        StringBuilder where = new StringBuilder();
        if (c.from() != null) {
            where.append(" AND a.at >= :from");
            params.addValue("from", OffsetDateTime.ofInstant(c.from(), ZoneOffset.UTC));
        }
        if (c.to() != null) {
            where.append(" AND a.at < :to");
            params.addValue("to", OffsetDateTime.ofInstant(c.to(), ZoneOffset.UTC));
        }
        if (c.userId() != null) {
            where.append(" AND a.user_id = :userId");
            params.addValue("userId", c.userId());
        }
        if (c.action() != null) {
            where.append(" AND a.action = :action");
            params.addValue("action", c.action().name().toLowerCase(Locale.ROOT));
        }
        String filtered = "SELECT * FROM (" + ENTRIES + where + ") x WHERE true";
        if (c.type() != null) {
            filtered += " AND x.record_type = :type";
            params.addValue("type", c.type().name());
        }
        if (c.activity() != null) {
            filtered += " AND x.activity = :activity";
            params.addValue("activity", c.activity().name());
        }
        Long total = sql.queryForObject("SELECT count(*) FROM (" + filtered + ") n", params, Long.class);
        params.addValue("limit", c.size()).addValue("offset", (long) c.page() * c.size());
        // Newest first; the id breaks ties, so rows never swap between pages (architecture 6.4).
        List<AuditLogRow> rows = sql.query(filtered + " ORDER BY x.at DESC, x.id DESC LIMIT :limit OFFSET :offset", params,
                (rs, n) -> row(rs));
        return new AuditLogPage(rows, total == null ? 0 : total);
    }

    @Override
    public List<ActivityCountRow> activity(long firmId, Instant from, Instant to) {
        return sql.query(ACTIVITY_COUNTS, new MapSqlParameterSource("firmId", firmId)
                        .addValue("from", OffsetDateTime.ofInstant(from, ZoneOffset.UTC))
                        .addValue("to", OffsetDateTime.ofInstant(to, ZoneOffset.UTC)),
                (rs, n) -> new ActivityCountRow(rs.getLong("user_id"), AuditActivity.valueOf(rs.getString("activity")),
                        rs.getLong("entries"), rs.getBigDecimal("total_value")));
    }

    @Override
    public Map<Long, Instant> latestEntries(long firmId) {
        Map<Long, Instant> found = new HashMap<>();
        sql.query("SELECT user_id, max(at) AS latest FROM audit_log WHERE firm_id = :firmId AND user_id IS NOT NULL GROUP BY user_id",
                new MapSqlParameterSource("firmId", firmId), rs -> {
                    found.put(rs.getLong("user_id"), rs.getTimestamp("latest").toInstant());
                });
        return found;
    }

    @Override
    public Map<Long, AuditRecordRef> references(long firmId, String entityType, Collection<Long> ids) {
        String query = REFERENCES.get(entityType);
        Map<Long, AuditRecordRef> found = new HashMap<>();
        if (query == null || ids.isEmpty()) {
            return found;
        }
        sql.query(query, new MapSqlParameterSource("firmId", firmId).addValue("ids", ids), rs -> {
            found.put(rs.getLong("id"), new AuditRecordRef(rs.getString("ref"), rs.getString("party"),
                    rs.getString("party_kind"), rs.getObject("public_id", UUID.class)));
        });
        return found;
    }

    @Override
    public Map<Long, String> names(long firmId, AuditNameKind kind, Collection<Long> ids) {
        Map<Long, String> found = new HashMap<>();
        if (ids.isEmpty()) {
            return found;
        }
        sql.query(NAMES.get(kind), new MapSqlParameterSource("firmId", firmId).addValue("ids", ids), rs -> {
            found.put(rs.getLong("id"), rs.getString("name"));
        });
        return found;
    }

    private AuditLogRow row(ResultSet rs) throws SQLException {
        Long userId = rs.getObject("user_id", Long.class);
        Long entityId = rs.getObject("entity_id", Long.class);
        return new AuditLogRow(rs.getTimestamp("at").toInstant(), userId, rs.getString("user_name"),
                rs.getString("entity_type"), entityId,
                AuditAction.valueOf(rs.getString("action").toUpperCase(Locale.ROOT)),
                AuditRecordType.valueOf(rs.getString("record_type")), fromJson(rs.getString("before_json")),
                fromJson(rs.getString("after_json")), rs.getString("reason"));
    }

    /** Farmer payments, client receipts, owner money and transfers between books share the payments table. */
    private static String payments() {
        return """
                SELECT p.id, p.voucher_no AS ref,
                       COALESCE(pa.name, CASE WHEN t.id IS NULL THEN m.name ELSE m.name || ' → ' || t.name END) AS party,
                       NULL AS party_kind, NULL::uuid AS public_id
                  FROM payments p
                  LEFT JOIN parties pa ON pa.id = p.party_id
                  LEFT JOIN money_accounts m ON m.id = p.money_account_id
                  LEFT JOIN money_accounts t ON t.id = p.to_money_account_id
                 WHERE p.firm_id = :firmId AND p.id IN (:ids)""";
    }

    /** A firm's mandi rule: {@code ref} as given (the charge or the crop), {@code party} the mandi. */
    private static String mandiRule(String table, String ref) {
        String crop = ref.startsWith("c.") ? "LEFT JOIN crops c ON c.id = r.crop_id" : "";
        return """
                SELECT r.id, %s AS ref, m.name_en AS party, NULL AS party_kind, NULL::uuid AS public_id
                  FROM %s r JOIN firm_mandis fm ON fm.id = r.firm_mandi_id JOIN mandis m ON m.id = fm.mandi_id
                  %s
                 WHERE r.firm_id = :firmId AND r.id IN (:ids)""".formatted(ref, table, crop);
    }

    private String toJson(Map<String, Object> values) {
        return values == null ? null : json.writeValueAsString(values);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> fromJson(String text) {
        return text == null ? null : json.readValue(text, Map.class);
    }
}
