package com.mandi.application.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.mandi.application.port.in.BootstrapPlatformAdminUseCase;
import com.mandi.application.port.in.dto.BootstrapAdminCommand;
import com.mandi.application.port.in.dto.BootstrapAdminResult.Outcome;
import com.mandi.application.port.out.SmsPort;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.policy.StarterRoles;

/**
 * Registration, login, forgotten password and firm creation through the real HTTP API, the real
 * security filters (session cookie, CSRF) and a real PostgreSQL built from sql/v1.
 *
 * <p>Runs only when {@code MANDI_IT_DB_URL} is set (plus {@code MANDI_IT_DB_USER},
 * {@code MANDI_IT_DB_PASSWORD}), like {@code EntityMappingIT}. Each test uses its own random
 * mobile numbers, so tests don't depend on each other or on a clean database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "MANDI_IT_DB_URL", matches = ".+")
class SignInAndFirmSetupIT {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("MANDI_IT_DB_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("MANDI_IT_DB_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("MANDI_IT_DB_PASSWORD"));
    }

    /** Catches the OTPs instead of sending them, and a clock the test can move forward. */
    @TestConfiguration
    static class TestDoubles {
        @Bean
        @Primary
        RecordingSms recordingSms() {
            return new RecordingSms();
        }

        @Bean
        @Primary
        MovableClock movableClock() {
            return new MovableClock();
        }
    }

    static class RecordingSms implements SmsPort {
        private final Map<String, String> lastCode = new java.util.concurrent.ConcurrentHashMap<>();

        @Override
        public void sendOtp(String mobile, String code) {
            lastCode.put(mobile, code);
        }

        String lastCodeFor(String tenDigits) {
            return lastCode.get("+91" + tenDigits);
        }
    }

    static class MovableClock extends Clock {
        // Whole microseconds, as PostgreSQL stores them (the app clock ticks the same way).
        private volatile Instant now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);

        void advance(Duration by) {
            now = now.plus(by);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(now, zone);   // must answer in that zone: "today" in India starts 5.5 hours before UTC
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    /** A browser: keeps the cookies the server sets and sends the CSRF header like the app does. */
    final class Browser {
        private final Map<String, String> cookies = new LinkedHashMap<>();

        MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
            if (cookies.containsKey("XSRF-TOKEN")) {
                request.header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
            }
            if (!cookies.isEmpty()) {
                request.cookie(cookies.entrySet().stream().map(c -> new Cookie(c.getKey(), c.getValue())).toArray(Cookie[]::new));
            }
            MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
            for (String header : response.getHeaders("Set-Cookie")) {
                String[] nameValue = header.split(";", 2)[0].split("=", 2);
                if (header.contains("Max-Age=0") || nameValue[1].isEmpty()) {
                    cookies.remove(nameValue[0]);
                } else {
                    cookies.put(nameValue[0], nameValue[1]);
                }
            }
            return response;
        }

        /** A POST as the app sends it: a new X-Idempotency-Key for each action. */
        MockHttpServletResponse post(String path, String json) throws Exception {
            return post(path, json, "it-" + UUID.randomUUID());
        }

        /** A POST with this idempotency key, or none when null. */
        MockHttpServletResponse post(String path, String json, String idempotencyKey) throws Exception {
            MockHttpServletRequestBuilder request = MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON).content(json);
            if (idempotencyKey != null) {
                request.header("X-Idempotency-Key", idempotencyKey);
            }
            return send(request);
        }

        MockHttpServletResponse get(String path) throws Exception {
            return send(MockMvcRequestBuilders.get(path));
        }

        /** The app's first call: it gets the CSRF cookie. */
        Browser open() throws Exception {
            get("/api/v1/system/info");
            assertThat(cookies).containsKey("XSRF-TOKEN");
            return this;
        }

        Map<String, String> cookies() {
            return cookies;
        }
    }

    /** Short names for the request builders, so {@link Browser} reads like a script. */
    static final class MockMvcRequestBuilders {
        static MockHttpServletRequestBuilder post(String path) {
            return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path);
        }

        static MockHttpServletRequestBuilder get(String path) {
            return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(path);
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    RecordingSms sms;
    @Autowired
    MovableClock clock;

    @BeforeEach
    void appDefaultMandiWithStandardSettings() {
        Integer defaults = jdbc.queryForObject("SELECT count(*) FROM mandis WHERE is_app_default", Integer.class);
        if (defaults != null && defaults > 0) {
            return;
        }
        jdbc.update("INSERT INTO crops (name_en, name_hi) VALUES ('IT Wheat', 'आईटी गेहूं') ON CONFLICT DO NOTHING");
        Long cropId = jdbc.queryForObject("SELECT id FROM crops WHERE name_en = 'IT Wheat' AND firm_id IS NULL", Long.class);
        Long mandiId = jdbc.queryForObject("""
                INSERT INTO mandis (name_en, name_hi, district, state, is_app_default, part_bag_mode, part_bag_min_kg,
                                    standard_settings_version, standard_settings_published_at)
                VALUES ('IT Khanna', 'आईटी खन्ना', 'Ludhiana', 'Punjab', true, 'from_kg', 10, 3, now()) RETURNING id""",
                Long.class);
        jdbc.update("""
                INSERT INTO standard_charge_rules (mandi_id, applies_to, name_en, name_hi, basis, rate, treatment, sort_order)
                VALUES (?, 'purchase', 'Mandi fee', 'मंडी शुल्क', 'percent', 1.25, 'deduct_from_farmer', 1)""", mandiId);
        jdbc.update("""
                INSERT INTO standard_charge_rules (mandi_id, applies_to, name_en, basis, rate, treatment, expense_category_key, sort_order)
                VALUES (?, 'purchase', 'Weighment', 'fixed', 50, 'firm_pays', 'weighment', 2)""", mandiId);
        jdbc.update("INSERT INTO standard_weight_deduction_rules (mandi_id, basis, value) VALUES (?, 'per_bag_kg', 0.5)", mandiId);
        jdbc.update("INSERT INTO standard_rounding_rules (mandi_id, target, precision, mode) VALUES (?, 'net_payable', 1, 'half_up')", mandiId);
        jdbc.update("INSERT INTO standard_crop_defaults (mandi_id, crop_id, bag_weight_kg) VALUES (?, ?, 50)", mandiId, cropId);
    }

    // ------------------------------------------------------------------ firm users

    @Test
    void ownerAddsStaffWhoSignInTheFirstTimeWithACode() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Users Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);

        MockHttpServletResponse start = owner.get("/api/v1/firm-users");
        assertThat(start.getStatus()).isEqualTo(200);
        assertThat((List<?>) data(start, ".members")).hasSize(1);
        assertThat((String) data(start, ".members[0].role")).isEqualTo("OWNER");
        assertThat((Boolean) data(start, ".members[0].you")).isTrue();

        // Bad input
        assertThat(owner.post("/api/v1/firm-users", body("name", "Suresh", "mobile", "12345")).getStatus()).isEqualTo(422);
        assertThat(owner.post("/api/v1/firm-users", body("name", " ", "mobile", newMobile())).getStatus()).isEqualTo(422);

        // A number with no account: invited, waiting for the first sign-in
        String staffMobile = newMobile();
        MockHttpServletResponse added = owner.post("/api/v1/firm-users", body("name", " Suresh  Pal ", "mobile", staffMobile));
        assertThat(added.getStatus()).isEqualTo(201);
        assertThat((String) data(added, ".name")).isEqualTo("Suresh Pal");
        assertThat((String) data(added, ".mobile")).isEqualTo("+91" + staffMobile);
        assertThat((String) data(added, ".role")).isEqualTo("STAFF");
        assertThat((String) data(added, ".status")).isEqualTo("INVITED");
        assertThat(code(owner.post("/api/v1/firm-users", body("name", "Suresh", "mobile", staffMobile)))).isEqualTo("MEMBER_ALREADY_ADDED");
        // A new staff member gets the Staff role and its ticks (docs/permissions-plan.md)
        assertThat(count("""
                SELECT count(*) FROM firm_membership_permissions p
                JOIN firm_memberships m ON m.id = p.firm_membership_id
                JOIN users u ON u.id = m.user_id
                WHERE m.firm_id = ? AND u.mobile = ?""", firmId, "+91" + staffMobile))
                .isEqualTo(StarterRoles.STAFF.permissions().size());
        assertThat(count("""
                SELECT count(*) FROM firm_memberships m JOIN firm_roles r ON r.id = m.firm_role_id
                JOIN users u ON u.id = m.user_id
                WHERE m.firm_id = ? AND u.mobile = ? AND r.starter_key = 'staff'""", firmId, "+91" + staffMobile)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'firm_membership' AND action = 'create'",
                firmId)).isEqualTo(1);

        // The staff member cannot log in with a password yet; first sign-in sends a code instead
        Browser staff = new Browser().open();
        assertThat(code(staff.post("/api/v1/auth/login", body("mobile", staffMobile, "password", "anything1")))).isEqualTo("FIRST_LOGIN_REQUIRED");
        assertThat(code(staff.post("/api/v1/auth/first-login", body("mobile", newMobile())))).isEqualTo("NO_INVITE");
        assertThat(code(staff.post("/api/v1/auth/first-login", body("mobile", ownerMobile)))).isEqualTo("MOBILE_ALREADY_REGISTERED");
        assertThat(staff.post("/api/v1/auth/first-login", body("mobile", staffMobile)).getStatus()).isEqualTo(200);
        String sent = sms.lastCodeFor(staffMobile);
        assertThat(staff.post("/api/v1/auth/first-login/complete", body("mobile", staffMobile, "code", sent,
                "password", "short")).getStatus()).isEqualTo(422);
        String wrong = sent.equals("000000") ? "111111" : "000000";
        assertThat(code(staff.post("/api/v1/auth/first-login/complete", body("mobile", staffMobile, "code", wrong,
                "password", "suresh@123")))).isEqualTo("OTP_INVALID");
        MockHttpServletResponse signedIn = staff.post("/api/v1/auth/first-login/complete", body("mobile", staffMobile,
                "code", sent, "password", "suresh@123"));
        assertThat(signedIn.getStatus()).isEqualTo(200);
        assertThat((String) data(signedIn, ".activeFirmId")).isEqualTo(firmPublicId);
        assertThat((String) data(signedIn, ".firms[0].role")).isEqualTo("STAFF");

        // Now an active member who can log in normally; staff cannot open Settings -> Users
        assertThat(code(staff.get("/api/v1/firm-users"))).isEqualTo("OWNER_ONLY");
        assertThat(code(staff.post("/api/v1/firm-users", body("name", "X", "mobile", newMobile())))).isEqualTo("OWNER_ONLY");
        assertThat((String) data(owner.get("/api/v1/firm-users"), ".members[1].status")).isEqualTo("ACTIVE");
        clock.advance(Duration.ofSeconds(31));
        assertThat(code(new Browser().open().post("/api/v1/auth/first-login", body("mobile", staffMobile))))
                .isEqualTo("MOBILE_ALREADY_REGISTERED");
        assertThat(new Browser().open().post("/api/v1/auth/login", body("mobile", staffMobile, "password", "suresh@123"))
                .getStatus()).isEqualTo(200);
    }

    @Test
    void ownerAddsSomeoneWithAnAccountThenChangesRolesAndAccess() throws Exception {
        String aMobile = newMobile();
        Browser a = registered(aMobile, "mandi@123");
        String firmPublicId = data(a.post("/api/v1/firms", body("name", "Two Owners", "mobile", aMobile)), ".id");
        String bMobile = newMobile();
        Browser b = registered(bMobile, "mandi@123");

        // Someone with an account is active at once and can open the firm
        MockHttpServletResponse added = a.post("/api/v1/firm-users", body("name", "Ignored name", "mobile", bMobile, "role", "STAFF"));
        assertThat((String) data(added, ".status")).isEqualTo("ACTIVE");
        assertThat((String) data(added, ".name")).isEqualTo("Ramesh Kumar");
        String bId = data(added, ".id");
        assertThat(putJson(b, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);

        // Nobody changes their own access
        String aId = ((List<String>) data(a.get("/api/v1/firm-users"), ".members[?(@.you == true)].id")).getFirst();
        assertThat(code(putJson(a, "/api/v1/firm-users/" + aId + "/role", body("role", "STAFF")))).isEqualTo("MEMBER_IS_YOU");
        assertThat(code(a.post("/api/v1/firm-users/" + aId + "/deactivate", "{}"))).isEqualTo("MEMBER_IS_YOU");
        assertThat(code(a.post("/api/v1/firm-users/" + UUID.randomUUID() + "/deactivate", "{}"))).isEqualTo("MEMBER_NOT_FOUND");
        assertThat(putJson(a, "/api/v1/firm-users/" + bId + "/role", "{}").getStatus()).isEqualTo(422);

        // B becomes an owner, then makes A staff: A can no longer manage users
        assertThat((String) data(putJson(a, "/api/v1/firm-users/" + bId + "/role", body("role", "OWNER")), ".role")).isEqualTo("OWNER");
        assertThat((String) data(putJson(b, "/api/v1/firm-users/" + aId + "/role", body("role", "STAFF")), ".role")).isEqualTo("STAFF");
        // An owner keeps no ticks and no role; someone made staff gets the Staff ticks
        Long twoOwnersId = firmIdOf(firmPublicId);
        String ticksOf = """
                SELECT count(*) FROM firm_membership_permissions p
                JOIN firm_memberships m ON m.id = p.firm_membership_id
                JOIN users u ON u.id = m.user_id
                WHERE m.firm_id = ? AND u.mobile = ?""";
        assertThat(count(ticksOf, twoOwnersId, "+91" + bMobile)).isZero();
        assertThat(count("SELECT count(*) FROM firm_memberships m JOIN users u ON u.id = m.user_id WHERE m.firm_id = ? AND u.mobile = ? AND m.firm_role_id IS NULL",
                twoOwnersId, "+91" + bMobile)).isEqualTo(1);
        assertThat(count(ticksOf, twoOwnersId, "+91" + aMobile)).isEqualTo(StarterRoles.STAFF.permissions().size());
        assertThat(code(a.get("/api/v1/firm-users"))).isEqualTo("OWNER_ONLY");

        // B deactivates A: A loses the firm; reactivating gives it back
        MockHttpServletResponse off = b.post("/api/v1/firm-users/" + aId + "/deactivate", "{}");
        assertThat((String) data(off, ".status")).isEqualTo("DEACTIVATED");
        assertThat(code(a.get("/api/v1/godowns"))).isEqualTo("FIRM_NOT_FOUND");
        MockHttpServletResponse list = b.get("/api/v1/firm-users");
        assertThat((String) data(list, ".members[1].status")).isEqualTo("DEACTIVATED");
        assertThat((String) data(b.post("/api/v1/firm-users/" + aId + "/reactivate", "{}"), ".status")).isEqualTo("ACTIVE");
        assertThat(a.get("/api/v1/godowns").getStatus()).isEqualTo(200);
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'firm_membership' AND action = 'update'",
                firmIdOf(firmPublicId))).isEqualTo(4);
    }

    @Test
    void registeringWithAnAddedNumberAcceptsTheInvite() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Invite Firm", "mobile", ownerMobile)), ".id");
        String mobile = newMobile();
        String id = data(owner.post("/api/v1/firm-users", body("name", "Mohan", "mobile", mobile)), ".id");

        // Deactivated before the first sign-in: no invite, so no first sign-in; reactivated: invited again
        owner.post("/api/v1/firm-users/" + id + "/deactivate", "{}");
        assertThat(code(new Browser().open().post("/api/v1/auth/first-login", body("mobile", mobile)))).isEqualTo("NO_INVITE");
        assertThat((String) data(owner.post("/api/v1/firm-users/" + id + "/reactivate", "{}"), ".status")).isEqualTo("INVITED");

        Browser person = registered(mobile, "mohan@123");
        MockHttpServletResponse me = person.get("/api/v1/me");
        assertThat((String) data(me, ".activeFirmId")).isEqualTo(firmPublicId);
        assertThat((List<String>) data(owner.get("/api/v1/firm-users"), ".members[?(@.id == '" + id + "')].status")).containsExactly("ACTIVE");
    }

    // ------------------------------------------------------------------ helpers

    private static String newMobile() {
        return "9" + String.format("%09d", ThreadLocalRandom.current().nextLong(1_000_000_000L));
    }

    private static String body(Object... keyValues) {
        StringBuilder json = new StringBuilder("{");
        for (int i = 0; i < keyValues.length; i += 2) {
            if (i > 0) {
                json.append(',');
            }
            json.append('"').append(keyValues[i]).append("\":");
            Object value = keyValues[i + 1];
            json.append(value == null ? "null" : "\"" + value + "\"");
        }
        return json.append('}').toString();
    }

    private static String code(MockHttpServletResponse response) throws Exception {
        return JsonPath.read(response.getContentAsString(), "$.code");
    }

    private static <T> T data(MockHttpServletResponse response, String path) throws Exception {
        return JsonPath.read(response.getContentAsString(), "$.data" + path);
    }

    /** Registers and verifies a user; returns the logged-in browser. Moves the clock past the resend gap. */
    private Browser registered(String mobile, String password) throws Exception {
        Browser browser = new Browser().open();
        assertThat(browser.post("/api/v1/auth/register", body("name", "Ramesh Kumar", "mobile", mobile,
                "password", password)).getStatus()).isEqualTo(200);
        MockHttpServletResponse verified = browser.post("/api/v1/auth/register/verify",
                body("mobile", mobile, "code", sms.lastCodeFor(mobile)));
        assertThat(verified.getStatus()).isEqualTo(200);
        clock.advance(Duration.ofSeconds(31));
        return browser;
    }

    // ------------------------------------------------------------------ tests

    @Test
    void signUpThenCreateAFirmWithEverythingItStartsWith() throws Exception {
        String mobile = newMobile();
        Browser browser = new Browser().open();

        MockHttpServletResponse sent = browser.post("/api/v1/auth/register",
                body("name", "Ramesh Kumar", "mobile", "+91 " + mobile, "email", "ramesh@example.com",
                        "password", "mandi@123", "language", "HI"));
        assertThat(sent.getStatus()).isEqualTo(200);
        assertThat((String) data(sent, ".maskedMobile")).endsWith(mobile.substring(6));
        assertThat((Integer) data(sent, ".resendAfterSeconds")).isEqualTo(30);

        // A wrong code uses up an attempt, and the attempt is remembered
        String right = sms.lastCodeFor(mobile);
        String wrong = right.equals("000000") ? "111111" : "000000";
        MockHttpServletResponse refused = browser.post("/api/v1/auth/register/verify", body("mobile", mobile, "code", wrong));
        assertThat(refused.getStatus()).isEqualTo(422);
        assertThat(code(refused)).isEqualTo("OTP_INVALID");
        assertThat(jdbc.queryForObject("SELECT attempt_count FROM otp_requests WHERE mobile = ? ORDER BY sent_at DESC LIMIT 1",
                Integer.class, "+91" + mobile)).isEqualTo(1);

        // Not logged in yet
        assertThat(code(browser.get("/api/v1/me"))).isEqualTo("UNAUTHORIZED");

        MockHttpServletResponse me = browser.post("/api/v1/auth/register/verify", body("mobile", mobile, "code", right));
        assertThat(me.getStatus()).isEqualTo(200);
        assertThat((String) data(me, ".mobile")).isEqualTo("+91" + mobile);
        assertThat((String) data(me, ".preferredLanguage")).isEqualTo("HI");
        assertThat((List<?>) data(me, ".firms")).isEmpty();
        assertThat(browser.cookies()).containsKey("MANDI_SESSION");

        // The same code cannot be used twice
        assertThat(code(browser.post("/api/v1/auth/register/verify", body("mobile", mobile, "code", right))))
                .isEqualTo("MOBILE_ALREADY_REGISTERED");

        // Mandi picker
        MockHttpServletResponse mandis = browser.get("/api/v1/mandis");
        assertThat(mandis.getStatus()).isEqualTo(200);
        assertThat((List<?>) data(mandis, "[?(@.appDefault == true)]")).hasSize(1);

        // Create the firm without choosing a mandi: the app default is used
        MockHttpServletResponse created = browser.post("/api/v1/firms", body("name", "Ramesh Traders",
                "ownerName", "Ramesh Kumar", "mobile", mobile, "city", "Khanna", "pincode", "141401"));
        assertThat(created.getStatus()).isEqualTo(201);
        String firmPublicId = data(created, ".id");
        assertThat(created.getHeader("Location")).isEqualTo("/api/v1/firms/" + firmPublicId);
        assertThat((String) data(created, ".mandiNameEn")).isEqualTo(
                jdbc.queryForObject("SELECT name_en FROM mandis WHERE is_app_default", String.class));

        MockHttpServletResponse after = browser.get("/api/v1/me");
        assertThat((String) data(after, ".activeFirmId")).isEqualTo(firmPublicId);
        assertThat((String) data(after, ".firms[0].role")).isEqualTo("OWNER");

        // Everything the new firm starts with (sql/v1 README section 4)
        Long firmId = jdbc.queryForObject("SELECT id FROM firms WHERE public_id = ?::uuid", Long.class, firmPublicId);
        assertThat(count("SELECT count(*) FROM ledger_accounts WHERE firm_id = ?", firmId)).isEqualTo(26);
        assertThat(count("SELECT count(*) FROM ledger_accounts WHERE firm_id = ? AND system_key IS NOT NULL", firmId)).isEqualTo(15);
        assertThat(count("SELECT count(*) FROM expense_categories WHERE firm_id = ? AND system_key IS NOT NULL", firmId)).isEqualTo(10);
        assertThat(count("SELECT count(*) FROM money_accounts WHERE firm_id = ? AND type = 'cash'", firmId)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM godowns WHERE firm_id = ? AND is_default AND name = 'Main godown'", firmId)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM firm_memberships WHERE firm_id = ? AND role = 'owner' AND status = 'active'", firmId)).isEqualTo(1);
        assertThat(jdbc.queryForList("SELECT starter_key FROM firm_roles WHERE firm_id = ? ORDER BY id", String.class, firmId))
                .containsExactly("staff", "buying_agent", "accountant", "godown_keeper");
        for (StarterRoles.Role starter : StarterRoles.ALL) {
            assertThat(jdbc.queryForList("""
                    SELECT p.permission_key FROM firm_role_permissions p JOIN firm_roles r ON r.id = p.firm_role_id
                    WHERE r.firm_id = ? AND r.starter_key = ?""", String.class, firmId, starter.key()))
                    .as(starter.key())
                    .containsExactlyInAnyOrderElementsOf(starter.permissions().stream().map(Permission::key).toList());
        }
        assertThat(count("SELECT count(*) FROM firm_membership_permissions p JOIN firm_memberships m ON m.id = p.firm_membership_id WHERE m.firm_id = ?",
                firmId)).isZero();
        assertThat(count("""
                SELECT count(*) FROM firm_mandis fm JOIN mandis m ON m.id = fm.mandi_id
                WHERE fm.firm_id = ? AND fm.is_default AND fm.applied_standard_version = m.standard_settings_version
                  AND fm.part_bag_mode = m.part_bag_mode AND fm.part_bag_min_kg IS NOT DISTINCT FROM m.part_bag_min_kg""", firmId)).isEqualTo(1);
        int standardCharges = count("""
                SELECT count(*) FROM standard_charge_rules s JOIN mandis m ON m.id = s.mandi_id
                WHERE m.is_app_default AND s.is_active""");
        assertThat(count("SELECT count(*) FROM charge_rules WHERE firm_id = ? AND source_standard_rule_id IS NOT NULL", firmId))
                .isEqualTo(standardCharges).isPositive();
        // A "paid by firm" standard charge points at the firm's own category with the same key
        assertThat(count("""
                SELECT count(*) FROM charge_rules r
                JOIN standard_charge_rules s ON s.id = r.source_standard_rule_id
                JOIN expense_categories c ON c.id = r.expense_category_id
                WHERE r.firm_id = ? AND r.treatment = 'firm_pays' AND c.system_key = s.expense_category_key""", firmId)).isPositive();
        assertThat(count("SELECT count(*) FROM charge_rules WHERE firm_id = ? AND effective_from = (SELECT go_live_date FROM firms WHERE id = ?)",
                firmId, firmId)).isEqualTo(standardCharges);
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'firm' AND action = 'create'", firmId)).isEqualTo(1);

        // Log out: the session is gone
        assertThat(browser.post("/api/v1/auth/logout", "{}").getStatus()).isEqualTo(204);
        assertThat(code(browser.get("/api/v1/me"))).isEqualTo("UNAUTHORIZED");

        // Log in again: the firm opens by itself
        MockHttpServletResponse login = browser.post("/api/v1/auth/login", body("mobile", mobile, "password", "mandi@123"));
        assertThat(login.getStatus()).isEqualTo(200);
        assertThat((String) data(login, ".activeFirmId")).isEqualTo(firmPublicId);
    }

    @Test
    void fifthWrongPasswordBlocksLoginEvenWithTheRightOne() throws Exception {
        String mobile = newMobile();
        registered(mobile, "right-password");
        Browser browser = new Browser().open();

        for (int i = 1; i <= 4; i++) {
            MockHttpServletResponse wrong = browser.post("/api/v1/auth/login", body("mobile", mobile, "password", "wrong-" + i));
            assertThat(wrong.getStatus()).isEqualTo(401);
            assertThat(code(wrong)).isEqualTo("INVALID_CREDENTIALS");
        }
        MockHttpServletResponse fifth = browser.post("/api/v1/auth/login", body("mobile", mobile, "password", "wrong-5"));
        assertThat(fifth.getStatus()).isEqualTo(429);
        assertThat(code(fifth)).isEqualTo("LOGIN_BLOCKED");
        assertThat(code(browser.post("/api/v1/auth/login", body("mobile", mobile, "password", "right-password"))))
                .isEqualTo("LOGIN_BLOCKED");
        assertThat(count("""
                SELECT count(*) FROM audit_log a JOIN users u ON u.id = a.user_id
                WHERE u.mobile = ? AND a.action = 'login_blocked' AND a.firm_id IS NULL""", "+91" + mobile)).isEqualTo(1);

        clock.advance(Duration.ofMinutes(15));
        assertThat(browser.post("/api/v1/auth/login", body("mobile", mobile, "password", "right-password")).getStatus())
                .isEqualTo(200);
    }

    @Test
    void unknownMobileAndWrongPasswordLookTheSame() throws Exception {
        Browser browser = new Browser().open();
        MockHttpServletResponse unknown = browser.post("/api/v1/auth/login", body("mobile", newMobile(), "password", "whatever1"));
        assertThat(unknown.getStatus()).isEqualTo(401);
        assertThat(code(unknown)).isEqualTo("INVALID_CREDENTIALS");
    }

    @Test
    void forgottenPasswordEndsEveryOldSession() throws Exception {
        String mobile = newMobile();
        Browser phone = registered(mobile, "old-password");
        assertThat(phone.get("/api/v1/me").getStatus()).isEqualTo(200);

        Browser desk = new Browser().open();
        assertThat(desk.post("/api/v1/auth/password-reset", body("mobile", mobile)).getStatus()).isEqualTo(200);

        // Setting a password without a verified code is refused
        assertThat(code(desk.post("/api/v1/auth/password-reset/complete", body("password", "new-password"))))
                .isEqualTo("PASSWORD_RESET_NOT_VERIFIED");

        assertThat(desk.post("/api/v1/auth/password-reset/verify",
                body("mobile", mobile, "code", sms.lastCodeFor(mobile))).getStatus()).isEqualTo(204);
        MockHttpServletResponse tooShort = desk.post("/api/v1/auth/password-reset/complete", body("password", "short"));
        assertThat(tooShort.getStatus()).isEqualTo(422);
        assertThat((String) JsonPath.read(tooShort.getContentAsString(), "$.errors[0].code")).isEqualTo("TOO_SHORT");
        assertThat(desk.post("/api/v1/auth/password-reset/complete", body("password", "new-password")).getStatus())
                .isEqualTo(204);

        assertThat(code(phone.get("/api/v1/me"))).isEqualTo("UNAUTHORIZED");   // logged out everywhere
        assertThat(code(desk.post("/api/v1/auth/login", body("mobile", mobile, "password", "old-password"))))
                .isEqualTo("INVALID_CREDENTIALS");
        assertThat(desk.post("/api/v1/auth/login", body("mobile", mobile, "password", "new-password")).getStatus())
                .isEqualTo(200);
    }

    @Test
    void myAccountSavesTheProfileAndChangesThePasswordAndTheMobileNumber() throws Exception {
        String mobile = newMobile();
        Browser phone = registered(mobile, "first-password");
        Browser desk = new Browser().open();
        assertThat(desk.post("/api/v1/auth/login", body("mobile", mobile, "password", "first-password")).getStatus()).isEqualTo(200);

        // Profile: name required; contact details optional and cleaned; the alternate number is not the sign-in number
        assertThat(putJson(phone, "/api/v1/me/profile", body("name", " ")).getStatus()).isEqualTo(422);
        MockHttpServletResponse badEmail = putJson(phone, "/api/v1/me/profile", body("name", "Ramesh", "email", "not-an-email"));
        assertThat((String) JsonPath.read(badEmail.getContentAsString(), "$.errors[0].field")).isEqualTo("email");
        assertThat((String) JsonPath.read(putJson(phone, "/api/v1/me/profile", body("name", "Ramesh", "alternateMobile", mobile))
                .getContentAsString(), "$.errors[0].field")).isEqualTo("alternateMobile");
        String alternate = newMobile();
        MockHttpServletResponse saved = putJson(phone, "/api/v1/me/profile", body("name", "  Ramesh   Kumar ", "email", "r@example.com",
                "alternateMobile", alternate, "city", "Khanna", "state", "Punjab", "address", ""));
        assertThat(saved.getStatus()).isEqualTo(200);
        assertThat((String) data(saved, ".name")).isEqualTo("Ramesh Kumar");
        assertThat((String) data(saved, ".alternateMobile")).isEqualTo("+91" + alternate);
        assertThat((Object) data(saved, ".address")).isNull();
        assertThat((String) data(desk.get("/api/v1/me"), ".city")).isEqualTo("Khanna");

        // Password: a wrong current one is refused and counts towards the login block; the other sessions end
        assertThat(code(putJson(phone, "/api/v1/me/password", body("currentPassword", "nope-nope", "newPassword", "second-password"))))
                .isEqualTo("WRONG_PASSWORD");
        assertThat(count("SELECT failed_login_count FROM users WHERE mobile = ?", "+91" + mobile)).isEqualTo(1);
        assertThat(putJson(phone, "/api/v1/me/password", body("currentPassword", "first-password", "newPassword", "short")).getStatus())
                .isEqualTo(422);
        assertThat(putJson(phone, "/api/v1/me/password", body("currentPassword", "first-password", "newPassword", "second-password"))
                .getStatus()).isEqualTo(204);
        assertThat(phone.get("/api/v1/me").getStatus()).isEqualTo(200);            // this session stays
        assertThat(code(desk.get("/api/v1/me"))).isEqualTo("UNAUTHORIZED");       // the others end
        assertThat(count("SELECT failed_login_count FROM users WHERE mobile = ?", "+91" + mobile)).isZero();

        // Mobile number: the password, then the code sent to the new number
        String taken = newMobile();
        registered(taken, "someone-else");
        assertThat(code(phone.post("/api/v1/me/mobile", body("newMobile", mobile, "password", "second-password")))).isEqualTo("SAME_MOBILE");
        assertThat(code(phone.post("/api/v1/me/mobile", body("newMobile", taken, "password", "second-password")))).isEqualTo("MOBILE_IN_USE");
        String next = alternate;   // the alternate number becomes the sign-in number: the alternate is then cleared
        assertThat(code(phone.post("/api/v1/me/mobile", body("newMobile", next, "password", "first-password")))).isEqualTo("WRONG_PASSWORD");
        assertThat(phone.post("/api/v1/me/mobile", body("newMobile", next, "password", "second-password")).getStatus()).isEqualTo(200);
        assertThat(code(phone.post("/api/v1/me/mobile/verify", body("newMobile", next, "code", "000000")))).isEqualTo("OTP_INVALID");
        MockHttpServletResponse moved = phone.post("/api/v1/me/mobile/verify", body("newMobile", next, "code", sms.lastCodeFor(next)));
        assertThat(moved.getStatus()).isEqualTo(200);
        assertThat((String) data(moved, ".mobile")).isEqualTo("+91" + next);
        assertThat((Object) data(moved, ".alternateMobile")).isNull();

        Browser later = new Browser().open();
        assertThat(code(later.post("/api/v1/auth/login", body("mobile", mobile, "password", "second-password")))).isEqualTo("INVALID_CREDENTIALS");
        assertThat(later.post("/api/v1/auth/login", body("mobile", next, "password", "second-password")).getStatus()).isEqualTo(200);
        assertThat(count("""
                SELECT count(*) FROM audit_log a JOIN users u ON u.id = a.entity_id
                WHERE a.firm_id IS NULL AND a.entity_type = 'user' AND a.action = 'update' AND u.mobile = ?""", "+91" + next))
                .isEqualTo(3);
    }

    @Test
    void codesAreRateLimited() throws Exception {
        String mobile = newMobile();
        Browser browser = new Browser().open();
        browser.post("/api/v1/auth/register", body("name", "Suresh", "mobile", mobile, "password", "mandi@123"));

        MockHttpServletResponse tooSoon = browser.post("/api/v1/auth/otp/resend", body("mobile", mobile, "purpose", "REGISTER"));
        assertThat(tooSoon.getStatus()).isEqualTo(429);
        assertThat(code(tooSoon)).isEqualTo("OTP_RESEND_TOO_SOON");

        for (int sent = 2; sent <= 5; sent++) {
            clock.advance(Duration.ofSeconds(31));
            assertThat(browser.post("/api/v1/auth/otp/resend", body("mobile", mobile, "purpose", "REGISTER")).getStatus())
                    .isEqualTo(200);
        }
        clock.advance(Duration.ofSeconds(31));
        assertThat(code(browser.post("/api/v1/auth/otp/resend", body("mobile", mobile, "purpose", "REGISTER"))))
                .isEqualTo("OTP_LIMIT_REACHED");
        clock.advance(Duration.ofHours(1));
    }

    @Test
    void registeringAnExistingNumberIsRefused() throws Exception {
        String mobile = newMobile();
        registered(mobile, "mandi@123");
        MockHttpServletResponse again = new Browser().open().post("/api/v1/auth/register",
                body("name", "Someone else", "mobile", mobile, "password", "other-pass"));
        assertThat(again.getStatus()).isEqualTo(409);
        assertThat(code(again)).isEqualTo("MOBILE_ALREADY_REGISTERED");
    }

    @Test
    void writesWithoutTheCsrfTokenAreRefused() throws Exception {
        MockHttpServletResponse response = mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON).content(body("mobile", newMobile(), "password", "x")))
                .andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(code(response)).isEqualTo("CSRF_TOKEN_INVALID");
    }

    @Test
    void protectedEndpointsNeedLogin() throws Exception {
        MockHttpServletResponse response = mvc.perform(get("/api/v1/mandis")).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(code(response)).isEqualTo("UNAUTHORIZED");
        assertThat((String) JsonPath.read(response.getContentAsString(), "$.meta.requestId")).isNotBlank();
    }

    @Test
    void aUserCannotOpenSomeoneElsesFirm() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmId = data(owner.post("/api/v1/firms", body("name", "Owner's firm", "mobile", ownerMobile)), ".id");

        Browser stranger = registered(newMobile(), "mandi@123");
        MockHttpServletResponse refused = stranger.send(put("/api/v1/me/active-firm")
                .contentType(MediaType.APPLICATION_JSON).content(body("firmId", firmId)));
        assertThat(refused.getStatus()).isEqualTo(404);
        assertThat(code(refused)).isEqualTo("FIRM_NOT_FOUND");

        MockHttpServletResponse unknownMandi = stranger.post("/api/v1/firms",
                body("name", "X", "mobile", newMobile(), "mandiId", UUID.randomUUID().toString()));
        assertThat(code(unknownMandi)).isEqualTo("MANDI_NOT_FOUND");
    }

    @Test
    void switchingToOwnFirmWorks() throws Exception {
        String mobile = newMobile();
        Browser browser = registered(mobile, "mandi@123");
        List<String> ids = new ArrayList<>();
        ids.add(data(browser.post("/api/v1/firms", body("name", "First", "mobile", mobile)), ".id"));
        ids.add(data(browser.post("/api/v1/firms", body("name", "Second", "mobile", mobile)), ".id"));
        assertThat((String) data(browser.get("/api/v1/me"), ".activeFirmId")).isEqualTo(ids.get(1));

        MockHttpServletResponse switched = browser.send(put("/api/v1/me/active-firm")
                .contentType(MediaType.APPLICATION_JSON).content(body("firmId", ids.get(0))));
        assertThat(switched.getStatus()).isEqualTo(200);
        assertThat((String) data(switched, ".name")).isEqualTo("First");
        assertThat((String) data(browser.get("/api/v1/me"), ".activeFirmId")).isEqualTo(ids.get(0));
    }

    // ------------------------------------------------------------------ firm settings

    private MockHttpServletResponse putJson(Browser browser, String path, String json) throws Exception {
        return browser.send(put(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** An active staff member with the Staff role's ticks, as adding someone in Settings -> Users gives them. */
    private void addStaff(Long firmId, String mobile) {
        jdbc.update("""
                INSERT INTO firm_memberships (firm_id, user_id, role, status)
                SELECT ?, id, 'staff', 'active' FROM users WHERE mobile = ?""", firmId, "+91" + mobile);
        setTicks(firmId, mobile, StarterRoles.STAFF.permissions());
    }

    /** Replaces a staff member's ticks. */
    private void setTicks(Long firmId, String mobile, java.util.Collection<Permission> ticks) {
        Long membership = jdbc.queryForObject("SELECT m.id FROM firm_memberships m JOIN users u ON u.id = m.user_id"
                + " WHERE m.firm_id = ? AND u.mobile = ?", Long.class, firmId, "+91" + mobile);
        jdbc.update("DELETE FROM firm_membership_permissions WHERE firm_membership_id = ?", membership);
        jdbc.update("INSERT INTO firm_membership_permissions (firm_membership_id, permission_key) SELECT ?, unnest(string_to_array(?, ','))",
                membership, ticks.stream().map(Permission::key).collect(java.util.stream.Collectors.joining(",")));
    }

    private Long firmIdOf(String publicId) {
        return jdbc.queryForObject("SELECT id FROM firms WHERE public_id = ?::uuid", Long.class, publicId);
    }

    @Test
    void ownerReadsAndChangesTheFirmProfile() throws Exception {
        String mobile = newMobile();
        Browser owner = registered(mobile, "mandi@123");
        String firmId = data(owner.post("/api/v1/firms", body("name", "Settings Firm", "mobile", mobile)), ".id");

        MockHttpServletResponse settings = owner.get("/api/v1/firm-settings");
        assertThat(settings.getStatus()).isEqualTo(200);
        assertThat((String) data(settings, ".id")).isEqualTo(firmId);
        assertThat((String) data(settings, ".stockReceiptMode")).isEqualTo("ON_CONFIRM");
        assertThat((String) data(settings, ".defaultBillLanguage")).isEqualTo("EN");
        assertThat((Integer) data(settings, ".fyStartMonth")).isEqualTo(4);
        assertThat((String) data(settings, ".godowns[0].name")).isEqualTo("Main godown");
        assertThat((Boolean) data(settings, ".godowns[0].isDefault")).isTrue();
        assertThat((Boolean) data(settings, ".mandis[0].isDefault")).isTrue();
        List<String> numbers = data(settings, ".numbering[*].next");
        assertThat(numbers).hasSize(5);
        assertThat(numbers.getFirst()).matches("P/\\d{4}-\\d{2}/0001");

        MockHttpServletResponse changed = putJson(owner, "/api/v1/firm-settings/profile", body(
                "name", "Settings Firm & Sons", "mobile", "+91 " + mobile, "city", "Khanna", "pincode", "141401"));
        assertThat(changed.getStatus()).isEqualTo(200);
        assertThat((String) data(changed, ".name")).isEqualTo("Settings Firm & Sons");
        assertThat((String) data(changed, ".mobile")).isEqualTo("+91" + mobile);
        assertThat((String) data(changed, ".city")).isEqualTo("Khanna");
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'firm' AND action = 'update'",
                firmIdOf(firmId))).isEqualTo(1);
        // Saving the same values again changes nothing and records nothing
        putJson(owner, "/api/v1/firm-settings/profile", body(
                "name", "Settings Firm & Sons", "mobile", mobile, "city", "Khanna", "pincode", "141401"));
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'firm' AND action = 'update'",
                firmIdOf(firmId))).isEqualTo(1);

        MockHttpServletResponse badPin = putJson(owner, "/api/v1/firm-settings/profile",
                body("name", "X", "mobile", mobile, "pincode", "01234"));
        assertThat(badPin.getStatus()).isEqualTo(422);
        MockHttpServletResponse badMobile = putJson(owner, "/api/v1/firm-settings/profile",
                body("name", "X", "mobile", "12345"));
        assertThat(badMobile.getStatus()).isEqualTo(422);
        assertThat((String) data(owner.get("/api/v1/firm-settings"), ".name")).isEqualTo("Settings Firm & Sons");
    }

    @Test
    void ownerChangesDefaultsAndModes() throws Exception {
        String mobile = newMobile();
        Browser owner = registered(mobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Defaults Firm", "mobile", mobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String secondGodown = jdbc.queryForObject(
                "INSERT INTO godowns (firm_id, name) VALUES (?, 'Back godown') RETURNING public_id::text", String.class, firmId);
        String otherMandi = jdbc.queryForObject("""
                INSERT INTO mandis (name_en, name_hi, district, state) VALUES ('IT Rajpura ' || ?, 'आईटी राजपुरा', 'Patiala', 'Punjab')
                RETURNING public_id::text""", String.class, firmPublicId);
        jdbc.update("INSERT INTO firm_mandis (firm_id, mandi_id) SELECT ?, id FROM mandis WHERE public_id = ?::uuid",
                firmId, otherMandi);

        MockHttpServletResponse changed = putJson(owner, "/api/v1/firm-settings/preferences", body(
                "stockReceiptMode", "ON_RECEIPT", "defaultBillLanguage", "HI",
                "defaultGodownId", secondGodown, "defaultMandiId", otherMandi));
        assertThat(changed.getStatus()).isEqualTo(200);
        assertThat((String) data(changed, ".stockReceiptMode")).isEqualTo("ON_RECEIPT");
        assertThat((String) data(changed, ".defaultBillLanguage")).isEqualTo("HI");
        assertThat((String) data(changed, ".godowns[0].id")).isEqualTo(secondGodown);
        assertThat((Boolean) data(changed, ".godowns[0].isDefault")).isTrue();
        assertThat((Boolean) data(changed, ".godowns[1].isDefault")).isFalse();
        assertThat((String) data(changed, ".mandis[0].id")).isEqualTo(otherMandi);
        assertThat(count("SELECT count(*) FROM godowns WHERE firm_id = ? AND is_default", firmId)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM firm_mandis WHERE firm_id = ? AND is_default", firmId)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'firm' AND action = 'update'",
                firmId)).isEqualTo(1);

        MockHttpServletResponse unknownGodown = putJson(owner, "/api/v1/firm-settings/preferences", body(
                "stockReceiptMode", "ON_RECEIPT", "defaultBillLanguage", "HI",
                "defaultGodownId", UUID.randomUUID().toString(), "defaultMandiId", otherMandi));
        assertThat(unknownGodown.getStatus()).isEqualTo(404);
        assertThat(code(unknownGodown)).isEqualTo("GODOWN_NOT_FOUND");

        MockHttpServletResponse unknownMandi = putJson(owner, "/api/v1/firm-settings/preferences", body(
                "stockReceiptMode", "ON_RECEIPT", "defaultBillLanguage", "HI",
                "defaultGodownId", secondGodown, "defaultMandiId", UUID.randomUUID().toString()));
        assertThat(code(unknownMandi)).isEqualTo("MANDI_NOT_FOUND");

        MockHttpServletResponse missing = putJson(owner, "/api/v1/firm-settings/preferences",
                body("stockReceiptMode", "ON_RECEIPT"));
        assertThat(missing.getStatus()).isEqualTo(422);

        // Back to "on confirmation": allowed, no purchase is waiting for its stock
        MockHttpServletResponse back = putJson(owner, "/api/v1/firm-settings/preferences", body(
                "stockReceiptMode", "ON_CONFIRM", "defaultBillLanguage", "HI",
                "defaultGodownId", secondGodown, "defaultMandiId", otherMandi));
        assertThat(back.getStatus()).isEqualTo(200);
        assertThat((String) data(back, ".stockReceiptMode")).isEqualTo("ON_CONFIRM");
    }

    @Test
    void staffCanReadSettingsButNotChangeThem() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Staffed Firm", "mobile", ownerMobile)), ".id");

        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        addStaff(firmIdOf(firmPublicId), staffMobile);

        MockHttpServletResponse noFirm = staff.get("/api/v1/firm-settings");
        assertThat(noFirm.getStatus()).isEqualTo(409);
        assertThat(code(noFirm)).isEqualTo("NO_ACTIVE_FIRM");

        assertThat(putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);
        MockHttpServletResponse read = staff.get("/api/v1/firm-settings");
        assertThat(read.getStatus()).isEqualTo(200);

        MockHttpServletResponse refused = putJson(staff, "/api/v1/firm-settings/profile",
                body("name", "Taken over", "mobile", staffMobile));
        assertThat(refused.getStatus()).isEqualTo(403);
        assertThat(code(refused)).isEqualTo("PERMISSION_REQUIRED");

        // Removed from the firm: the session still names it, but it is closed to them
        jdbc.update("UPDATE firm_memberships SET status = 'deactivated' WHERE firm_id = ? AND role = 'staff'",
                firmIdOf(firmPublicId));
        MockHttpServletResponse gone = staff.get("/api/v1/firm-settings");
        assertThat(gone.getStatus()).isEqualTo(404);
        assertThat(code(gone)).isEqualTo("FIRM_NOT_FOUND");
    }

    // ------------------------------------------------------------------ godowns

    private MockHttpServletResponse postEmpty(Browser browser, String path) throws Exception {
        return browser.send(post(path));
    }

    @Test
    void ownerManagesGodowns() throws Exception {
        String mobile = newMobile();
        Browser owner = registered(mobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Godown Firm", "mobile", mobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);

        MockHttpServletResponse start = owner.get("/api/v1/godowns");
        assertThat(start.getStatus()).isEqualTo(200);
        assertThat((List<String>) data(start, ".godowns[*].name")).containsExactly("Main godown");
        String main = data(start, ".godowns[0].id");

        MockHttpServletResponse added = owner.post("/api/v1/godowns", body("name", "  Back   godown ", "address", "GT Road"));
        assertThat(added.getStatus()).isEqualTo(201);
        assertThat((String) data(added, ".name")).isEqualTo("Back godown");
        assertThat((String) data(added, ".stockValue")).isEqualTo("0");
        String back = data(added, ".id");

        MockHttpServletResponse duplicate = owner.post("/api/v1/godowns", body("name", "BACK GODOWN"));
        assertThat(duplicate.getStatus()).isEqualTo(409);
        assertThat(code(duplicate)).isEqualTo("GODOWN_NAME_TAKEN");
        assertThat(owner.post("/api/v1/godowns", body("name", "   ")).getStatus()).isEqualTo(422);

        MockHttpServletResponse renamed = putJson(owner, "/api/v1/godowns/" + back, body("name", "Highway godown", "address", ""));
        assertThat(renamed.getStatus()).isEqualTo(200);
        assertThat((String) data(renamed, ".name")).isEqualTo("Highway godown");
        assertThat((Object) data(renamed, ".address")).isNull();
        // A different case of its own name is fine
        assertThat(putJson(owner, "/api/v1/godowns/" + back, body("name", "HIGHWAY godown")).getStatus()).isEqualTo(200);
        assertThat(putJson(owner, "/api/v1/godowns/" + back, body("name", "Highway godown")).getStatus()).isEqualTo(200);

        MockHttpServletResponse madeDefault = owner.send(put("/api/v1/godowns/" + back + "/default"));
        assertThat(madeDefault.getStatus()).isEqualTo(200);
        assertThat((Boolean) data(madeDefault, ".isDefault")).isTrue();
        assertThat((List<String>) data(owner.get("/api/v1/godowns"), ".godowns[*].name")).containsExactly("Highway godown", "Main godown");
        assertThat(count("SELECT count(*) FROM godowns WHERE firm_id = ? AND is_default", firmId)).isEqualTo(1);
        assertThat((String) data(owner.get("/api/v1/firm-settings"), ".godowns[0].id")).isEqualTo(back);

        MockHttpServletResponse isDefault = postEmpty(owner, "/api/v1/godowns/" + back + "/deactivate");
        assertThat(isDefault.getStatus()).isEqualTo(409);
        assertThat(code(isDefault)).isEqualTo("GODOWN_IS_DEFAULT");

        MockHttpServletResponse deactivated = postEmpty(owner, "/api/v1/godowns/" + main + "/deactivate");
        assertThat(deactivated.getStatus()).isEqualTo(200);
        assertThat((Boolean) data(deactivated, ".isActive")).isFalse();
        assertThat((List<String>) data(owner.get("/api/v1/firm-settings"), ".godowns[*].name")).containsExactly("Highway godown");
        MockHttpServletResponse inactiveDefault = owner.send(put("/api/v1/godowns/" + main + "/default"));
        assertThat(code(inactiveDefault)).isEqualTo("GODOWN_INACTIVE");
        // Its name stays taken while it is deactivated
        assertThat(code(owner.post("/api/v1/godowns", body("name", "main godown")))).isEqualTo("GODOWN_NAME_TAKEN");

        assertThat((Boolean) data(postEmpty(owner, "/api/v1/godowns/" + main + "/reactivate"), ".isActive")).isTrue();
        owner.send(put("/api/v1/godowns/" + main + "/default"));

        // Stock in the Highway godown: shown on the list, and it blocks deactivation
        Long highwayId = jdbc.queryForObject("SELECT id FROM godowns WHERE public_id = ?::uuid", Long.class, back);
        Long cropId = jdbc.queryForObject("SELECT id FROM crops WHERE firm_id IS NULL ORDER BY id LIMIT 1", Long.class);
        jdbc.update("""
                INSERT INTO stock_balances (firm_id, godown_id, crop_id, quantity_kg, bag_count, total_value, avg_cost_per_kg)
                VALUES (?, ?, ?, 4000, 80, 100000, 25)""", firmId, highwayId, cropId);
        MockHttpServletResponse withStock = owner.get("/api/v1/godowns");
        assertThat((String) data(withStock, ".godowns[1].stock[0].quantityKg")).isEqualTo("4000.000");
        assertThat((String) data(withStock, ".godowns[1].stockValue")).isEqualTo("100000.00");
        MockHttpServletResponse hasStock = postEmpty(owner, "/api/v1/godowns/" + back + "/deactivate");
        assertThat(code(hasStock)).isEqualTo("GODOWN_HAS_STOCK");

        assertThat(code(postEmpty(owner, "/api/v1/godowns/" + UUID.randomUUID() + "/deactivate"))).isEqualTo("GODOWN_NOT_FOUND");
        assertThat(owner.get("/api/v1/godowns/not-a-uuid").getStatus()).isIn(400, 404, 405);
        assertThat(putJson(owner, "/api/v1/godowns/not-a-uuid", body("name", "X")).getStatus()).isEqualTo(400);
        // create, rename x3 (two real changes + back), default x2, deactivate, reactivate
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'godown'", firmId)).isGreaterThanOrEqualTo(7);
    }

    @Test
    void anotherFirmsGodownIsNotFound() throws Exception {
        String mobile = newMobile();
        Browser owner = registered(mobile, "mandi@123");
        owner.post("/api/v1/firms", body("name", "Own Firm", "mobile", mobile));
        String mine = data(owner.get("/api/v1/godowns"), ".godowns[0].id");

        String otherMobile = newMobile();
        Browser other = registered(otherMobile, "mandi@123");
        other.post("/api/v1/firms", body("name", "Other Firm", "mobile", otherMobile));
        MockHttpServletResponse refused = putJson(other, "/api/v1/godowns/" + mine, body("name", "Mine now"));
        assertThat(refused.getStatus()).isEqualTo(404);
        assertThat(code(refused)).isEqualTo("GODOWN_NOT_FOUND");
    }

    @Test
    void staffSeeGodownsButCannotChangeThem() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Staff Godowns", "mobile", ownerMobile)), ".id");
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        addStaff(firmIdOf(firmPublicId), staffMobile);
        putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId));

        MockHttpServletResponse list = staff.get("/api/v1/godowns");
        assertThat(list.getStatus()).isEqualTo(200);
        MockHttpServletResponse refused = staff.post("/api/v1/godowns", body("name", "Staff godown"));
        assertThat(refused.getStatus()).isEqualTo(403);
        assertThat(code(refused)).isEqualTo("PERMISSION_REQUIRED");
    }

    // ------------------------------------------------------------------ crops

    private static String json(Object... keyValues) {
        return body(keyValues);
    }

    @Test
    void ownerManagesCropsAndBagWeights() throws Exception {
        String mobile = newMobile();
        Browser owner = registered(mobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Crop Firm", "mobile", mobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);

        MockHttpServletResponse start = owner.get("/api/v1/crops");
        assertThat(start.getStatus()).isEqualTo(200);
        List<Boolean> systemFlags = data(start, ".crops[*].isSystem");
        assertThat(systemFlags).isNotEmpty().containsOnly(true);
        String systemId = data(start, ".crops[0].id");
        String systemName = data(start, ".crops[0].nameEn");

        MockHttpServletResponse added = owner.post("/api/v1/crops", json("nameEn", " Guar ", "nameHi", "", "bagWeightKg", "40"));
        assertThat(added.getStatus()).isEqualTo(201);
        assertThat((String) data(added, ".nameEn")).isEqualTo("Guar");
        assertThat((Object) data(added, ".nameHi")).isNull();
        assertThat((Boolean) data(added, ".isSystem")).isFalse();
        assertThat(new java.math.BigDecimal((String) data(added, ".bagWeightKg"))).isEqualByComparingTo("40");
        String guar = data(added, ".id");

        assertThat(code(owner.post("/api/v1/crops", json("nameEn", "GUAR")))).isEqualTo("CROP_NAME_TAKEN");
        assertThat(code(owner.post("/api/v1/crops", json("nameEn", systemName.toLowerCase())))).isEqualTo("CROP_NAME_TAKEN");
        assertThat(owner.post("/api/v1/crops", json("nameEn", "Bajra", "bagWeightKg", "0")).getStatus()).isEqualTo(422);
        assertThat(owner.post("/api/v1/crops", json("nameEn", "Bajra", "bagWeightKg", "12.3456")).getStatus()).isEqualTo(422);
        assertThat(owner.post("/api/v1/crops", json("nameEn", "Bajra", "bagWeightKg", "lots")).getStatus()).isEqualTo(400);

        MockHttpServletResponse renamed = putJson(owner, "/api/v1/crops/" + guar, json("nameEn", "Guar seed", "nameHi", "ग्वार"));
        assertThat(renamed.getStatus()).isEqualTo(200);
        assertThat((String) data(renamed, ".nameHi")).isEqualTo("ग्वार");

        // System crop: the firm sets its bag weight, but cannot rename or deactivate it
        java.sql.Timestamp before = jdbc.queryForObject("SELECT settings_changed_at FROM firms WHERE id = ?", java.sql.Timestamp.class, firmId);
        clock.advance(Duration.ofSeconds(5));
        MockHttpServletResponse weighed = putJson(owner, "/api/v1/crops/" + systemId + "/bag-weight", json("bagWeightKg", "37.5"));
        assertThat(weighed.getStatus()).isEqualTo(200);
        assertThat(new java.math.BigDecimal((String) data(weighed, ".bagWeightKg"))).isEqualByComparingTo("37.5");
        java.sql.Timestamp after = jdbc.queryForObject("SELECT settings_changed_at FROM firms WHERE id = ?", java.sql.Timestamp.class, firmId);
        assertThat(after).isAfter(before);
        assertThat(code(putJson(owner, "/api/v1/crops/" + systemId, json("nameEn", "Mine")))).isEqualTo("CROP_IS_SYSTEM");
        assertThat(code(owner.send(post("/api/v1/crops/" + systemId + "/deactivate")))).isEqualTo("CROP_IS_SYSTEM");
        MockHttpServletResponse cleared = putJson(owner, "/api/v1/crops/" + systemId + "/bag-weight", json("bagWeightKg", null));
        assertThat((Object) data(cleared, ".bagWeightKg")).isNull();
        assertThat(count("SELECT count(*) FROM firm_crop_defaults WHERE firm_id = ?", firmId)).isEqualTo(1);   // Guar's

        // In stock: cannot be deactivated
        Long guarId = jdbc.queryForObject("SELECT id FROM crops WHERE public_id = ?::uuid", Long.class, guar);
        Long godownId = jdbc.queryForObject("SELECT id FROM godowns WHERE firm_id = ? AND is_default", Long.class, firmId);
        jdbc.update("INSERT INTO stock_balances (firm_id, godown_id, crop_id, quantity_kg, total_value) VALUES (?, ?, ?, 500, 12000)",
                firmId, godownId, guarId);
        assertThat(code(owner.send(post("/api/v1/crops/" + guar + "/deactivate")))).isEqualTo("CROP_HAS_STOCK");
        jdbc.update("UPDATE stock_balances SET quantity_kg = 0, total_value = 0 WHERE firm_id = ? AND crop_id = ?", firmId, guarId);

        MockHttpServletResponse off = owner.send(post("/api/v1/crops/" + guar + "/deactivate"));
        assertThat((Boolean) data(off, ".isActive")).isFalse();
        List<String> names = data(owner.get("/api/v1/crops"), ".crops[*].nameEn");
        assertThat(names.getLast()).isEqualTo("Guar seed");
        assertThat((Boolean) data(owner.send(post("/api/v1/crops/" + guar + "/reactivate")), ".isActive")).isTrue();
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'crop'", firmId)).isEqualTo(6);

        // Another firm never sees this firm's crop
        String otherMobile = newMobile();
        Browser other = registered(otherMobile, "mandi@123");
        other.post("/api/v1/firms", body("name", "Other Crop Firm", "mobile", otherMobile));
        assertThat((List<String>) data(other.get("/api/v1/crops"), ".crops[*].nameEn")).doesNotContain("Guar seed");
        assertThat(code(putJson(other, "/api/v1/crops/" + guar + "/bag-weight", json("bagWeightKg", "10")))).isEqualTo("CROP_NOT_FOUND");
        // ...and can use the same name for its own
        assertThat(other.post("/api/v1/crops", json("nameEn", "Guar seed")).getStatus()).isEqualTo(201);
    }

    @Test
    void staffSeeCropsButCannotChangeThem() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Staff Crops", "mobile", ownerMobile)), ".id");
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        addStaff(firmIdOf(firmPublicId), staffMobile);
        putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId));

        assertThat(code(staff.post("/api/v1/crops", json("nameEn", "Staff crop")))).isEqualTo("PERMISSION_REQUIRED");
    }

    // ------------------------------------------------------------------ mandis and charges

    /** The firm's default mandi id, read from the API. */
    private String defaultMandi(Browser browser) throws Exception {
        return data(browser.get("/api/v1/firm-mandis"), ".mandis[0].id");
    }

    private static String plusDays(String isoDate, int days) {
        return java.time.LocalDate.parse(isoDate).plusDays(days).toString();
    }

    /** The one rule matching a JsonPath filter, from a rules response. */
    private static Map<String, Object> rule(MockHttpServletResponse rules, String list, String filter) throws Exception {
        List<Map<String, Object>> found = JsonPath.read(rules.getContentAsString(), "$.data." + list + "[?(" + filter + ")]");
        assertThat(found).as(list + " " + filter).hasSize(1);
        return found.getFirst();
    }

    @Test
    void ownerChangesChargesWeightRoundingAndBagWeightsFromADate() throws Exception {
        String mobile = newMobile();
        Browser owner = registered(mobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Charges Firm", "mobile", mobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);

        MockHttpServletResponse mandis = owner.get("/api/v1/firm-mandis");
        assertThat(mandis.getStatus()).isEqualTo(200);
        assertThat((List<?>) data(mandis, ".mandis")).hasSize(1);
        assertThat((Boolean) data(mandis, ".mandis[0].isDefault")).isTrue();
        assertThat((Boolean) data(mandis, ".mandis[0].standardUpdateAvailable")).isFalse();
        String mandi = data(mandis, ".mandis[0].id");
        assertThat((List<String>) data(mandis, ".available[*].id")).doesNotContain(mandi);
        String base = "/api/v1/firm-mandis/" + mandi;

        // The copy made when the firm was created
        MockHttpServletResponse start = owner.get(base + "/rules");
        assertThat(start.getStatus()).isEqualTo(200);
        String today = data(start, ".today");
        assertThat((List<Boolean>) data(start, ".charges[*].fromStandard")).isNotEmpty().containsOnly(true);
        assertThat((List<?>) data(start, ".expenseCategories")).hasSize(10);
        String weighment = ((List<String>) data(start, ".expenseCategories[?(@.systemKey == 'WEIGHMENT')].id")).getFirst();

        // Add a sale charge: wrong treatment, missing category and a percentage over 100 are refused
        assertThat(owner.post(base + "/charges", body("appliesTo", "SALE", "nameEn", "Loading", "basis", "PER_QUINTAL",
                "rate", "3", "treatment", "DEDUCT_FROM_FARMER", "effectiveFrom", today)).getStatus()).isEqualTo(422);
        assertThat(owner.post(base + "/charges", body("appliesTo", "SALE", "nameEn", "Loading", "basis", "PER_QUINTAL",
                "rate", "3", "treatment", "FIRM_PAYS", "effectiveFrom", today)).getStatus()).isEqualTo(422);
        assertThat(owner.post(base + "/charges", body("appliesTo", "PURCHASE", "nameEn", "Commission", "basis", "PERCENT",
                "rate", "120", "treatment", "DEDUCT_FROM_FARMER", "effectiveFrom", today)).getStatus()).isEqualTo(422);
        MockHttpServletResponse added = owner.post(base + "/charges", body("appliesTo", "SALE", "nameEn", " Loading ",
                "nameHi", "लदाई", "basis", "PER_QUINTAL", "rate", "3.50", "treatment", "FIRM_PAYS",
                "expenseCategoryId", weighment, "effectiveFrom", today));
        assertThat(added.getStatus()).isEqualTo(200);
        Map<String, Object> loading = rule(added, "charges", "@.nameEn == 'Loading'");
        assertThat(loading.get("rate")).isEqualTo("3.5");
        assertThat(loading.get("expenseCategoryId")).isEqualTo(weighment);
        assertThat(loading.get("fromStandard")).isEqualTo(false);
        assertThat(loading.get("effectiveTo")).isNull();

        // Change the mandi fee from a later date: the old rule ends the day before; the source stays
        String feeId = (String) rule(start, "charges", "@.nameEn == 'Mandi fee'").get("id");
        java.sql.Timestamp before = jdbc.queryForObject("SELECT settings_changed_at FROM firms WHERE id = ?", java.sql.Timestamp.class, firmId);
        clock.advance(Duration.ofSeconds(5));
        String later = plusDays(today, 10);
        MockHttpServletResponse changed = putJson(owner, base + "/charges/" + feeId, body("nameEn", "Mandi fee", "nameHi", "मंडी शुल्क",
                "basis", "PERCENT", "rate", "1.5", "treatment", "DEDUCT_FROM_FARMER", "effectiveFrom", later));
        assertThat(changed.getStatus()).isEqualTo(200);
        assertThat(rule(changed, "charges", "@.id == '" + feeId + "'").get("effectiveTo")).isEqualTo(plusDays(today, 9));
        Map<String, Object> newFee = rule(changed, "charges", "@.nameEn == 'Mandi fee' && @.effectiveFrom == '" + later + "'");
        assertThat(newFee.get("rate")).isEqualTo("1.5");
        assertThat(newFee.get("fromStandard")).isEqualTo(true);
        assertThat(jdbc.queryForObject("SELECT settings_changed_at FROM firms WHERE id = ?", java.sql.Timestamp.class, firmId)).isAfter(before);

        // The ended rule cannot change again; the new one cannot be followed before it starts
        assertThat(code(putJson(owner, base + "/charges/" + feeId, body("nameEn", "Mandi fee", "basis", "PERCENT", "rate", "2",
                "treatment", "DEDUCT_FROM_FARMER", "effectiveFrom", plusDays(today, 20))))).isEqualTo("RULE_ENDED");
        String newFeeId = (String) newFee.get("id");
        assertThat(code(putJson(owner, base + "/charges/" + newFeeId, body("nameEn", "Mandi fee", "basis", "PERCENT", "rate", "2",
                "treatment", "DEDUCT_FROM_FARMER", "effectiveFrom", plusDays(today, 5))))).isEqualTo("RULE_DATE_BEFORE_START");
        // Same start date: the new terms replace the rule (it stays, marked inactive)
        MockHttpServletResponse replaced = putJson(owner, base + "/charges/" + newFeeId, body("nameEn", "Mandi fee", "basis", "PERCENT",
                "rate", "1.4", "treatment", "DEDUCT_FROM_FARMER", "effectiveFrom", later));
        assertThat(rule(replaced, "charges", "@.id == '" + newFeeId + "'").get("isActive")).isEqualTo(false);
        assertThat(rule(replaced, "charges", "@.nameEn == 'Mandi fee' && @.isActive == true && @.effectiveFrom == '" + later + "'")
                .get("rate")).isEqualTo("1.4");

        // A rule a later change has closed can still be stopped earlier, but not after its last day
        assertThat(code(owner.post(base + "/charges/" + feeId + "/end", body("from", plusDays(today, 11))))).isEqualTo("RULE_ENDED");
        MockHttpServletResponse shortened = owner.post(base + "/charges/" + feeId + "/end", body("from", plusDays(today, 5)));
        assertThat(shortened.getStatus()).isEqualTo(200);
        assertThat(rule(shortened, "charges", "@.id == '" + feeId + "'").get("effectiveTo")).isEqualTo(plusDays(today, 4));

        // Nothing on or before the lock date
        jdbc.update("UPDATE firms SET lock_date = ?::date WHERE id = ?", today, firmId);
        assertThat(code(owner.post(base + "/charges", body("appliesTo", "PURCHASE", "nameEn", "Hamali", "basis", "PER_BAG",
                "rate", "4", "treatment", "DEDUCT_FROM_FARMER", "effectiveFrom", today)))).isEqualTo("RULE_DATE_LOCKED");
        jdbc.update("UPDATE firms SET lock_date = NULL WHERE id = ?", firmId);

        // Stop the weight deduction from tomorrow: today is its last day
        String weightId = data(start, ".weightRules[0].id");
        MockHttpServletResponse stopped = owner.post(base + "/weight-rules/" + weightId + "/end", body("from", plusDays(today, 1)));
        assertThat(stopped.getStatus()).isEqualTo(200);
        assertThat(rule(stopped, "weightRules", "@.id == '" + weightId + "'").get("effectiveTo")).isEqualTo(today);
        MockHttpServletResponse weightAdded = owner.post(base + "/weight-rules", body("cropId", null, "basis", "PER_QUINTAL_KG",
                "value", "0.25", "effectiveFrom", plusDays(today, 1)));
        assertThat(rule(weightAdded, "weightRules", "@.basis == 'PER_QUINTAL_KG'").get("value")).isEqualTo("0.25");

        // Rounding: one rule per target on any date
        String roundingId = data(start, ".roundingRules[0].id");
        String target = data(start, ".roundingRules[0].target");
        assertThat(code(owner.post(base + "/rounding-rules", body("target", target, "precision", "0.5", "mode", "DOWN",
                "effectiveFrom", plusDays(today, 1))))).isEqualTo("RULE_OVERLAP");
        MockHttpServletResponse rounded = putJson(owner, base + "/rounding-rules/" + roundingId, body("precision", "0.5", "mode", "DOWN",
                "effectiveFrom", plusDays(today, 1)));
        assertThat(rounded.getStatus()).isEqualTo(200);
        assertThat(rule(rounded, "roundingRules", "@.isActive == true && @.effectiveTo == null").get("precision")).isEqualTo("0.5");

        // A crop's bag weight in this mandi: change it, then end it
        String cropId = data(start, ".bagWeights[0].crop.id");
        MockHttpServletResponse bag = putJson(owner, base + "/bag-weights/" + cropId, body("bagWeightKg", "52", "effectiveFrom", plusDays(today, 1)));
        assertThat(bag.getStatus()).isEqualTo(200);
        assertThat(rule(bag, "bagWeights", "@.effectiveTo == null").get("bagWeightKg")).isEqualTo("52");
        assertThat(putJson(owner, base + "/bag-weights/" + cropId, body("bagWeightKg", "0", "effectiveFrom", plusDays(today, 2))).getStatus())
                .isEqualTo(422);
        MockHttpServletResponse noBag = putJson(owner, base + "/bag-weights/" + cropId, body("bagWeightKg", null, "effectiveFrom", plusDays(today, 3)));
        assertThat((List<?>) JsonPath.read(noBag.getContentAsString(), "$.data.bagWeights[?(@.effectiveTo == null && @.isActive == true)]")).isEmpty();

        // Part-filled bags and the weight used for the amount
        assertThat(putJson(owner, base + "/options", body("amountWeightBasis", "GROSS_WEIGHT", "partBagMode", "FROM_KG")).getStatus())
                .isEqualTo(422);
        MockHttpServletResponse options = putJson(owner, base + "/options", body("amountWeightBasis", "GROSS_WEIGHT",
                "partBagMode", "FROM_KG", "partBagMinKg", "12.50"));
        assertThat(options.getStatus()).isEqualTo(200);
        assertThat((String) data(options, ".partBagMinKg")).isEqualTo("12.5");
        assertThat((String) data(options, ".amountWeightBasis")).isEqualTo("GROSS_WEIGHT");

        // Refused changes leave no trace; each accepted one is audited
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type IN "
                + "('charge_rule', 'weight_deduction_rule', 'rounding_rule', 'mandi_crop_default', 'firm_mandi')", firmId)).isEqualTo(14);

        // Another firm on the same mandi cannot reach this firm's rules
        String otherMobile = newMobile();
        Browser other = registered(otherMobile, "mandi@123");
        other.post("/api/v1/firms", body("name", "Other Charges Firm", "mobile", otherMobile));
        String otherBase = "/api/v1/firm-mandis/" + defaultMandi(other);
        assertThat(code(putJson(other, otherBase + "/charges/" + newFeeId, body("nameEn", "Mandi fee", "basis", "PERCENT", "rate", "9",
                "treatment", "DEDUCT_FROM_FARMER", "effectiveFrom", later)))).isEqualTo("RULE_NOT_FOUND");
    }

    @Test
    void staffSeeMandiRulesButCannotChangeThem() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Staff Mandi", "mobile", ownerMobile)), ".id");
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        addStaff(firmIdOf(firmPublicId), staffMobile);
        putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId));

        String base = "/api/v1/firm-mandis/" + defaultMandi(staff);
        MockHttpServletResponse rules = staff.get(base + "/rules");
        String today = data(rules, ".today");
        assertThat(code(staff.post(base + "/charges", body("appliesTo", "PURCHASE", "nameEn", "Hamali", "basis", "PER_BAG",
                "rate", "4", "treatment", "DEDUCT_FROM_FARMER", "effectiveFrom", today)))).isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(staff.get(base + "/standard-update"))).isEqualTo("PERMISSION_REQUIRED");
    }

    @Test
    void ownerAddsAMandiThenAppliesItsStandardUpdateFromADate() throws Exception {
        // A second mandi with version 1 of its standard settings
        String name = "IT Rajpura " + UUID.randomUUID().toString().substring(0, 8);
        Long mandiId = jdbc.queryForObject("""
                INSERT INTO mandis (name_en, district, state, standard_settings_version, standard_settings_published_at)
                VALUES (?, 'Patiala', 'Punjab', 1, now()) RETURNING id""", Long.class, name);
        Long cropId = jdbc.queryForObject("SELECT id FROM crops WHERE name_en = 'IT Wheat' AND firm_id IS NULL", Long.class);
        Long feeId = jdbc.queryForObject("""
                INSERT INTO standard_charge_rules (mandi_id, applies_to, name_en, basis, rate, treatment, sort_order, changed_in_version)
                VALUES (?, 'purchase', 'Market fee', 'percent', 1, 'deduct_from_farmer', 1, 1) RETURNING id""", Long.class, mandiId);
        Long bagId = jdbc.queryForObject("""
                INSERT INTO standard_charge_rules (mandi_id, applies_to, name_en, basis, rate, treatment, sort_order, changed_in_version)
                VALUES (?, 'purchase', 'Bag charge', 'per_bag', 2, 'deduct_from_farmer', 2, 1) RETURNING id""", Long.class, mandiId);
        jdbc.update("""
                INSERT INTO standard_rounding_rules (mandi_id, target, precision, mode, changed_in_version)
                VALUES (?, 'net_weight', 1, 'half_down', 1)""", mandiId);
        Long wheatId = jdbc.queryForObject("""
                INSERT INTO standard_crop_defaults (mandi_id, crop_id, bag_weight_kg, changed_in_version)
                VALUES (?, ?, 50, 1) RETURNING id""", Long.class, mandiId, cropId);
        String mandi = jdbc.queryForObject("SELECT public_id::text FROM mandis WHERE id = ?", String.class, mandiId);

        String mobile = newMobile();
        Browser owner = registered(mobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Two Mandis", "mobile", mobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);

        assertThat((List<String>) data(owner.get("/api/v1/firm-mandis"), ".available[*].id")).contains(mandi);
        MockHttpServletResponse added = owner.post("/api/v1/firm-mandis", body("mandiId", mandi));
        assertThat(added.getStatus()).isEqualTo(201);
        assertThat((Boolean) data(added, ".isDefault")).isFalse();
        assertThat((Boolean) data(added, ".standardUpdateAvailable")).isFalse();
        assertThat(code(owner.post("/api/v1/firm-mandis", body("mandiId", mandi)))).isEqualTo("MANDI_ALREADY_ADDED");

        String base = "/api/v1/firm-mandis/" + mandi;
        MockHttpServletResponse rules = owner.get(base + "/rules");
        String today = data(rules, ".today");
        assertThat((List<String>) data(rules, ".charges[*].nameEn")).containsExactly("Market fee", "Bag charge");
        assertThat((List<String>) data(rules, ".charges[*].effectiveFrom")).containsOnly(today);

        MockHttpServletResponse madeDefault = putJson(owner, base + "/default", "{}");
        assertThat((Boolean) data(madeDefault, ".isDefault")).isTrue();
        assertThat((String) data(owner.get("/api/v1/firm-mandis"), ".mandis[0].id")).isEqualTo(mandi);
        assertThat(count("SELECT count(*) FROM firm_mandis WHERE firm_id = ? AND is_default", firmId)).isEqualTo(1);

        // The platform publishes version 2: fee 1 -> 1.25, bag charge removed, a new sale charge, bag weight 50 -> 52
        jdbc.update("UPDATE standard_charge_rules SET rate = 1.25, changed_in_version = 2 WHERE id = ?", feeId);
        jdbc.update("UPDATE standard_charge_rules SET is_active = false, changed_in_version = 2 WHERE id = ?", bagId);
        jdbc.update("""
                INSERT INTO standard_charge_rules (mandi_id, applies_to, name_en, basis, rate, treatment, sort_order, changed_in_version)
                VALUES (?, 'sale', 'Cess', 'fixed', 100, 'other_party', 3, 2)""", mandiId);
        jdbc.update("UPDATE standard_crop_defaults SET bag_weight_kg = 52, changed_in_version = 2 WHERE id = ?", wheatId);
        jdbc.update("UPDATE mandis SET standard_settings_version = 2, standard_settings_published_at = now() WHERE id = ?", mandiId);

        MockHttpServletResponse listed = owner.get("/api/v1/firm-mandis");
        assertThat((Boolean) data(listed, ".mandis[0].standardUpdateAvailable")).isTrue();
        assertThat((Object) data(listed, ".mandis[0].standardPublishedAt")).isNotNull();

        MockHttpServletResponse preview = owner.get(base + "/standard-update");
        assertThat(preview.getStatus()).isEqualTo(200);
        assertThat((Integer) data(preview, ".version")).isEqualTo(2);
        assertThat((Integer) data(preview, ".appliedVersion")).isEqualTo(1);
        assertThat((List<?>) data(preview, ".charges")).hasSize(3);
        assertThat((List<String>) data(preview, ".charges[?(@.current.nameEn == 'Market fee')].standard.rate")).containsExactly("1.25");
        assertThat((List<String>) data(preview, ".charges[?(@.standard.nameEn == 'Cess')].standard.treatment")).containsExactly("OTHER_PARTY");
        assertThat((List<String>) data(preview, ".bagWeights[*].standard.bagWeightKg")).containsExactly("52");
        assertThat((List<?>) data(preview, ".roundingRules")).isEmpty();

        String from = plusDays(today, 2);
        jdbc.update("UPDATE firms SET lock_date = ?::date WHERE id = ?", today, firmId);
        assertThat(code(owner.post(base + "/standard-update", body("effectiveFrom", today)))).isEqualTo("RULE_DATE_LOCKED");
        MockHttpServletResponse applied = owner.post(base + "/standard-update", body("effectiveFrom", from));
        assertThat(applied.getStatus()).isEqualTo(200);
        String dayBefore = plusDays(today, 1);
        assertThat(rule(applied, "charges", "@.nameEn == 'Market fee' && @.rate == '1'").get("effectiveTo")).isEqualTo(dayBefore);
        assertThat(rule(applied, "charges", "@.nameEn == 'Market fee' && @.rate == '1.25'").get("effectiveFrom")).isEqualTo(from);
        assertThat(rule(applied, "charges", "@.nameEn == 'Bag charge'").get("effectiveTo")).isEqualTo(dayBefore);
        assertThat(rule(applied, "charges", "@.nameEn == 'Cess'").get("appliesTo")).isEqualTo("SALE");
        assertThat(rule(applied, "bagWeights", "@.effectiveTo == null").get("bagWeightKg")).isEqualTo("52");
        assertThat(rule(applied, "roundingRules", "@.effectiveTo == null").get("effectiveFrom")).isEqualTo(today);   // unchanged

        assertThat((Boolean) data(owner.get("/api/v1/firm-mandis"), ".mandis[0].standardUpdateAvailable")).isFalse();
        assertThat(code(owner.post(base + "/standard-update", body("effectiveFrom", from)))).isEqualTo("NO_STANDARD_UPDATE");
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND action = 'apply_standard'", firmId)).isEqualTo(1);
        jdbc.update("UPDATE firms SET lock_date = NULL WHERE id = ?", firmId);
    }

    // ------------------------------------------------------------------ farmers

    @Test
    void staffAndOwnerKeepFarmers() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Farmer Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        addStaff(firmId, staffMobile);
        putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId));

        // Staff add a farmer: names and places tidied, the number stored like user numbers
        MockHttpServletResponse added = staff.post("/api/v1/farmers", body("name", "  Gurpreet   Singh ",
                "mobile", "+91 98140-11223", "villageCity", " Ikolaha ", "email", "", "notes", "Pays in cash"));
        assertThat(added.getStatus()).isEqualTo(201);
        assertThat((String) data(added, ".type")).isEqualTo("FARMER");
        assertThat((String) data(added, ".name")).isEqualTo("Gurpreet Singh");
        assertThat((String) data(added, ".mobile")).isEqualTo("+919814011223");
        assertThat((String) data(added, ".villageCity")).isEqualTo("Ikolaha");
        assertThat((Object) data(added, ".email")).isNull();
        assertThat((String) data(added, ".balance")).isEqualTo("0.00");
        assertThat((Object) data(added, ".lastActivityOn")).isNull();
        assertThat((Boolean) data(added, ".isActive")).isTrue();
        String gurpreet = data(added, ".id");

        MockHttpServletResponse invalid = owner.post("/api/v1/farmers", body("name", " ", "mobile", "12345", "email", "not-an-email"));
        assertThat(invalid.getStatus()).isEqualTo(422);
        assertThat((List<String>) JsonPath.read(invalid.getContentAsString(), "$.errors[*].field")).contains("name");
        MockHttpServletResponse badDetails = owner.post("/api/v1/farmers", body("name", "X", "mobile", "12345", "email", "not-an-email"));
        assertThat((List<String>) JsonPath.read(badDetails.getContentAsString(), "$.errors[*].field")).containsExactlyInAnyOrder("mobile", "email");

        // Families share a phone: a second farmer with the same number is allowed, and found by the check
        MockHttpServletResponse kuldeep = owner.post("/api/v1/farmers", body("name", "Kuldeep Kumar", "mobile", "098140 11223",
                "villageCity", "Bhadla"));
        assertThat(kuldeep.getStatus()).isEqualTo(201);
        String kuldeepId = data(kuldeep, ".id");
        jdbc.update("INSERT INTO parties (firm_id, party_type, name, mobile) VALUES (?, 'client', 'Bharat Rice Mill', '+919814011223')", firmId);
        MockHttpServletResponse same = owner.get("/api/v1/parties/same-mobile?mobile=98140 11223");   // MockMvc encodes the space
        assertThat((List<String>) data(same, ".parties[*].name")).containsExactly("Bharat Rice Mill", "Gurpreet Singh", "Kuldeep Kumar");
        assertThat((List<String>) data(same, ".parties[*].type")).containsExactly("CLIENT", "FARMER", "FARMER");
        MockHttpServletResponse others = staff.get("/api/v1/parties/same-mobile?mobile=9814011223&except=" + gurpreet);
        assertThat((List<String>) data(others, ".parties[*].name")).containsExactly("Bharat Rice Mill", "Kuldeep Kumar");
        assertThat((List<?>) data(owner.get("/api/v1/parties/same-mobile?mobile=123"), ".parties")).isEmpty();

        // The list holds farmers only, by name
        MockHttpServletResponse list = staff.get("/api/v1/farmers");
        assertThat(list.getStatus()).isEqualTo(200);
        assertThat((List<String>) data(list, ".parties[*].name")).containsExactly("Gurpreet Singh", "Kuldeep Kumar");

        MockHttpServletResponse edited = putJson(staff, "/api/v1/farmers/" + kuldeepId, body("name", "Kuldeep Kumar",
                "mobile", "", "villageCity", "Bhadla", "district", "Ludhiana", "state", "Punjab", "address", "Near the gurdwara"));
        assertThat(edited.getStatus()).isEqualTo(200);
        assertThat((Object) data(edited, ".mobile")).isNull();
        assertThat((String) data(edited, ".district")).isEqualTo("Ludhiana");
        assertThat((String) data(owner.get("/api/v1/farmers/" + kuldeepId), ".address")).isEqualTo("Near the gurdwara");

        // A purchase owes Gurpreet 12,000: shown, and it blocks deactivation until a payment settles it
        Long partyId = jdbc.queryForObject("SELECT id FROM parties WHERE public_id = ?::uuid", Long.class, gurpreet);
        Long payable = jdbc.queryForObject("SELECT id FROM ledger_accounts WHERE firm_id = ? AND system_key = 'farmer_payable'",
                Long.class, firmId);
        postToParty(firmId, payable, partyId, "2026-11-20", "0", "12000");
        MockHttpServletResponse owed = owner.get("/api/v1/farmers/" + gurpreet);
        assertThat((String) data(owed, ".balance")).isEqualTo("12000.00");
        assertThat((String) data(owed, ".lastActivityOn")).isEqualTo("2026-11-20");
        assertThat((String) data(owner.get("/api/v1/farmers"), ".parties[0].balance")).isEqualTo("12000.00");
        MockHttpServletResponse hasBalance = postEmpty(staff, "/api/v1/farmers/" + gurpreet + "/deactivate");
        assertThat(hasBalance.getStatus()).isEqualTo(409);
        assertThat(code(hasBalance)).isEqualTo("PARTY_HAS_BALANCE");

        postToParty(firmId, payable, partyId, "2026-11-25", "12000", "0");
        MockHttpServletResponse deactivated = postEmpty(staff, "/api/v1/farmers/" + gurpreet + "/deactivate");
        assertThat(deactivated.getStatus()).isEqualTo(200);
        assertThat((Boolean) data(deactivated, ".isActive")).isFalse();
        assertThat((String) data(deactivated, ".balance")).isEqualTo("0.00");
        assertThat((String) data(deactivated, ".lastActivityOn")).isEqualTo("2026-11-25");
        // Still listed (the screen hides it from pickers), and it comes back
        assertThat((List<Boolean>) data(owner.get("/api/v1/farmers"), ".parties[*].isActive")).containsExactly(false, true);
        assertThat((Boolean) data(postEmpty(owner, "/api/v1/farmers/" + gurpreet + "/reactivate"), ".isActive")).isTrue();

        // A client's id is not a farmer; another firm's farmer does not exist for this firm
        String clientId = jdbc.queryForObject("SELECT public_id::text FROM parties WHERE firm_id = ? AND party_type = 'client'",
                String.class, firmId);
        assertThat(code(owner.get("/api/v1/farmers/" + clientId))).isEqualTo("PARTY_NOT_FOUND");
        String otherMobile = newMobile();
        Browser other = registered(otherMobile, "mandi@123");
        other.post("/api/v1/firms", body("name", "Other Farmer Firm", "mobile", otherMobile));
        MockHttpServletResponse refused = putJson(other, "/api/v1/farmers/" + gurpreet, body("name", "Mine now"));
        assertThat(refused.getStatus()).isEqualTo(404);
        assertThat(code(refused)).isEqualTo("PARTY_NOT_FOUND");
        assertThat((List<?>) data(other.get("/api/v1/farmers"), ".parties")).isEmpty();
        assertThat(owner.get("/api/v1/farmers/not-a-uuid").getStatus()).isEqualTo(400);

        // create x2, edit, deactivate, reactivate (the refused calls write nothing)
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'party'", firmId)).isEqualTo(5);
        assertThat(count("SELECT count(*) FROM parties WHERE firm_id = ? AND created_by IS NOT NULL", firmId)).isEqualTo(2);
    }

    @Test
    void clientsAreKeptLikeFarmersWithTheBalanceTheOtherWay() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Client Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);

        MockHttpServletResponse added = owner.post("/api/v1/clients", body("name", " Bharat  Rice Mill ", "mobile", "94630 70815",
                "villageCity", "Samrala", "email", "accounts@bharatrice.example"));
        assertThat(added.getStatus()).isEqualTo(201);
        assertThat(added.getHeader("Location")).startsWith("/api/v1/clients/");
        assertThat((String) data(added, ".type")).isEqualTo("CLIENT");
        assertThat((String) data(added, ".name")).isEqualTo("Bharat Rice Mill");
        assertThat((String) data(added, ".email")).isEqualTo("accounts@bharatrice.example");
        String mill = data(added, ".id");
        MockHttpServletResponse farmer = owner.post("/api/v1/farmers", body("name", "Balwant Singh", "mobile", "9463070815"));
        String farmerId = data(farmer, ".id");

        // Each list holds its own type; a farmer's id is not a client, and the other way round
        assertThat((List<String>) data(owner.get("/api/v1/clients"), ".parties[*].name")).containsExactly("Bharat Rice Mill");
        assertThat((List<String>) data(owner.get("/api/v1/farmers"), ".parties[*].name")).containsExactly("Balwant Singh");
        assertThat(code(owner.get("/api/v1/clients/" + farmerId))).isEqualTo("PARTY_NOT_FOUND");
        assertThat(code(postEmpty(owner, "/api/v1/farmers/" + mill + "/deactivate"))).isEqualTo("PARTY_NOT_FOUND");
        // The number check spans both
        assertThat((List<String>) data(owner.get("/api/v1/parties/same-mobile?mobile=9463070815&except=" + mill), ".parties[*].type"))
                .containsExactly("FARMER");
        assertThat(code(owner.post("/api/v1/clients", body("name", "X", "email", "nope")))).isEqualTo("VALIDATION_FAILED");

        MockHttpServletResponse edited = putJson(owner, "/api/v1/clients/" + mill, body("name", "Bharat Rice Mill", "villageCity", "Samrala",
                "district", "Ludhiana", "notes", "Pays in 15 days"));
        assertThat((String) data(edited, ".notes")).isEqualTo("Pays in 15 days");
        assertThat((Object) data(edited, ".mobile")).isNull();

        // A sale on credit: the client owes the firm (a debit on Client receivable is a positive balance)
        Long partyId = jdbc.queryForObject("SELECT id FROM parties WHERE public_id = ?::uuid", Long.class, mill);
        Long receivable = jdbc.queryForObject("SELECT id FROM ledger_accounts WHERE firm_id = ? AND system_key = 'client_receivable'",
                Long.class, firmId);
        postToParty(firmId, receivable, partyId, "2026-11-22", "107800", "0");
        assertThat((String) data(owner.get("/api/v1/clients/" + mill), ".balance")).isEqualTo("107800.00");
        assertThat(code(postEmpty(owner, "/api/v1/clients/" + mill + "/deactivate"))).isEqualTo("PARTY_HAS_BALANCE");
        // It pays more than it owed: an advance from the client, still a balance
        postToParty(firmId, receivable, partyId, "2026-11-28", "0", "110000");
        MockHttpServletResponse advance = owner.get("/api/v1/clients");
        assertThat((String) data(advance, ".parties[0].balance")).isEqualTo("-2200.00");
        assertThat((String) data(advance, ".parties[0].lastActivityOn")).isEqualTo("2026-11-28");
        assertThat(code(postEmpty(owner, "/api/v1/clients/" + mill + "/deactivate"))).isEqualTo("PARTY_HAS_BALANCE");
        postToParty(firmId, receivable, partyId, "2026-11-29", "2200", "0");
        assertThat((Boolean) data(postEmpty(owner, "/api/v1/clients/" + mill + "/deactivate"), ".isActive")).isFalse();
        assertThat((Boolean) data(postEmpty(owner, "/api/v1/clients/" + mill + "/reactivate"), ".isActive")).isTrue();
    }

    // ------------------------------------------------------------------ lock date and year close

    @Test
    @SuppressWarnings("unchecked")
    void ownerLocksUnlocksAndClosesAYear() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Lock Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        // Live since June 2025: one ended year (2025-26) and the current one
        jdbc.update("UPDATE firms SET go_live_date = '2025-06-01' WHERE id = ?", firmId);
        jdbc.update("INSERT INTO sales (firm_id, sale_date) VALUES (?, '2026-01-15')", firmId);

        MockHttpServletResponse start = owner.get("/api/v1/lock");
        assertThat(start.getStatus()).isEqualTo(200);
        String today = data(start, ".today");
        assertThat((Object) data(start, ".lockDate")).isNull();
        assertThat((List<String>) data(start, ".years[*].financialYear")).containsExactly("2025-26", "2026-27");
        assertThat((Boolean) data(start, ".years[0].ended")).isTrue();
        assertThat((Boolean) data(start, ".years[1].ended")).isFalse();
        assertThat((Integer) data(start, ".years[0].openItems.drafts")).isEqualTo(1);
        assertThat((Integer) data(start, ".years[1].openItems.drafts")).isZero();

        // Staff see the lock but cannot change it
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        addStaff(firmId, staffMobile);
        putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId));
        assertThat(code(putJson(staff, "/api/v1/lock", body("lockDate", "2025-09-30")))).isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(staff.post("/api/v1/lock/close-year", body("financialYear", "2025-26")))).isEqualTo("PERMISSION_REQUIRED");

        // Never later than today
        assertThat(code(putJson(owner, "/api/v1/lock", body("lockDate", plusDays(today, 1))))).isEqualTo("LOCK_DATE_IN_FUTURE");
        MockHttpServletResponse locked = putJson(owner, "/api/v1/lock", body("lockDate", "2025-09-30"));
        assertThat((String) data(locked, ".lockDate")).isEqualTo("2025-09-30");
        assertThat((String) data(locked, ".history[0].type")).isEqualTo("LOCK");
        assertThat((Object) data(locked, ".history[0].oldLockDate")).isNull();
        assertThat((String) data(locked, ".history[0].user")).isNotBlank();
        assertThat((String) data(owner.get("/api/v1/firm-settings"), ".lockDate")).isEqualTo("2025-09-30");
        // The same date again changes nothing
        assertThat((List<?>) data(putJson(owner, "/api/v1/lock", body("lockDate", "2025-09-30")), ".history")).hasSize(1);

        // Moving it earlier is an unlock: a reason is required
        assertThat(code(putJson(owner, "/api/v1/lock", body("lockDate", "2025-06-30")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(putJson(owner, "/api/v1/lock", body("lockDate", "2025-06-30", "reason", "  ")))).isEqualTo("VALIDATION_FAILED");
        MockHttpServletResponse unlocked = putJson(owner, "/api/v1/lock", body("lockDate", "2025-06-30", "reason", "Fix  July bills"));
        assertThat((String) data(unlocked, ".history[0].type")).isEqualTo("UNLOCK");
        assertThat((String) data(unlocked, ".history[0].reason")).isEqualTo("Fix July bills");
        assertThat((String) data(unlocked, ".history[0].oldLockDate")).isEqualTo("2025-09-30");

        // A year closes only after it ends, once, and only a year of this firm
        assertThat(code(owner.post("/api/v1/lock/close-year", body("financialYear", "2026-27")))).isEqualTo("YEAR_NOT_ENDED");
        assertThat(code(owner.post("/api/v1/lock/close-year", body("financialYear", "2024-25")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(owner.post("/api/v1/lock/close-year", body("financialYear", "2025")))).isEqualTo("VALIDATION_FAILED");
        MockHttpServletResponse closed = owner.post("/api/v1/lock/close-year", body("financialYear", "2025-26"));
        assertThat(closed.getStatus()).isEqualTo(200);
        assertThat((String) data(closed, ".lockDate")).isEqualTo("2026-03-31");
        assertThat((Boolean) data(closed, ".years[0].closed")).isTrue();
        assertThat((String) data(closed, ".years[0].closedBy")).isNotBlank();
        assertThat((String) data(closed, ".history[0].type")).isEqualTo("YEAR_CLOSE");
        assertThat((String) data(closed, ".history[0].financialYear")).isEqualTo("2025-26");
        assertThat(code(owner.post("/api/v1/lock/close-year", body("financialYear", "2025-26")))).isEqualTo("YEAR_ALREADY_CLOSED");

        // Removing the lock is an unlock too; the year stays closed
        MockHttpServletResponse open = putJson(owner, "/api/v1/lock", body("lockDate", null, "reason", "CA asked for a correction"));
        assertThat((Object) data(open, ".lockDate")).isNull();
        assertThat((Boolean) data(open, ".years[0].closed")).isTrue();
        assertThat((List<String>) data(open, ".history[*].type")).containsExactly("UNLOCK", "YEAR_CLOSE", "UNLOCK", "LOCK");
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND action IN ('lock', 'unlock', 'year_close')", firmId))
                .isEqualTo(4);
    }

    // ------------------------------------------------------------------ cash/bank accounts and opening balances

    @Test
    @SuppressWarnings("unchecked")
    void ownerEntersOpeningBalancesThatPostToTheBooks() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Opening Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String goLive = data(owner.get("/api/v1/firm-settings"), ".goLiveDate");
        String fy = com.mandi.domain.policy.BusinessCalendar.financialYearOf(java.time.LocalDate.parse(goLive));

        // Cash comes with the firm; the owner adds a bank account with its own ledger account
        String cash = data(owner.get("/api/v1/money-accounts"), ".accounts[0].id");
        MockHttpServletResponse bank = owner.post("/api/v1/money-accounts", body("name", " SBI  Khanna ", "type", "BANK",
                "bankName", "State Bank of India", "accountNoLast4", "4521", "ifsc", "sbin0001234"));
        assertThat(bank.getStatus()).isEqualTo(201);
        assertThat((String) data(bank, ".name")).isEqualTo("SBI Khanna");
        assertThat((String) data(bank, ".ifsc")).isEqualTo("SBIN0001234");
        String bankId = data(bank, ".id");
        assertThat(jdbc.queryForObject("""
                SELECT l.code FROM money_accounts m JOIN ledger_accounts l ON l.id = m.ledger_account_id
                WHERE m.public_id = ?::uuid""", String.class, bankId)).isEqualTo("1102");
        assertThat(code(owner.post("/api/v1/money-accounts", body("name", "sbi khanna", "type", "BANK"))))
                .isEqualTo("MONEY_ACCOUNT_NAME_TAKEN");
        assertThat(code(owner.post("/api/v1/money-accounts", body("name", "HDFC", "type", "BANK", "ifsc", "HDFC123"))))
                .isEqualTo("VALIDATION_FAILED");
        assertThat((List<String>) data(owner.get("/api/v1/money-accounts"), ".accounts[*].name")).containsExactly("Cash", "SBI Khanna");

        String farmer = data(owner.post("/api/v1/farmers", body("name", "Gurmeet Singh", "villageCity", "Ikolaha")), ".id");
        String client = data(owner.post("/api/v1/clients", body("name", "Bharat Rice Mill")), ".id");
        String godown = data(owner.get("/api/v1/godowns"), ".godowns[0].id");
        String crop = data(owner.get("/api/v1/crops"), ".crops[0].id");
        MockHttpServletResponse start = owner.get("/api/v1/opening-balances");
        assertThat((Boolean) data(start, ".open")).isTrue();
        assertThat((List<?>) data(start, ".entries")).isEmpty();
        String category = data(start, ".expenseCategories[0].id");

        // One of each, dated on the go-live date
        MockHttpServletResponse cashIn = owner.post("/api/v1/opening-balances", body("type", "MONEY_ACCOUNT", "moneyAccountId", cash, "amount", "50000"));
        assertThat(cashIn.getStatus()).isEqualTo(201);
        assertThat((String) data(cashIn, ".asOfDate")).isEqualTo(goLive);
        assertThat((String) data(cashIn, ".moneyAccount.name")).isEqualTo("Cash");
        assertThat(code(owner.post("/api/v1/opening-balances", body("type", "MONEY_ACCOUNT", "moneyAccountId", cash, "amount", "1"))))
                .isEqualTo("OPENING_ALREADY_ENTERED");
        owner.post("/api/v1/opening-balances", body("type", "MONEY_ACCOUNT", "moneyAccountId", bankId, "amount", "-1200.50"));
        owner.post("/api/v1/opening-balances", body("type", "FARMER", "partyId", farmer, "amount", "25000", "notes", "Wheat, March"));
        String advance = data(owner.post("/api/v1/opening-balances", body("type", "FARMER", "partyId", farmer, "amount", "-3000")), ".id");
        owner.post("/api/v1/opening-balances", body("type", "CLIENT", "partyId", client, "amount", "107800"));
        MockHttpServletResponse stockIn = owner.post("/api/v1/opening-balances", body("type", "STOCK", "godownId", godown,
                "cropId", crop, "quantityKg", "10000.5", "bagCount", "200", "costPerKg", "24.5"));
        assertThat((String) data(stockIn, ".amount")).isEqualTo("245012.25");
        String stockEntry = data(stockIn, ".id");
        owner.post("/api/v1/opening-balances", body("type", "UNPAID_EXPENSE", "expenseCategoryId", category, "amount", "1500",
                "payeeName", "Raju transport"));

        // Refused: zero, paise beyond two places, a missing party, a client given as a farmer
        assertThat(code(owner.post("/api/v1/opening-balances", body("type", "FARMER", "partyId", farmer, "amount", "0")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(owner.post("/api/v1/opening-balances", body("type", "FARMER", "partyId", farmer, "amount", "1.234")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(owner.post("/api/v1/opening-balances", body("type", "FARMER", "amount", "10")))).isEqualTo("VALIDATION_FAILED");
        // Every bad field at once, so the dialog marks them all.
        MockHttpServletResponse badStock = owner.post("/api/v1/opening-balances", body("type", "STOCK", "quantityKg", "0", "costPerKg", "1.23456"));
        assertThat((List<String>) JsonPath.read(badStock.getContentAsString(), "$.errors[*].field"))
                .containsExactly("godownId", "cropId", "quantityKg", "costPerKg");
        assertThat(code(owner.post("/api/v1/opening-balances", body("type", "FARMER", "partyId", client, "amount", "10")))).isEqualTo("PARTY_NOT_FOUND");

        // The books: balanced, everything against Opening balance equity, parties and stock right
        assertThat(jdbc.queryForObject("SELECT sum(debit) - sum(credit) FROM journal_lines WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("""
                SELECT sum(l.credit) - sum(l.debit) FROM journal_lines l JOIN ledger_accounts a ON a.id = l.ledger_account_id
                WHERE l.firm_id = ? AND a.system_key = 'opening_balance_equity'""", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("378111.75");
        assertThat(count("SELECT count(*) FROM journal_entries WHERE firm_id = ? AND (entry_date <> ?::date OR financial_year <> ?)",
                firmId, goLive, fy)).isZero();
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("22000.00");
        assertThat((String) data(owner.get("/api/v1/clients/" + client), ".balance")).isEqualTo("107800.00");
        assertThat(jdbc.queryForMap("SELECT quantity_kg, bag_count, total_value, avg_cost_per_kg FROM stock_balances WHERE firm_id = ?", firmId))
                .satisfies(b -> {
                    assertThat((java.math.BigDecimal) b.get("quantity_kg")).isEqualByComparingTo("10000.5");
                    assertThat((Integer) b.get("bag_count")).isEqualTo(200);
                    assertThat((java.math.BigDecimal) b.get("total_value")).isEqualByComparingTo("245012.25");
                    assertThat((java.math.BigDecimal) b.get("avg_cost_per_kg")).isEqualByComparingTo("24.5");
                });

        // A wrong entry is cancelled with a reason: the mirror entry undoes it
        assertThat(code(owner.post("/api/v1/opening-balances/" + advance + "/cancel", body("reason", " ")))).isEqualTo("VALIDATION_FAILED");
        MockHttpServletResponse cancelled = owner.post("/api/v1/opening-balances/" + advance + "/cancel", body("reason", "Entered twice"));
        assertThat((String) data(cancelled, ".status")).isEqualTo("CANCELLED");
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("25000.00");
        assertThat(code(owner.post("/api/v1/opening-balances/" + advance + "/cancel", body("reason", "Again")))).isEqualTo("OPENING_ALREADY_CANCELLED");
        assertThat(count("SELECT count(*) FROM journal_entries WHERE firm_id = ? AND reverses_entry_id IS NOT NULL", firmId)).isEqualTo(1);

        // Stock already sold cannot be taken back out
        jdbc.update("UPDATE stock_balances SET quantity_kg = 5000 WHERE firm_id = ?", firmId);
        assertThat((List<Boolean>) data(owner.get("/api/v1/opening-balances"), ".entries[?(@.id == '" + stockEntry + "')].stockShort"))
                .containsExactly(true);
        assertThat(code(owner.post("/api/v1/opening-balances/" + stockEntry + "/cancel", body("reason", "Wrong crop")))).isEqualTo("STOCK_NOT_ENOUGH");
        jdbc.update("UPDATE stock_balances SET quantity_kg = 10000.5 WHERE firm_id = ?", firmId);
        assertThat((String) data(owner.post("/api/v1/opening-balances/" + stockEntry + "/cancel", body("reason", "Wrong crop")), ".status"))
                .isEqualTo("CANCELLED");
        assertThat(jdbc.queryForObject("SELECT quantity_kg FROM stock_balances WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        assertThat(count("SELECT count(*) FROM stock_movements WHERE firm_id = ? AND movement_type = 'reversal'", firmId)).isEqualTo(1);

        // Locked on the go-live date: nothing more changes
        putJson(owner, "/api/v1/lock", body("lockDate", goLive));
        assertThat((Boolean) data(owner.get("/api/v1/opening-balances"), ".open")).isFalse();
        assertThat(code(owner.post("/api/v1/opening-balances", body("type", "CLIENT", "partyId", client, "amount", "10")))).isEqualTo("DATE_LOCKED");
        assertThat(code(owner.post("/api/v1/opening-balances/" + data(cashIn, ".id") + "/cancel", body("reason", "x")))).isEqualTo("DATE_LOCKED");

        // After an unlock, a change dated in a closed year marks that year
        putJson(owner, "/api/v1/lock", body("lockDate", null, "reason", "Forgot a client"));
        jdbc.update("""
                INSERT INTO financial_year_closures (firm_id, financial_year, closed_by)
                SELECT ?, ?, id FROM users WHERE mobile = ?""", firmId, fy, "+91" + ownerMobile);
        owner.post("/api/v1/opening-balances", body("type", "CLIENT", "partyId", client, "amount", "500"));
        assertThat(count("SELECT count(*) FROM financial_year_closures WHERE firm_id = ? AND changed_after_close", firmId)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'opening_balance_entry'", firmId)).isEqualTo(10);
    }

    @Test
    @SuppressWarnings("unchecked")
    void staffDraftsAndConfirmsAPurchaseThatTheOwnerCancels() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Purchase Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String today = data(owner.get("/api/v1/firm-settings"), ".goLiveDate");
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        owner.post("/api/v1/firm-users", body("name", "Staff", "mobile", staffMobile, "role", "STAFF"));
        assertThat(putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);

        // Known rules for this firm's mandi, so the figures below do not depend on the standard settings
        String mandi = defaultMandi(owner);
        Long firmMandiId = jdbc.queryForObject("SELECT id FROM firm_mandis WHERE firm_id = ? AND is_default", Long.class, firmId);
        String crop = data(owner.get("/api/v1/crops"), ".crops[0].id");
        Long cropId = jdbc.queryForObject("SELECT id FROM crops WHERE public_id = ?::uuid", Long.class, crop);
        String godown = data(owner.get("/api/v1/godowns"), ".godowns[0].id");
        String cash = data(owner.get("/api/v1/money-accounts"), ".accounts[0].id");
        String farmer = data(owner.post("/api/v1/farmers", body("name", "Baldev Singh", "villageCity", "Rauni")), ".id");
        for (String table : List.of("charge_rules", "weight_deduction_rules", "rounding_rules", "mandi_crop_defaults")) {
            jdbc.update("UPDATE " + table + " SET is_active = false WHERE firm_id = ?", firmId);
        }
        Long weighment = jdbc.queryForObject("SELECT id FROM expense_categories WHERE firm_id = ? AND system_key = 'weighment'", Long.class, firmId);
        String bagsCategory = jdbc.queryForObject("SELECT public_id::text FROM expense_categories WHERE firm_id = ? AND system_key = 'bags'", String.class, firmId);
        jdbc.update("""
                INSERT INTO charge_rules (firm_id, firm_mandi_id, applies_to, name_en, basis, rate, treatment, expense_category_id,
                                          auto_apply, sort_order, effective_from)
                VALUES (?, ?, 'purchase', 'Mandi fee', 'percent', 1.25, 'deduct_from_farmer', NULL, true, 1, ?::date),
                       (?, ?, 'purchase', 'Labour', 'per_bag', 3, 'deduct_from_farmer', NULL, true, 2, ?::date),
                       (?, ?, 'purchase', 'Weighment', 'fixed', 50, 'firm_pays', ?, true, 3, ?::date),
                       (?, ?, 'purchase', 'Cleaning', 'per_quintal', 2, 'deduct_from_farmer', NULL, false, 4, ?::date)""",
                firmId, firmMandiId, today, firmId, firmMandiId, today, firmId, firmMandiId, weighment, today, firmId, firmMandiId, today);
        jdbc.update("INSERT INTO weight_deduction_rules (firm_id, firm_mandi_id, basis, value, effective_from) VALUES (?, ?, 'per_bag_kg', 0.5, ?::date)",
                firmId, firmMandiId, today);
        jdbc.update("INSERT INTO rounding_rules (firm_id, firm_mandi_id, target, precision, mode, effective_from) VALUES (?, ?, 'net_payable', 1, 'half_up', ?::date)",
                firmId, firmMandiId, today);
        jdbc.update("INSERT INTO mandi_crop_defaults (firm_id, firm_mandi_id, crop_id, bag_weight_kg, effective_from) VALUES (?, ?, ?, 50, ?::date)",
                firmId, firmMandiId, cropId, today);
        String labour = jdbc.queryForObject("SELECT public_id::text FROM charge_rules WHERE firm_id = ? AND is_active AND name_en = 'Labour'", String.class, firmId);

        // The rules a purchase today calculates with
        MockHttpServletResponse settings = staff.get("/api/v1/purchases/settings?mandiId=" + mandi + "&cropId=" + crop);
        assertThat(settings.getStatus()).isEqualTo(200);
        assertThat((String) data(settings, ".bagWeightDefault.value")).isEqualTo("50.000");
        assertThat((String) data(settings, ".bagWeightDefault.source")).isEqualTo("MANDI_CROP");
        assertThat((List<String>) data(settings, ".charges[*].nameEn")).containsExactly("Mandi fee", "Labour", "Weighment", "Cleaning");
        assertThat((List<Boolean>) data(settings, ".charges[?(@.nameEn == 'Cleaning')].autoApply")).containsExactly(false);
        assertThat((String) data(settings, ".rounding[0].target")).isEqualTo("NET_PAYABLE");

        // Staff saves a draft: 100 bags of 50 kg less 0.5 kg a bag, at 2400 a quintal; labour agreed at 299.60;
        // a one-off 120 for bags paid by the firm
        String draft = """
                {"purchaseDate":"%s","mandiId":"%s","farmerId":"%s","cropId":"%s","godownId":"%s","weightMode":"BAGS",
                 "bagCount":100,"rate":"2400","rateUnit":"PER_QUINTAL","vehicleCount":1,"vehicleNo":"PB10 XY 1",
                 "oneOffs":[{"key":"one-off-1","nameEn":"Bags","amount":"120","treatment":"FIRM_PAYS","expenseCategoryId":"%s"}],
                 "lines":[{"ruleId":"%s","removed":false,"overrideAmount":"299.60","overrideReason":"Agreed with farmer"}]}"""
                .formatted(today, mandi, farmer, crop, godown, bagsCategory, labour);
        MockHttpServletResponse saved = staff.post("/api/v1/purchases", draft);
        assertThat(saved.getStatus()).isEqualTo(201);
        String purchase = data(saved, ".id");
        assertThat((String) data(saved, ".status")).isEqualTo("DRAFT");
        assertThat((Object) data(saved, ".purchaseNo")).isNull();
        assertThat((String) data(saved, ".grossWeightKg.value")).isEqualTo("5000.000");
        assertThat((String) data(saved, ".netWeightKg.value")).isEqualTo("4950.000");
        assertThat((String) data(saved, ".grossAmount.value")).isEqualTo("118800.00");
        assertThat((String) data(saved, ".farmerDeductionsTotal")).isEqualTo("1784.60");
        assertThat((String) data(saved, ".firmChargesTotal")).isEqualTo("170.00");
        assertThat((String) data(saved, ".netPayable.unrounded")).isEqualTo("117015.400000");
        assertThat((String) data(saved, ".netPayable.value")).isEqualTo("117015.00");
        assertThat((List<String>) data(saved, ".lines[*].key")).containsExactly(
                jdbc.queryForObject("SELECT public_id::text FROM charge_rules WHERE firm_id = ? AND is_active AND name_en = 'Mandi fee'", String.class, firmId),
                labour,
                jdbc.queryForObject("SELECT public_id::text FROM charge_rules WHERE firm_id = ? AND is_active AND name_en = 'Weighment'", String.class, firmId),
                "one-off-1");
        assertThat((String) data(saved, ".choices.lines[0].overrideAmount")).isEqualTo("299.60");
        assertThat((Boolean) data(saved, ".editable")).isTrue();
        assertThat(count("SELECT count(*) FROM journal_entries WHERE firm_id = ?", firmId)).isZero();

        // Someone else's draft: staff cannot touch the owner's; the owner can touch anyone's
        String ownersDraft = data(owner.post("/api/v1/purchases", body("purchaseDate", today, "mandiId", mandi)), ".id");
        assertThat(code(putJson(staff, "/api/v1/purchases/" + ownersDraft, body("purchaseDate", today, "mandiId", mandi))))
                .isEqualTo("DRAFT_NOT_YOURS");
        assertThat(code(staff.send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/purchases/" + ownersDraft))))
                .isEqualTo("DRAFT_NOT_YOURS");
        MockHttpServletResponse incomplete = owner.post("/api/v1/purchases/" + ownersDraft + "/confirm", body("expectedNetPayable", "0"));
        assertThat(code(incomplete)).isEqualTo("VALIDATION_FAILED");
        assertThat((List<String>) JsonPath.read(incomplete.getContentAsString(), "$.errors[*].field")).contains("farmerId", "cropId");
        assertThat(owner.send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/purchases/" + ownersDraft))
                .getStatus()).isEqualTo(204);
        assertThat(code(owner.get("/api/v1/purchases/" + ownersDraft))).isEqualTo("PURCHASE_NOT_FOUND");

        // Confirming: the total must be the one the user saw
        assertThat(code(staff.post("/api/v1/purchases/" + purchase + "/confirm", body("expectedNetPayable", "117016"))))
                .isEqualTo("PURCHASE_TOTAL_CHANGED");
        MockHttpServletResponse confirmed = staff.post("/api/v1/purchases/" + purchase + "/confirm",
                body("expectedNetPayable", "117015", "expenseMoneyAccountId", cash));
        assertThat(confirmed.getStatus()).isEqualTo(200);
        assertThat((String) data(confirmed, ".status")).isEqualTo("CONFIRMED");
        assertThat((String) data(confirmed, ".purchaseNo")).endsWith("/0001");
        assertThat((String) data(confirmed, ".stockStatus")).isEqualTo("RECEIVED");
        assertThat((String) data(confirmed, ".paymentStatus")).isEqualTo("UNPAID");
        assertThat((String) data(confirmed, ".outstanding")).isEqualTo("117015.00");
        assertThat((String) data(confirmed, ".costPerKg")).isEqualTo("24.000000");
        assertThat((String) data(confirmed, ".bagWeightKg")).isEqualTo("50.000");
        assertThat((String) data(confirmed, ".bagWeightSource")).isEqualTo("MANDI_CROP");
        assertThat((List<?>) data(confirmed, ".receipts")).hasSize(1);
        assertThat((List<String>) data(confirmed, ".expenses[*].paymentStatus")).containsExactly("PAID", "PAID");
        assertThat(code(staff.post("/api/v1/purchases/" + purchase + "/confirm", body("expectedNetPayable", "117015"))))
                .isEqualTo("PURCHASE_NOT_DRAFT");
        assertThat(code(putJson(staff, "/api/v1/purchases/" + purchase, draft))).isEqualTo("PURCHASE_NOT_DRAFT");

        // The books: balanced; the farmer is owed the net payable; the rounding goes to deductions recovered
        assertThat(jdbc.queryForObject("SELECT sum(debit) - sum(credit) FROM journal_lines WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("117015.00");
        assertThat(balance(firmId, "farmer_deductions_recovered")).isEqualByComparingTo("-1785.00");
        assertThat(balance(firmId, "stock_in_transit")).isEqualByComparingTo("0");
        assertThat(balance(firmId, "stock")).isEqualByComparingTo("118800.00");
        assertThat(jdbc.queryForObject("""
                SELECT sum(l.credit) - sum(l.debit) FROM journal_lines l JOIN money_accounts m ON m.ledger_account_id = l.ledger_account_id
                WHERE l.firm_id = ? AND m.public_id = ?::uuid""", java.math.BigDecimal.class, firmId, cash)).isEqualByComparingTo("170.00");
        assertThat(jdbc.queryForMap("SELECT quantity_kg, bag_count, total_value FROM stock_balances WHERE firm_id = ?", firmId))
                .satisfies(b -> {
                    assertThat((java.math.BigDecimal) b.get("quantity_kg")).isEqualByComparingTo("4950");
                    assertThat((Integer) b.get("bag_count")).isEqualTo(100);
                    assertThat((java.math.BigDecimal) b.get("total_value")).isEqualByComparingTo("118800.00");
                });
        assertThat(count("SELECT count(*) FROM payments WHERE firm_id = ? AND kind = 'expense_payment' AND amount = 170", firmId)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM expenses WHERE firm_id = ? AND purchase_charge_line_id IS NOT NULL", firmId)).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'purchase' AND action = 'override'", firmId)).isEqualTo(1);

        // The register: filters, search, paging
        MockHttpServletResponse register = owner.get("/api/v1/purchases?status=CONFIRMED&q=baldev&page=1&size=10");
        assertThat((Integer) data(register, ".total")).isEqualTo(1);
        assertThat((String) data(register, ".items[0].farmer.name")).isEqualTo("Baldev Singh");
        assertThat((String) data(register, ".items[0].outstanding")).isEqualTo("117015.00");
        assertThat((Integer) data(owner.get("/api/v1/purchases?status=DRAFT"), ".total")).isZero();
        assertThat((Integer) data(owner.get("/api/v1/purchases?farmerId=" + UUID.randomUUID()), ".total")).isZero();

        // Record-only details change after confirmation; prints are logged
        MockHttpServletResponse details = putJson(staff, "/api/v1/purchases/" + purchase + "/details",
                body("vehicleNo", "PB10 AB 1234", "notes", "Second lot"));
        assertThat((String) data(details, ".vehicleNo")).isEqualTo("PB10 AB 1234");
        assertThat((String) data(details, ".netPayable.value")).isEqualTo("117015.00");
        assertThat(staff.post("/api/v1/purchases/" + purchase + "/print", body("language", "HI", "format", "A4")).getStatus()).isEqualTo(204);
        assertThat(count("SELECT count(*) FROM print_log WHERE firm_id = ? AND document_type = 'purchase_bill'", firmId)).isEqualTo(1);

        // Cancelling: owner only, with a reason; everything it did is undone
        assertThat(code(staff.post("/api/v1/purchases/" + purchase + "/cancel", body("reason", "Wrong farmer")))).isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(owner.post("/api/v1/purchases/" + purchase + "/cancel", body("reason", " ")))).isEqualTo("VALIDATION_FAILED");
        MockHttpServletResponse cancelled = owner.post("/api/v1/purchases/" + purchase + "/cancel", body("reason", "Wrong farmer"));
        assertThat((String) data(cancelled, ".status")).isEqualTo("CANCELLED");
        assertThat((String) data(cancelled, ".purchaseNo")).endsWith("/0001");
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("0.00");
        assertThat(balance(firmId, "stock")).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("SELECT quantity_kg FROM stock_balances WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        assertThat(count("SELECT count(*) FROM journal_entries WHERE firm_id = ? AND reverses_entry_id IS NOT NULL", firmId)).isEqualTo(4);
        assertThat(count("SELECT count(*) FROM expenses WHERE firm_id = ? AND status = 'cancelled'", firmId)).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM payments WHERE firm_id = ? AND status = 'cancelled'", firmId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT sum(debit) - sum(credit) FROM journal_lines WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        assertThat(code(owner.post("/api/v1/purchases/" + purchase + "/cancel", body("reason", "Again")))).isEqualTo("PURCHASE_NOT_CONFIRMED");

        // A locked date: no draft dated on or before it
        putJson(owner, "/api/v1/lock", body("lockDate", today));
        assertThat(code(staff.post("/api/v1/purchases", body("purchaseDate", today, "mandiId", mandi)))).isEqualTo("DATE_LOCKED");
    }

    @Test
    @SuppressWarnings("unchecked")
    void aPurchaseReceivedLaterInPartsTakesTheFarmersAdvances() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Receipt Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String today = data(owner.get("/api/v1/firm-settings"), ".goLiveDate");
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        owner.post("/api/v1/firm-users", body("name", "Staff", "mobile", staffMobile, "role", "STAFF"));
        assertThat(putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);
        jdbc.update("UPDATE firms SET stock_receipt_mode = 'on_receipt' WHERE id = ?", firmId);

        // No charges; 0.5 kg a bag off the weight; the amount on the gross weight, so the cost per kg is not round
        String mandi = defaultMandi(owner);
        Long firmMandiId = jdbc.queryForObject("SELECT id FROM firm_mandis WHERE firm_id = ? AND is_default", Long.class, firmId);
        jdbc.update("UPDATE firm_mandis SET amount_weight_basis = 'gross_weight' WHERE id = ?", firmMandiId);
        String crop = data(owner.get("/api/v1/crops"), ".crops[0].id");
        Long cropId = jdbc.queryForObject("SELECT id FROM crops WHERE public_id = ?::uuid", Long.class, crop);
        String godown = data(owner.get("/api/v1/godowns"), ".godowns[0].id");
        for (String table : List.of("charge_rules", "weight_deduction_rules", "rounding_rules", "mandi_crop_defaults")) {
            jdbc.update("UPDATE " + table + " SET is_active = false WHERE firm_id = ?", firmId);
        }
        jdbc.update("INSERT INTO weight_deduction_rules (firm_id, firm_mandi_id, basis, value, effective_from) VALUES (?, ?, 'per_bag_kg', 0.5, ?::date)",
                firmId, firmMandiId, today);
        jdbc.update("INSERT INTO mandi_crop_defaults (firm_id, firm_mandi_id, crop_id, bag_weight_kg, effective_from) VALUES (?, ?, ?, 50, ?::date)",
                firmId, firmMandiId, cropId, today);

        // The offline calculator's bundle: every mandi and crop, worked out as the purchase screen does
        MockHttpServletResponse bundle = staff.get("/api/v1/purchases/settings-bundle");
        assertThat(bundle.getStatus()).isEqualTo(200);
        assertThat((String) data(bundle, ".firmName")).isEqualTo("Receipt Firm");
        assertThat((Object) data(bundle, ".settingsChangedAt")).isNotNull();
        int mandiCount = ((List<?>) data(bundle, ".mandis")).size();
        int cropCount = ((List<?>) data(bundle, ".crops")).size();
        assertThat((List<?>) data(bundle, ".settings")).hasSize(mandiCount * cropCount);
        assertThat((List<String>) data(bundle, ".settings[?(@.mandiId == '" + mandi + "' && @.cropId == '" + crop + "')].bagWeightDefault.value"))
                .containsExactly("50.000");
        assertThat((List<String>) data(bundle, ".settings[?(@.mandiId == '" + mandi + "' && @.cropId == '" + crop + "')].amountWeightBasis"))
                .containsExactly("GROSS_WEIGHT");

        // The farmer was paid two advances before this purchase (the payments screen comes later)
        String farmer = data(owner.post("/api/v1/farmers", body("name", "Gurnam Singh")), ".id");
        Long farmerId = jdbc.queryForObject("SELECT id FROM parties WHERE public_id = ?::uuid", Long.class, farmer);
        Long cashId = jdbc.queryForObject("SELECT id FROM money_accounts WHERE firm_id = ? ORDER BY id LIMIT 1", Long.class, firmId);
        for (String[] advance : List.of(new String[] {"PAY/T/1", "30000"}, new String[] {"PAY/T/2", "50000"})) {
            jdbc.update("""
                    INSERT INTO payments (firm_id, voucher_no, financial_year, payment_date, kind, money_account_id, party_id, amount, mode)
                    VALUES (?, ?, '2026-27', ?::date, 'farmer_payment', ?, ?, ?::numeric, 'cash')""",
                    firmId, advance[0], today, cashId, farmerId, advance[1]);
        }

        // On-receipt mode: no godown needed to confirm; nothing enters stock yet
        String purchase = data(staff.post("/api/v1/purchases", """
                {"purchaseDate":"%s","mandiId":"%s","farmerId":"%s","cropId":"%s","weightMode":"BAGS",
                 "bagCount":100,"rate":"2333","rateUnit":"PER_QUINTAL","vehicleCount":1}"""
                .formatted(today, mandi, farmer, crop)), ".id");
        // Double taps (architecture.md 6.5): the key is required; a repeat gets the first answer, nothing runs twice
        String confirm = "/api/v1/purchases/" + purchase + "/confirm";
        assertThat(code(staff.post(confirm, body("expectedNetPayable", "116650"), null))).isEqualTo("IDEMPOTENCY_KEY_REQUIRED");
        assertThat(code(staff.post(confirm, body("expectedNetPayable", "116650"), "short"))).isEqualTo("IDEMPOTENCY_KEY_REQUIRED");
        MockHttpServletResponse confirmed = staff.post(confirm, body("expectedNetPayable", "116650"), "confirm-tap-1");
        assertThat(confirmed.getStatus()).isEqualTo(200);
        MockHttpServletResponse secondTap = staff.post(confirm, body("expectedNetPayable", "116650"), "confirm-tap-1");
        assertThat(secondTap.getStatus()).isEqualTo(200);
        assertThat(secondTap.getHeader("Idempotent-Replayed")).isEqualTo("true");
        assertThat((String) data(secondTap, ".purchaseNo")).isEqualTo(data(confirmed, ".purchaseNo"));
        assertThat(count("SELECT count(*) FROM journal_entries WHERE firm_id = ? AND source_type = 'purchase'", firmId)).isEqualTo(1);
        assertThat(code(staff.post(confirm, body("expectedNetPayable", "1"), "confirm-tap-1"))).isEqualTo("IDEMPOTENCY_KEY_REUSED");
        // The same key from another user is that user's own key
        assertThat(code(owner.post(confirm, body("expectedNetPayable", "116650"), "confirm-tap-1"))).isEqualTo("PURCHASE_NOT_DRAFT");
        assertThat((String) data(confirmed, ".netWeightKg.value")).isEqualTo("4950.000");
        assertThat((String) data(confirmed, ".costPerKg")).isEqualTo("23.565657");
        assertThat((String) data(confirmed, ".stockStatus")).isEqualTo("NOT_RECEIVED");
        assertThat((List<?>) data(confirmed, ".receipts")).isEmpty();
        assertThat(balance(firmId, "stock_in_transit")).isEqualByComparingTo("116650.00");

        // The advances were applied to it, oldest first
        assertThat((String) data(confirmed, ".paymentStatus")).isEqualTo("PARTIALLY_PAID");
        assertThat((String) data(confirmed, ".paidAmount")).isEqualTo("80000.00");
        assertThat((String) data(confirmed, ".outstanding")).isEqualTo("36650.00");
        assertThat((List<String>) data(confirmed, ".allocations[*].voucherNo")).containsExactly("PAY/T/1", "PAY/T/2");

        // Receiving: never more than is still to come, never after today
        String receipts = "/api/v1/purchases/" + purchase + "/receipts";
        assertThat(code(staff.post(receipts, body("receiptDate", plusDays(today, 1), "godownId", godown, "quantityKg", "100"))))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(code(staff.post(receipts, body("receiptDate", today, "godownId", godown, "quantityKg", "4950.001"), "receive-1")))
                .isEqualTo("RECEIPT_MORE_THAN_PENDING");
        // A refused attempt frees its key: corrected and sent again with the same key, it is saved
        MockHttpServletResponse part = staff.post(receipts, body("receiptDate", today, "godownId", godown, "quantityKg", "2000",
                "bagCount", 40, "notes", "First truck"), "receive-1");
        assertThat(part.getStatus()).isEqualTo(200);
        assertThat((String) data(part, ".stockStatus")).isEqualTo("PARTIALLY_RECEIVED");
        assertThat((String) data(part, ".receipts[0].notes")).isEqualTo("First truck");
        assertThat(balance(firmId, "stock")).isEqualByComparingTo("47131.31");
        assertThat(balance(firmId, "stock_in_transit")).isEqualByComparingTo("69518.69");

        // The last part takes what is left of the value, so stock in transit clears exactly
        MockHttpServletResponse rest = staff.post(receipts, body("receiptDate", today, "godownId", godown, "quantityKg", "2950"));
        assertThat((String) data(rest, ".stockStatus")).isEqualTo("RECEIVED");
        assertThat(balance(firmId, "stock_in_transit")).isEqualByComparingTo("0");
        assertThat(balance(firmId, "stock")).isEqualByComparingTo("116650.00");
        assertThat(jdbc.queryForMap("SELECT quantity_kg, total_value FROM stock_balances WHERE firm_id = ?", firmId))
                .satisfies(b -> {
                    assertThat((java.math.BigDecimal) b.get("quantity_kg")).isEqualByComparingTo("4950");
                    assertThat((java.math.BigDecimal) b.get("total_value")).isEqualByComparingTo("116650.00");
                });
        assertThat(code(staff.post(receipts, body("receiptDate", today, "godownId", godown, "quantityKg", "1"))))
                .isEqualTo("RECEIPT_MORE_THAN_PENDING");

        // Cancelling a receipt: owner only, with a reason; the purchase goes back to partly received
        String first = data(rest, ".receipts[0].id");
        assertThat(code(staff.post(receipts + "/" + first + "/cancel", body("reason", "Wrong godown")))).isEqualTo("PERMISSION_REQUIRED");
        MockHttpServletResponse undone = owner.post(receipts + "/" + first + "/cancel", body("reason", "Wrong godown"));
        assertThat((String) data(undone, ".stockStatus")).isEqualTo("PARTIALLY_RECEIVED");
        assertThat((String) data(undone, ".receipts[0].status")).isEqualTo("CANCELLED");
        assertThat((String) data(undone, ".receipts[0].cancelReason")).isEqualTo("Wrong godown");
        assertThat(balance(firmId, "stock_in_transit")).isEqualByComparingTo("47131.31");
        assertThat(code(owner.post(receipts + "/" + first + "/cancel", body("reason", "Again")))).isEqualTo("STOCK_RECEIPT_CANCELLED");

        // Received again in full: in transit clears again, the books balance
        MockHttpServletResponse again = staff.post(receipts, body("receiptDate", today, "godownId", godown, "quantityKg", "2000"));
        assertThat((String) data(again, ".stockStatus")).isEqualTo("RECEIVED");
        assertThat(balance(firmId, "stock_in_transit")).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("SELECT sum(debit) - sum(credit) FROM journal_lines WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'stock_receipt'", firmId)).isEqualTo(4);

        // Cancelling the purchase cancels its receipts and frees the advances again
        MockHttpServletResponse cancelled = owner.post("/api/v1/purchases/" + purchase + "/cancel", body("reason", "Duplicate"));
        assertThat((String) data(cancelled, ".status")).isEqualTo("CANCELLED");
        assertThat(count("SELECT count(*) FROM stock_receipts WHERE firm_id = ? AND status = 'active'", firmId)).isZero();
        assertThat(count("SELECT count(*) FROM payment_allocations WHERE firm_id = ? AND status = 'active'", firmId)).isZero();
        assertThat(balance(firmId, "stock")).isEqualByComparingTo("0");
    }

    @Test
    @SuppressWarnings("unchecked")
    void farmerPaymentsSettleTheOldestDuesFirstAndTheRestIsAnAdvance() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Payment Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String today = data(owner.get("/api/v1/firm-settings"), ".goLiveDate");
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        owner.post("/api/v1/firm-users", body("name", "Staff", "mobile", staffMobile, "role", "STAFF"));
        assertThat(putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);

        // No charges or deductions: 50 kg bags at 2000 a quintal, so 10 bags make 10000
        String mandi = defaultMandi(owner);
        Long firmMandiId = jdbc.queryForObject("SELECT id FROM firm_mandis WHERE firm_id = ? AND is_default", Long.class, firmId);
        String crop = data(owner.get("/api/v1/crops"), ".crops[0].id");
        Long cropId = jdbc.queryForObject("SELECT id FROM crops WHERE public_id = ?::uuid", Long.class, crop);
        String godown = data(owner.get("/api/v1/godowns"), ".godowns[0].id");
        String cash = data(owner.get("/api/v1/money-accounts"), ".accounts[0].id");
        for (String table : List.of("charge_rules", "weight_deduction_rules", "rounding_rules", "mandi_crop_defaults")) {
            jdbc.update("UPDATE " + table + " SET is_active = false WHERE firm_id = ?", firmId);
        }
        jdbc.update("INSERT INTO mandi_crop_defaults (firm_id, firm_mandi_id, crop_id, bag_weight_kg, effective_from) VALUES (?, ?, ?, 50, ?::date)",
                firmId, firmMandiId, cropId, today);

        // The farmer was owed 10000 from the paper books, then sold twice: 10000 and 20000
        String farmer = data(owner.post("/api/v1/farmers", body("name", "Jagtar Singh", "villageCity", "Bhadson")), ".id");
        owner.post("/api/v1/opening-balances", body("type", "MONEY_ACCOUNT", "moneyAccountId", cash, "amount", "50000"));
        String opening = data(owner.post("/api/v1/opening-balances", body("type", "FARMER", "partyId", farmer, "amount", "10000",
                "notes", "Paddy, October")), ".id");
        String first = confirmedPurchase(staff, today, mandi, farmer, crop, godown, 10, "10000");
        String second = confirmedPurchase(staff, today, mandi, farmer, crop, godown, 20, "20000");
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("40000.00");
        assertThat((String) data(owner.get("/api/v1/money-accounts"), ".accounts[0].balance")).isEqualTo("50000.00");

        // What a payment can settle: the opening balance first, then the purchases by date
        MockHttpServletResponse open = staff.get("/api/v1/farmer-payments/open-bills?farmerId=" + farmer);
        assertThat((List<String>) data(open, ".bills[*].id")).containsExactly(opening, first, second);
        assertThat((List<String>) data(open, ".bills[*].kind")).containsExactly("OPENING_BALANCE", "PURCHASE", "PURCHASE");
        assertThat((List<String>) data(open, ".bills[*].outstanding")).containsExactly("10000.00", "10000.00", "20000.00");
        assertThat((String) data(open, ".bills[1].farmer.name")).isEqualTo("Jagtar Singh");
        assertThat((List<?>) data(staff.get("/api/v1/farmer-payments/open-bills"), ".bills")).hasSize(3);

        // What the form checks
        String payments = "/api/v1/farmer-payments";
        String payment = """
                {"farmerId":"%s","paymentDate":"%s","amount":"%s","moneyAccountId":"%s","mode":"CASH"%s}""";
        MockHttpServletResponse invalid = staff.post(payments, payment.formatted(farmer, plusDays(today, 1), "0.001", cash, ""));
        assertThat(code(invalid)).isEqualTo("VALIDATION_FAILED");
        assertThat((List<String>) JsonPath.read(invalid.getContentAsString(), "$.errors[*].field")).containsExactly("paymentDate", "amount");
        assertThat(code(staff.post(payments, payment.formatted(farmer, today, "100", cash,
                ",\"allocations\":[{\"billId\":\"" + first + "\",\"amount\":\"60\"},{\"billId\":\"" + second + "\",\"amount\":\"41\"}]"))))
                .isEqualTo("ALLOCATION_MORE_THAN_PAYMENT");
        assertThat(code(staff.post(payments, payment.formatted(farmer, today, "20000", cash,
                ",\"allocations\":[{\"billId\":\"" + first + "\",\"amount\":\"10000.01\"}]"))))
                .isEqualTo("ALLOCATION_MORE_THAN_DUE");
        assertThat(code(staff.post(payments, payment.formatted(farmer, today, "100", cash,
                ",\"allocations\":[{\"billId\":\"" + UUID.randomUUID() + "\",\"amount\":\"100\"}]"))))
                .isEqualTo("BILL_NOT_OPEN");
        assertThat(count("SELECT count(*) FROM payments WHERE firm_id = ? AND kind = 'farmer_payment'", firmId)).isZero();

        // Staff pays 15000 and leaves the bills to the app: the opening balance, then 5000 of the first purchase.
        // A double tap saves it once.
        MockHttpServletResponse paid = staff.post(payments, payment.formatted(farmer, today, "15000", cash, ""), "pay-tap-1");
        assertThat(paid.getStatus()).isEqualTo(201);
        assertThat(staff.post(payments, payment.formatted(farmer, today, "15000", cash, ""), "pay-tap-1").getHeader("Idempotent-Replayed"))
                .isEqualTo("true");
        String firstPayment = data(paid, ".id");
        assertThat((String) data(paid, ".voucherNo")).startsWith("PAY/").endsWith("/0001");
        assertThat((String) data(paid, ".farmer.name")).isEqualTo("Jagtar Singh");
        assertThat((String) data(paid, ".account.id")).isEqualTo(cash);
        assertThat((List<String>) data(paid, ".allocations[*].billId")).containsExactly(opening, first);
        assertThat((List<String>) data(paid, ".allocations[*].amount")).containsExactly("10000.00", "5000.00");
        assertThat((String) data(paid, ".applied")).isEqualTo("15000.00");
        assertThat((String) data(paid, ".advance")).isEqualTo("0.00");
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("25000.00");
        assertThat((String) data(owner.get("/api/v1/money-accounts"), ".accounts[0].balance")).isEqualTo("35000.00");
        assertThat((String) data(owner.get("/api/v1/purchases/" + first), ".paymentStatus")).isEqualTo("PARTIALLY_PAID");
        assertThat((String) data(owner.get("/api/v1/purchases/" + first), ".outstanding")).isEqualTo("5000.00");
        assertThat(count("SELECT count(*) FROM payments WHERE firm_id = ? AND kind = 'farmer_payment'", firmId)).isEqualTo(1);

        // The owner pays 30000 against the second purchase only: it is paid, and 10000 is an advance
        MockHttpServletResponse chosen = owner.post(payments, """
                {"farmerId":"%s","paymentDate":"%s","amount":"30000","moneyAccountId":"%s","mode":"NEFT_RTGS","reference":"UTR 123",
                 "allocations":[{"billId":"%s","amount":"20000"}]}""".formatted(farmer, today, cash, second));
        assertThat(chosen.getStatus()).isEqualTo(201);
        String secondPayment = data(chosen, ".id");
        assertThat((String) data(chosen, ".voucherNo")).endsWith("/0002");
        assertThat((String) data(chosen, ".advance")).isEqualTo("10000.00");
        assertThat((String) data(owner.get("/api/v1/purchases/" + second), ".paymentStatus")).isEqualTo("PAID");
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("-5000.00");
        assertThat((List<String>) data(staff.get("/api/v1/farmer-payments/open-bills?farmerId=" + farmer), ".bills[*].id"))
                .containsExactly(first);

        // The register: newest first, filters, the total of what matches
        MockHttpServletResponse register = staff.get(payments + "?farmerId=" + farmer);
        assertThat((Integer) data(register, ".total")).isEqualTo(2);
        assertThat((List<String>) data(register, ".items[*].id")).containsExactly(secondPayment, firstPayment);
        assertThat((String) data(register, ".totalAmount")).isEqualTo("45000.00");
        assertThat((Integer) data(staff.get(payments + "?q=jagtar&mode=NEFT_RTGS"), ".total")).isEqualTo(1);
        assertThat((Integer) data(staff.get(payments + "?q=0002"), ".total")).isEqualTo(1);
        assertThat((Integer) data(staff.get(payments + "?farmerId=" + UUID.randomUUID()), ".total")).isZero();
        assertThat((String) data(staff.get(payments + "/" + firstPayment), ".voucherNo")).endsWith("/0001");

        // The next purchase takes the advance by itself
        String third = confirmedPurchase(staff, today, mandi, farmer, crop, godown, 10, "10000");
        assertThat((String) data(owner.get("/api/v1/purchases/" + third), ".paymentStatus")).isEqualTo("PAID");
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("5000.00");
        assertThat((String) data(staff.get(payments + "/" + secondPayment), ".advance")).isEqualTo("0.00");

        // The farmer's ledger: every entry that changed the balance
        MockHttpServletResponse statement = staff.get("/api/v1/farmers/" + farmer + "/statement");
        assertThat((List<String>) data(statement, ".entries[*].source")).containsExactly(
                "OPENING_BALANCE_ENTRY", "PURCHASE", "PURCHASE", "PAYMENT", "PAYMENT", "PURCHASE");
        assertThat((List<String>) data(statement, ".entries[*].change")).containsExactly(
                "10000.00", "10000.00", "20000.00", "-15000.00", "-30000.00", "10000.00");
        assertThat((String) data(statement, ".entries[0].ref")).isEqualTo("Paddy, October");
        assertThat((String) data(statement, ".entries[3].sourceId")).isEqualTo(firstPayment);
        assertThat((String) data(statement, ".balance")).isEqualTo("5000.00");

        // Cancelling: owner only, with a reason; the bills it settled are owed again and the money is back
        String cancel = payments + "/" + secondPayment + "/cancel";
        assertThat(code(staff.post(cancel, body("reason", "Paid twice")))).isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(owner.post(cancel, body("reason", " ")))).isEqualTo("VALIDATION_FAILED");
        MockHttpServletResponse cancelled = owner.post(cancel, body("reason", "Paid twice"));
        assertThat((String) data(cancelled, ".status")).isEqualTo("CANCELLED");
        assertThat((String) data(cancelled, ".cancelReason")).isEqualTo("Paid twice");
        assertThat((List<String>) data(cancelled, ".allocations[*].status")).containsExactly("RELEASED", "RELEASED");
        assertThat((String) data(owner.get("/api/v1/purchases/" + second), ".paymentStatus")).isEqualTo("UNPAID");
        assertThat((String) data(owner.get("/api/v1/purchases/" + third), ".paymentStatus")).isEqualTo("UNPAID");
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("35000.00");
        assertThat((String) data(owner.get("/api/v1/money-accounts"), ".accounts[0].balance")).isEqualTo("35000.00");
        assertThat((List<Boolean>) data(staff.get("/api/v1/farmers/" + farmer + "/statement"), ".entries[*].cancelled"))
                .containsExactly(false, false, false, false, false, false, true);
        assertThat(code(owner.post(cancel, body("reason", "Again")))).isEqualTo("PAYMENT_CANCELLED");
        assertThat((String) data(staff.get(payments + "?farmerId=" + farmer), ".totalAmount")).isEqualTo("15000.00");
        assertThat(jdbc.queryForObject("SELECT sum(debit) - sum(credit) FROM journal_lines WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'payment'", firmId)).isEqualTo(3);

        // Cancelling the opening balance frees what was paid on it: that part of the payment is an advance again
        owner.post("/api/v1/opening-balances/" + opening + "/cancel", body("reason", "Entered twice"));
        assertThat((String) data(staff.get(payments + "/" + firstPayment), ".advance")).isEqualTo("10000.00");

        // A locked date: nothing paid or cancelled on or before it
        putJson(owner, "/api/v1/lock", body("lockDate", today));
        assertThat(code(staff.post(payments, payment.formatted(farmer, today, "100", cash, "")))).isEqualTo("DATE_LOCKED");
        assertThat(code(owner.post(payments + "/" + firstPayment + "/cancel", body("reason", "Late")))).isEqualTo("DATE_LOCKED");
    }

    // ------------------------------------------------------------------ platform admin area (PRD 4.8)

    @Autowired
    BootstrapPlatformAdminUseCase adminBootstrap;

    /** A registered user made administrator directly in the database; returns the admin-logged-in browser. */
    private Browser admin(String mobile, String password) throws Exception {
        registered(mobile, password);
        jdbc.update("INSERT INTO platform_admins (user_id) SELECT id FROM users WHERE mobile = ?", "+91" + mobile);
        Browser browser = new Browser().open();
        assertThat(browser.post("/api/v1/admin/auth/login", body("mobile", mobile, "password", password)).getStatus()).isEqualTo(200);
        return browser;
    }

    @Test
    void theFirstAdministratorComesFromTheBootstrapNumberOnlyOnce() throws Exception {
        // The bootstrap acts only while no administrator exists: set the table aside for this test.
        List<Map<String, Object>> existing = jdbc.queryForList("SELECT user_id, is_active FROM platform_admins");
        jdbc.update("DELETE FROM platform_admins");
        try {
            String mobile = newMobile();
            assertThat(adminBootstrap.bootstrap(new BootstrapAdminCommand(" ")).outcome()).isEqualTo(Outcome.OFF);
            assertThat(adminBootstrap.bootstrap(new BootstrapAdminCommand("12345")).outcome()).isEqualTo(Outcome.INVALID_MOBILE);
            assertThat(adminBootstrap.bootstrap(new BootstrapAdminCommand(mobile)).outcome()).isEqualTo(Outcome.USER_NOT_REGISTERED);

            registered(mobile, "admin@123");
            assertThat(adminBootstrap.bootstrap(new BootstrapAdminCommand("+91 " + mobile)).outcome()).isEqualTo(Outcome.CREATED);
            assertThat(count("SELECT count(*) FROM platform_admins p JOIN users u ON u.id = p.user_id WHERE u.mobile = ? AND p.is_active",
                    "+91" + mobile)).isEqualTo(1);
            assertThat(count("""
                    SELECT count(*) FROM audit_log a JOIN users u ON u.id = a.entity_id
                    WHERE a.firm_id IS NULL AND a.entity_type = 'platform_admin' AND a.action = 'admin_change' AND u.mobile = ?""",
                    "+91" + mobile)).isEqualTo(1);

            // Once one exists, another number changes nothing
            String other = newMobile();
            registered(other, "other@123");
            assertThat(adminBootstrap.bootstrap(new BootstrapAdminCommand(other)).outcome()).isEqualTo(Outcome.ADMIN_EXISTS);
            assertThat(count("SELECT count(*) FROM platform_admins")).isEqualTo(1);
        } finally {
            jdbc.update("DELETE FROM platform_admins");
            for (Map<String, Object> row : existing) {
                jdbc.update("INSERT INTO platform_admins (user_id, is_active) VALUES (?, ?)", row.get("user_id"), row.get("is_active"));
            }
        }
    }

    @Test
    void adminAndFirmSessionsNeverOpenEachOthersSide() throws Exception {
        String adminMobile = newMobile();
        Browser admin = admin(adminMobile, "admin@123");
        assertThat((String) data(admin.get("/api/v1/admin/me"), ".mobile")).isEqualTo("+91" + adminMobile);
        assertThat((String) data(admin.get("/api/v1/admin/me"), ".name")).isEqualTo("Ramesh Kumar");

        // The admin session does not open the firm side
        assertThat(code(admin.get("/api/v1/me"))).isEqualTo("FORBIDDEN");
        assertThat(code(admin.get("/api/v1/crops"))).isEqualTo("FORBIDDEN");

        // A firm user cannot log in as admin, and the firm session does not open the admin side
        String userMobile = newMobile();
        Browser user = registered(userMobile, "user@1234");
        assertThat(code(new Browser().open().post("/api/v1/admin/auth/login",
                body("mobile", userMobile, "password", "user@1234")))).isEqualTo("NOT_PLATFORM_ADMIN");
        assertThat(code(user.get("/api/v1/admin/crops"))).isEqualTo("FORBIDDEN");
        assertThat(code(user.get("/api/v1/admin/me"))).isEqualTo("FORBIDDEN");

        // No session at all; a wrong password is the usual answer
        assertThat(code(new Browser().open().get("/api/v1/admin/crops"))).isEqualTo("UNAUTHORIZED");
        assertThat(code(new Browser().open().post("/api/v1/admin/auth/login",
                body("mobile", adminMobile, "password", "wrong@123")))).isEqualTo("INVALID_CREDENTIALS");

        // Deactivated after logging in: refused on the next call
        jdbc.update("UPDATE platform_admins SET is_active = false WHERE user_id = (SELECT id FROM users WHERE mobile = ?)",
                "+91" + adminMobile);
        assertThat(code(admin.get("/api/v1/admin/crops"))).isEqualTo("NOT_PLATFORM_ADMIN");
        jdbc.update("UPDATE platform_admins SET is_active = true WHERE user_id = (SELECT id FROM users WHERE mobile = ?)",
                "+91" + adminMobile);

        // Log out ends the admin session
        assertThat(admin.post("/api/v1/admin/auth/logout", "{}", null).getStatus()).isEqualTo(204);
        assertThat(code(admin.get("/api/v1/admin/me"))).isEqualTo("UNAUTHORIZED");
    }

    @Test
    void adminKeepsSystemCropsThatEveryFirmSees() throws Exception {
        Browser admin = admin(newMobile(), "admin@123");
        String name = "IT Bajra " + UUID.randomUUID().toString().substring(0, 8);

        // Both names are required; the English name is unique among system crops, ignoring case
        assertThat(admin.post("/api/v1/admin/crops", body("nameEn", name, "nameHi", " ")).getStatus()).isEqualTo(422);
        assertThat(admin.post("/api/v1/admin/crops", body("nameEn", "", "nameHi", "बाजरा")).getStatus()).isEqualTo(422);
        MockHttpServletResponse created = admin.post("/api/v1/admin/crops", body("nameEn", "  " + name + " ", "nameHi", "बाजरा"));
        assertThat(created.getStatus()).isEqualTo(201);
        String cropId = data(created, ".id");
        assertThat((String) data(created, ".nameEn")).isEqualTo(name);
        assertThat((Boolean) data(created, ".isActive")).isTrue();
        assertThat(code(admin.post("/api/v1/admin/crops", body("nameEn", name.toUpperCase(), "nameHi", "बाजरा")))).isEqualTo("CROP_NAME_TAKEN");
        assertThat((List<String>) data(admin.get("/api/v1/admin/crops"), "[*].id")).contains(cropId);

        // Rename
        MockHttpServletResponse renamed = putJson(admin, "/api/v1/admin/crops/" + cropId, body("nameEn", name + " Hybrid", "nameHi", "बाजरा संकर"));
        assertThat(renamed.getStatus()).isEqualTo(200);
        assertThat((String) data(renamed, ".nameHi")).isEqualTo("बाजरा संकर");
        assertThat(code(putJson(admin, "/api/v1/admin/crops/" + UUID.randomUUID(), body("nameEn", "X", "nameHi", "एक")))).isEqualTo("CROP_NOT_FOUND");

        // Every firm sees it while it is active
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        owner.post("/api/v1/firms", body("name", "Crops Firm", "mobile", ownerMobile));
        assertThat((List<String>) data(owner.get("/api/v1/crops"), ".crops[*].id")).contains(cropId);

        assertThat((Boolean) data(postEmpty(admin, "/api/v1/admin/crops/" + cropId + "/deactivate"), ".isActive")).isFalse();
        assertThat((List<String>) data(owner.get("/api/v1/crops"), ".crops[*].id")).doesNotContain(cropId);
        assertThat((List<String>) data(admin.get("/api/v1/admin/crops"), "[*].id")).contains(cropId);
        assertThat((Boolean) data(postEmpty(admin, "/api/v1/admin/crops/" + cropId + "/reactivate"), ".isActive")).isTrue();
        assertThat((List<String>) data(owner.get("/api/v1/crops"), ".crops[*].id")).contains(cropId);

        // Every change is in the platform audit log: create, rename, deactivate, reactivate
        assertThat(count("""
                SELECT count(*) FROM audit_log a JOIN crops c ON c.id = a.entity_id
                WHERE a.firm_id IS NULL AND a.entity_type = 'crop' AND a.action = 'admin_change' AND c.public_id = ?::uuid""",
                cropId)).isEqualTo(4);
    }

    @Test
    void adminKeepsSupportedMandisAndChoosesTheAppDefault() throws Exception {
        Browser admin = admin(newMobile(), "admin@123");
        String name = "IT Mandi " + UUID.randomUUID().toString().substring(0, 8);

        // Name, district and state required; the three together unique, ignoring case
        assertThat(admin.post("/api/v1/admin/mandis", body("nameEn", name, "district", "Ludhiana")).getStatus()).isEqualTo(422);
        MockHttpServletResponse created = admin.post("/api/v1/admin/mandis",
                body("nameEn", " " + name + " ", "nameHi", "", "district", "Ludhiana", "state", "Punjab"));
        assertThat(created.getStatus()).isEqualTo(201);
        String mandiId = data(created, ".id");
        assertThat((String) data(created, ".nameEn")).isEqualTo(name);
        assertThat((String) data(created, ".nameHi")).isNull();
        assertThat((Boolean) data(created, ".isActive")).isTrue();
        assertThat((Boolean) data(created, ".isAppDefault")).isFalse();
        assertThat((Integer) data(created, ".publishedVersion")).isZero();
        assertThat((Integer) data(created, ".purchaseCharges")).isZero();
        assertThat(code(admin.post("/api/v1/admin/mandis", body("nameEn", name.toUpperCase(), "district", "ludhiana",
                "state", "PUNJAB")))).isEqualTo("MANDI_NAME_TAKEN");
        String otherId = data(admin.post("/api/v1/admin/mandis", body("nameEn", name, "district", "Patiala", "state", "Punjab")), ".id");
        assertThat((List<String>) data(admin.get("/api/v1/admin/mandis"), "[*].id")).contains(mandiId, otherId);

        // Details
        MockHttpServletResponse renamed = putJson(admin, "/api/v1/admin/mandis/" + mandiId,
                body("nameEn", name, "nameHi", "आईटी मंडी", "district", "Ludhiana", "state", "Punjab"));
        assertThat((String) data(renamed, ".nameHi")).isEqualTo("आईटी मंडी");
        assertThat(code(putJson(admin, "/api/v1/admin/mandis/" + otherId,
                body("nameEn", name, "district", "Ludhiana", "state", "Punjab")))).isEqualTo("MANDI_NAME_TAKEN");
        assertThat(code(admin.get("/api/v1/admin/mandis/" + UUID.randomUUID()))).isEqualTo("MANDI_NOT_FOUND");

        // Firms choose from the active ones; a firm that adds it shows in "firms using"
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        assertThat((List<String>) data(owner.get("/api/v1/mandis"), "[*].id")).contains(mandiId, otherId);
        assertThat(owner.post("/api/v1/firms", body("name", "Mandi Firm", "mobile", ownerMobile, "mandiId", mandiId)).getStatus())
                .isEqualTo(201);
        assertThat((Integer) data(admin.get("/api/v1/admin/mandis/" + mandiId), ".mandi.firmsUsing")).isEqualTo(1);

        assertThat((Boolean) data(postEmpty(admin, "/api/v1/admin/mandis/" + otherId + "/deactivate"), ".isActive")).isFalse();
        assertThat((List<String>) data(owner.get("/api/v1/mandis"), "[*].id")).doesNotContain(otherId);
        assertThat(code(putJson(admin, "/api/v1/admin/mandis/app-default", body("mandiId", otherId)))).isEqualTo("MANDI_INACTIVE");
        assertThat((Boolean) data(postEmpty(admin, "/api/v1/admin/mandis/" + otherId + "/reactivate"), ".isActive")).isTrue();

        // The default must have standard charges; the detail shows the current standard settings
        assertThat(code(putJson(admin, "/api/v1/admin/mandis/app-default", body("mandiId", mandiId)))).isEqualTo("MANDI_NOT_SET_UP");
        Long internalId = jdbc.queryForObject("SELECT id FROM mandis WHERE public_id = ?::uuid", Long.class, mandiId);
        jdbc.update("""
                INSERT INTO standard_charge_rules (mandi_id, applies_to, name_en, basis, rate, treatment, sort_order)
                VALUES (?, 'purchase', 'Mandi fee', 'percent', 1.5000, 'deduct_from_farmer', 1)""", internalId);
        jdbc.update("INSERT INTO standard_rounding_rules (mandi_id, target, precision, mode) VALUES (?, 'net_payable', 1, 'half_up')",
                internalId);
        MockHttpServletResponse detail = admin.get("/api/v1/admin/mandis/" + mandiId);
        assertThat((Integer) data(detail, ".mandi.purchaseCharges")).isEqualTo(1);
        assertThat((String) data(detail, ".charges[0].rate")).isEqualTo("1.5");
        assertThat((String) data(detail, ".charges[0].basis")).isEqualTo("PERCENT");
        assertThat((Object) data(detail, ".charges[0].crop")).isNull();
        assertThat((String) data(detail, ".roundingRules[0].target")).isEqualTo("NET_PAYABLE");
        assertThat((String) data(detail, ".partBagMode")).isEqualTo("NEVER");

        // Exactly one app default; it cannot be deactivated
        Long previousDefault = jdbc.queryForObject("SELECT id FROM mandis WHERE is_app_default", Long.class);
        try {
            MockHttpServletResponse chosen = putJson(admin, "/api/v1/admin/mandis/app-default", body("mandiId", mandiId));
            assertThat(chosen.getStatus()).isEqualTo(200);
            assertThat((Boolean) data(chosen, ".isAppDefault")).isTrue();
            assertThat(count("SELECT count(*) FROM mandis WHERE is_app_default")).isEqualTo(1);
            assertThat(code(postEmpty(admin, "/api/v1/admin/mandis/" + mandiId + "/deactivate"))).isEqualTo("MANDI_IS_APP_DEFAULT");
            assertThat((List<Boolean>) data(owner.get("/api/v1/mandis"), "[?(@.id == '" + mandiId + "')].appDefault")).containsExactly(true);
            assertThat(count("""
                    SELECT count(*) FROM audit_log
                    WHERE firm_id IS NULL AND entity_type = 'mandi' AND action = 'admin_change' AND entity_id = ?""",
                    previousDefault)).isPositive();
        } finally {
            jdbc.update("UPDATE mandis SET is_app_default = false WHERE is_app_default");
            jdbc.update("UPDATE mandis SET is_app_default = true WHERE id = ?", previousDefault);
        }

        // Every change is in the platform audit log: create, rename, made default
        assertThat(count("""
                SELECT count(*) FROM audit_log a JOIN mandis m ON m.id = a.entity_id
                WHERE a.firm_id IS NULL AND a.entity_type = 'mandi' AND a.action = 'admin_change' AND m.public_id = ?::uuid""",
                mandiId)).isEqualTo(3);
    }

    @Test
    @SuppressWarnings("unchecked")
    void adminEditsStandardSettingsAndPublishesThemToFirms() throws Exception {
        Browser admin = admin(newMobile(), "admin@123");
        String mandi = data(admin.post("/api/v1/admin/mandis", body("nameEn", "IT Std " + UUID.randomUUID().toString().substring(0, 8),
                "district", "Ludhiana", "state", "Punjab")), ".id");
        String base = "/api/v1/admin/mandis/" + mandi;
        String wheat = jdbc.queryForObject("SELECT public_id::text FROM crops WHERE name_en = 'IT Wheat' AND firm_id IS NULL", String.class);

        // Nothing to publish yet, and no charges
        assertThat(code(admin.post(base + "/publish", "{}"))).isEqualTo("MANDI_NOT_SET_UP");

        // Charges: checked like a firm's; a firm-paid charge names an expense category key
        MockHttpServletResponse noCategory = admin.post(base + "/charges", body("appliesTo", "PURCHASE", "nameEn", "Weighment",
                "basis", "PER_VEHICLE", "rate", "50", "treatment", "FIRM_PAYS"));
        assertThat((String) JsonPath.read(noCategory.getContentAsString(), "$.errors[0].field")).isEqualTo("expenseCategoryKey");
        assertThat(admin.post(base + "/charges", body("appliesTo", "PURCHASE", "nameEn", "Fee", "basis", "PERCENT", "rate", "1",
                "treatment", "DEDUCT_FROM_INVOICE")).getStatus()).isEqualTo(422);
        MockHttpServletResponse fee = admin.post(base + "/charges", body("appliesTo", "PURCHASE", "nameEn", " Mandi  fee ",
                "basis", "PERCENT", "rate", "1.5", "treatment", "DEDUCT_FROM_FARMER"));
        assertThat(fee.getStatus()).isEqualTo(200);
        assertThat((List<String>) data(fee, ".charges[*].nameEn")).containsExactly("Mandi fee");
        assertThat((Boolean) data(fee, ".mandi.hasUnpublishedChanges")).isTrue();
        assertThat((Integer) data(fee, ".mandi.publishedVersion")).isZero();
        String feeId = data(fee, ".charges[0].id");
        admin.post(base + "/charges", body("appliesTo", "PURCHASE", "nameEn", "Weighment", "basis", "PER_VEHICLE", "rate", "50",
                "treatment", "FIRM_PAYS", "expenseCategoryKey", "WEIGHMENT", "cropId", wheat));

        // Weight, rounding (one per target), bag weights (one per crop, system crops only), the part-filled bag rule
        MockHttpServletResponse weight = admin.post(base + "/weight-rules", body("basis", "PER_BAG_KG", "value", "1"));
        String weightId = data(weight, ".weightRules[0].id");
        assertThat(admin.post(base + "/rounding-rules", body("target", "NET_PAYABLE", "precision", "1", "mode", "HALF_UP")).getStatus())
                .isEqualTo(200);
        assertThat(code(admin.post(base + "/rounding-rules", body("target", "NET_PAYABLE", "precision", "0.5", "mode", "UP"))))
                .isEqualTo("STANDARD_RULE_TAKEN");
        assertThat((String) data(admin.post(base + "/bag-weights", body("cropId", wheat, "bagWeightKg", "50")), ".bagWeights[0].bagWeightKg"))
                .isEqualTo("50");
        assertThat(code(admin.post(base + "/bag-weights", body("cropId", wheat, "bagWeightKg", "60")))).isEqualTo("STANDARD_RULE_TAKEN");
        assertThat(code(admin.post(base + "/bag-weights", body("cropId", UUID.randomUUID().toString(), "bagWeightKg", "60"))))
                .isEqualTo("CROP_NOT_FOUND");
        assertThat(putJson(admin, base + "/settings", body("amountWeightBasis", "NET_WEIGHT", "partBagMode", "FROM_KG")).getStatus())
                .isEqualTo(422);
        MockHttpServletResponse partBag = putJson(admin, base + "/settings", body("amountWeightBasis", "NET_WEIGHT", "partBagMode", "FROM_KG",
                "partBagMinKg", "10"));
        assertThat((String) data(partBag, ".partBagMode")).isEqualTo("FROM_KG");

        // Publish: version 1; again with no change is refused
        MockHttpServletResponse published = admin.post(base + "/publish", "{}");
        assertThat(published.getStatus()).isEqualTo(200);
        assertThat((Integer) data(published, ".mandi.publishedVersion")).isEqualTo(1);
        assertThat((Boolean) data(published, ".mandi.hasUnpublishedChanges")).isFalse();
        assertThat(code(admin.post(base + "/publish", "{}"))).isEqualTo("NOTHING_TO_PUBLISH");

        // A firm that adds the mandi copies the current settings, with nothing to apply
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        assertThat(owner.post("/api/v1/firms", body("name", "Std Firm", "mobile", ownerMobile, "mandiId", mandi)).getStatus()).isEqualTo(201);
        String firmBase = "/api/v1/firm-mandis/" + mandi;
        MockHttpServletResponse firmRules = owner.get(firmBase + "/rules");
        assertThat((List<String>) data(firmRules, ".charges[*].nameEn")).containsExactlyInAnyOrder("Mandi fee", "Weighment");
        assertThat((Boolean) data(owner.get("/api/v1/firm-mandis"), ".mandis[0].standardUpdateAvailable")).isFalse();

        // Edits are not seen until they are published: fee 1.5 -> 2, the weight rule removed
        putJson(admin, base + "/charges/" + feeId, body("nameEn", "Mandi fee", "basis", "PERCENT", "rate", "2", "treatment", "DEDUCT_FROM_FARMER"));
        assertThat((List<?>) data(admin.post(base + "/weight-rules/" + weightId + "/remove", "{}"), ".weightRules")).isEmpty();
        assertThat(code(admin.post(base + "/weight-rules/" + weightId + "/remove", "{}"))).isEqualTo("RULE_NOT_FOUND");
        assertThat((Boolean) data(admin.get(base), ".mandi.hasUnpublishedChanges")).isTrue();
        assertThat((Boolean) data(owner.get("/api/v1/firm-mandis"), ".mandis[0].standardUpdateAvailable")).isFalse();

        assertThat((Integer) data(admin.post(base + "/publish", "{}"), ".mandi.publishedVersion")).isEqualTo(2);
        assertThat((Boolean) data(owner.get("/api/v1/firm-mandis"), ".mandis[0].standardUpdateAvailable")).isTrue();
        MockHttpServletResponse preview = owner.get(firmBase + "/standard-update");
        assertThat((Integer) data(preview, ".version")).isEqualTo(2);
        assertThat((Integer) data(preview, ".appliedVersion")).isEqualTo(1);
        assertThat((List<String>) data(preview, ".charges[?(@.current.nameEn == 'Mandi fee')].standard.rate")).containsExactly("2");
        assertThat((List<?>) data(preview, ".weightRules[?(@.standard == null)]")).hasSize(1);

        // Every change is in the platform audit log; the two publishes as publish_standard
        Long internalId = jdbc.queryForObject("SELECT id FROM mandis WHERE public_id = ?::uuid", Long.class, mandi);
        assertThat(count("""
                SELECT count(*) FROM audit_log WHERE firm_id IS NULL AND entity_type = 'mandi' AND action = 'publish_standard'
                AND entity_id = ?""", internalId)).isEqualTo(2);
        assertThat(count("""
                SELECT count(*) FROM audit_log WHERE firm_id IS NULL AND action = 'admin_change' AND entity_type = 'standard_charge_rule'
                AND entity_id IN (SELECT id FROM standard_charge_rules WHERE mandi_id = ?)""", internalId)).isEqualTo(3);
    }

    @Test
    @SuppressWarnings("unchecked")
    void staffSellsFromAGodownAndTheOwnerCancelsTheSale() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Sale Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String today = data(owner.get("/api/v1/firm-settings"), ".goLiveDate");
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        owner.post("/api/v1/firm-users", body("name", "Staff", "mobile", staffMobile, "role", "STAFF"));
        assertThat(putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);

        // Known rules: no purchase charges, 50 kg bags; PRD 17.5's sale charges
        String mandi = defaultMandi(owner);
        Long firmMandiId = jdbc.queryForObject("SELECT id FROM firm_mandis WHERE firm_id = ? AND is_default", Long.class, firmId);
        String crop = data(owner.get("/api/v1/crops"), ".crops[0].id");
        Long cropId = jdbc.queryForObject("SELECT id FROM crops WHERE public_id = ?::uuid", Long.class, crop);
        String godown = data(owner.get("/api/v1/godowns"), ".godowns[0].id");
        String cash = data(owner.get("/api/v1/money-accounts"), ".accounts[0].id");
        String farmer = data(owner.post("/api/v1/farmers", body("name", "Baldev Singh")), ".id");
        String client = data(owner.post("/api/v1/clients", body("name", "Bharat Rice Mill", "villageCity", "Samrala")), ".id");
        for (String table : List.of("charge_rules", "weight_deduction_rules", "rounding_rules", "mandi_crop_defaults")) {
            jdbc.update("UPDATE " + table + " SET is_active = false WHERE firm_id = ?", firmId);
        }
        jdbc.update("INSERT INTO mandi_crop_defaults (firm_id, firm_mandi_id, crop_id, bag_weight_kg, effective_from) VALUES (?, ?, ?, 50, ?::date)",
                firmId, firmMandiId, cropId, today);
        Long transport = jdbc.queryForObject("SELECT id FROM expense_categories WHERE firm_id = ? AND system_key = 'transport'", Long.class, firmId);
        jdbc.update("""
                INSERT INTO charge_rules (firm_id, firm_mandi_id, applies_to, name_en, basis, rate, treatment, expense_category_id,
                                          auto_apply, sort_order, effective_from)
                VALUES (?, ?, 'sale', 'Weighment (mill)', 'fixed', 200, 'deduct_from_invoice', NULL, true, 1, ?::date),
                       (?, ?, 'sale', 'Freight', 'per_quintal', 50, 'firm_pays', ?, true, 2, ?::date),
                       (?, ?, 'sale', 'Unloading at mill', 'per_quintal', 5, 'other_party', NULL, true, 3, ?::date)""",
                firmId, firmMandiId, today, firmId, firmMandiId, transport, today, firmId, firmMandiId, today);

        // 5,000 kg in the godown at Rs 20 a kg
        confirmedPurchase(owner, today, mandi, farmer, crop, godown, 100, "100000");

        // What a sale works with: the charges and the godown's stock
        MockHttpServletResponse settings = staff.get("/api/v1/sales/settings?mandiId=" + mandi + "&cropId=" + crop
                + "&godownId=" + godown + "&date=" + today);
        assertThat(settings.getStatus()).isEqualTo(200);
        assertThat((List<String>) data(settings, ".charges[*].nameEn")).containsExactly("Weighment (mill)", "Freight", "Unloading at mill");
        assertThat(new java.math.BigDecimal((String) data(settings, ".stock.availableKg"))).isEqualByComparingTo("5000");
        assertThat(new java.math.BigDecimal((String) data(settings, ".stock.avgCostPerKg"))).isEqualByComparingTo("20");
        assertThat(new java.math.BigDecimal((String) data(settings, ".stock.value"))).isEqualByComparingTo("100000");
        assertThat(new java.math.BigDecimal((String) data(settings, ".awaitingKg"))).isEqualByComparingTo("0");

        // Staff saves a draft: 40 quintals at 2,700
        String draft = """
                {"saleDate":"%s","clientId":"%s","cropId":"%s","godownId":"%s","mandiId":"%s","quantityKg":"4000",
                 "rate":"2700","rateUnit":"PER_QUINTAL","bagCount":80,"vehicleNo":"PB10 GH 3301","clientRef":"PO/1182"}"""
                .formatted(today, client, crop, godown, mandi);
        MockHttpServletResponse saved = staff.post("/api/v1/sales", draft);
        assertThat(saved.getStatus()).isEqualTo(201);
        String sale = data(saved, ".id");
        assertThat((String) data(saved, ".status")).isEqualTo("DRAFT");
        assertThat((Object) data(saved, ".saleNo")).isNull();
        assertThat((String) data(saved, ".grossAmount.value")).isEqualTo("108000.00");
        assertThat((String) data(saved, ".invoiceDeductionsTotal")).isEqualTo("200.00");
        assertThat((String) data(saved, ".firmChargesTotal")).isEqualTo("2000.00");
        assertThat((String) data(saved, ".netReceivable")).isEqualTo("107800.00");
        assertThat((List<String>) data(saved, ".lines[*].nameEn")).containsExactly("Weighment (mill)", "Freight", "Unloading at mill");
        assertThat((Boolean) data(saved, ".editable")).isTrue();
        assertThat(count("SELECT count(*) FROM journal_entries WHERE firm_id = ? AND source_type = 'sale'", firmId)).isZero();

        // More than the godown holds is refused, whatever the user saw; a draft can be deleted
        String tooMuch = data(staff.post("/api/v1/sales", draft.replace("\"4000\"", "\"6000\"")), ".id");
        assertThat(code(staff.post("/api/v1/sales/" + tooMuch + "/confirm", body("expectedNetReceivable", "161800"))))
                .isEqualTo("STOCK_NOT_ENOUGH");
        assertThat(staff.send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/sales/" + tooMuch))
                .getStatus()).isEqualTo(204);
        assertThat(code(staff.get("/api/v1/sales/" + tooMuch))).isEqualTo("SALE_NOT_FOUND");

        // Confirming: the total must be the one the user saw
        assertThat(code(staff.post("/api/v1/sales/" + sale + "/confirm", body("expectedNetReceivable", "107801"))))
                .isEqualTo("SALE_TOTAL_CHANGED");
        MockHttpServletResponse confirmed = staff.post("/api/v1/sales/" + sale + "/confirm",
                body("expectedNetReceivable", "107800", "expenseMoneyAccountId", cash));
        assertThat(confirmed.getStatus()).isEqualTo(200);
        assertThat((String) data(confirmed, ".status")).isEqualTo("CONFIRMED");
        assertThat((String) data(confirmed, ".saleNo")).endsWith("/0001");
        assertThat((String) data(confirmed, ".paymentStatus")).isEqualTo("UNPAID");
        assertThat((String) data(confirmed, ".outstanding")).isEqualTo("107800.00");
        assertThat((String) data(confirmed, ".costOfGoods")).isEqualTo("80000.00");
        assertThat((String) data(confirmed, ".margin")).isEqualTo("25800.00");
        assertThat((List<String>) data(confirmed, ".expenses[*].paymentStatus")).containsExactly("PAID");
        assertThat(code(staff.post("/api/v1/sales/" + sale + "/confirm", body("expectedNetReceivable", "107800"))))
                .isEqualTo("SALE_NOT_DRAFT");
        assertThat(code(putJson(staff, "/api/v1/sales/" + sale, draft))).isEqualTo("SALE_NOT_DRAFT");

        // The books: balanced; the client owes the net receivable; the stock went out at its average cost
        assertThat(jdbc.queryForObject("SELECT sum(debit) - sum(credit) FROM journal_lines WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        assertThat((String) data(owner.get("/api/v1/clients/" + client), ".balance")).isEqualTo("107800.00");
        assertThat(balance(firmId, "sales")).isEqualByComparingTo("-108000.00");
        assertThat(balance(firmId, "sale_invoice_deductions")).isEqualByComparingTo("200.00");
        assertThat(balance(firmId, "cost_of_goods_sold")).isEqualByComparingTo("80000.00");
        assertThat(balance(firmId, "stock")).isEqualByComparingTo("20000.00");
        assertThat(jdbc.queryForObject("""
                SELECT sum(l.credit) - sum(l.debit) FROM journal_lines l JOIN money_accounts m ON m.ledger_account_id = l.ledger_account_id
                WHERE l.firm_id = ? AND m.public_id = ?::uuid""", java.math.BigDecimal.class, firmId, cash)).isEqualByComparingTo("2000.00");
        assertThat(jdbc.queryForMap("SELECT quantity_kg, bag_count, total_value FROM stock_balances WHERE firm_id = ?", firmId))
                .satisfies(b -> {
                    assertThat((java.math.BigDecimal) b.get("quantity_kg")).isEqualByComparingTo("1000");
                    assertThat((Integer) b.get("bag_count")).isEqualTo(20);
                    assertThat((java.math.BigDecimal) b.get("total_value")).isEqualByComparingTo("20000.00");
                });
        assertThat(count("SELECT count(*) FROM expenses WHERE firm_id = ? AND sale_charge_line_id IS NOT NULL", firmId)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM payments WHERE firm_id = ? AND kind = 'expense_payment' AND amount = 2000", firmId)).isEqualTo(1);

        // The register: filters, search; the margin is shown
        MockHttpServletResponse register = owner.get("/api/v1/sales?status=CONFIRMED&q=bharat&page=1&size=10");
        assertThat((Integer) data(register, ".total")).isEqualTo(1);
        assertThat((String) data(register, ".items[0].client.name")).isEqualTo("Bharat Rice Mill");
        assertThat((String) data(register, ".items[0].margin")).isEqualTo("25800.00");
        assertThat((Integer) data(owner.get("/api/v1/sales?status=DRAFT"), ".total")).isZero();
        assertThat((Integer) data(owner.get("/api/v1/sales?clientId=" + UUID.randomUUID()), ".total")).isZero();

        // Record-only details change after confirmation; prints are logged
        MockHttpServletResponse details = putJson(staff, "/api/v1/sales/" + sale + "/details", body("vehicleNo", "PB10 AB 1234"));
        assertThat((String) data(details, ".vehicleNo")).isEqualTo("PB10 AB 1234");
        assertThat((String) data(details, ".netReceivable")).isEqualTo("107800.00");
        assertThat(staff.post("/api/v1/sales/" + sale + "/print", body("language", "EN", "format", "A4")).getStatus()).isEqualTo(204);
        assertThat(count("SELECT count(*) FROM print_log WHERE firm_id = ? AND document_type = 'sale_bill'", firmId)).isEqualTo(1);

        // Cancelling: owner only, with a reason; the stock comes back at the same cost and everything else is undone
        assertThat(code(staff.post("/api/v1/sales/" + sale + "/cancel", body("reason", "Mill cancelled")))).isEqualTo("PERMISSION_REQUIRED");
        MockHttpServletResponse cancelled = owner.post("/api/v1/sales/" + sale + "/cancel", body("reason", "Mill cancelled"));
        assertThat((String) data(cancelled, ".status")).isEqualTo("CANCELLED");
        assertThat((String) data(cancelled, ".saleNo")).endsWith("/0001");
        assertThat((String) data(owner.get("/api/v1/clients/" + client), ".balance")).isEqualTo("0.00");
        assertThat(balance(firmId, "stock")).isEqualByComparingTo("100000.00");
        assertThat(balance(firmId, "cost_of_goods_sold")).isEqualByComparingTo("0");
        assertThat(balance(firmId, "sales")).isEqualByComparingTo("0");
        assertThat(jdbc.queryForMap("SELECT quantity_kg, bag_count, total_value FROM stock_balances WHERE firm_id = ?", firmId))
                .satisfies(b -> {
                    assertThat((java.math.BigDecimal) b.get("quantity_kg")).isEqualByComparingTo("5000");
                    assertThat((Integer) b.get("bag_count")).isEqualTo(100);
                    assertThat((java.math.BigDecimal) b.get("total_value")).isEqualByComparingTo("100000.00");
                });
        assertThat(count("SELECT count(*) FROM expenses WHERE firm_id = ? AND status = 'cancelled'", firmId)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM payments WHERE firm_id = ? AND status = 'cancelled'", firmId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT sum(debit) - sum(credit) FROM journal_lines WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        assertThat(code(owner.post("/api/v1/sales/" + sale + "/cancel", body("reason", "Again")))).isEqualTo("SALE_NOT_CONFIRMED");
    }

    @Test
    @SuppressWarnings("unchecked")
    void clientReceiptsSettleTheOldestDuesFirstAndTheRestIsAnAdvance() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Receipt Money Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String today = data(owner.get("/api/v1/firm-settings"), ".goLiveDate");
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        owner.post("/api/v1/firm-users", body("name", "Staff", "mobile", staffMobile, "role", "STAFF"));
        assertThat(putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);

        // No charges: 5,000 kg in the godown at Rs 20 a kg, sold at 2000 a quintal
        String mandi = defaultMandi(owner);
        Long firmMandiId = jdbc.queryForObject("SELECT id FROM firm_mandis WHERE firm_id = ? AND is_default", Long.class, firmId);
        String crop = data(owner.get("/api/v1/crops"), ".crops[0].id");
        Long cropId = jdbc.queryForObject("SELECT id FROM crops WHERE public_id = ?::uuid", Long.class, crop);
        String godown = data(owner.get("/api/v1/godowns"), ".godowns[0].id");
        String cash = data(owner.get("/api/v1/money-accounts"), ".accounts[0].id");
        for (String table : List.of("charge_rules", "weight_deduction_rules", "rounding_rules", "mandi_crop_defaults")) {
            jdbc.update("UPDATE " + table + " SET is_active = false WHERE firm_id = ?", firmId);
        }
        jdbc.update("INSERT INTO mandi_crop_defaults (firm_id, firm_mandi_id, crop_id, bag_weight_kg, effective_from) VALUES (?, ?, ?, 50, ?::date)",
                firmId, firmMandiId, cropId, today);
        String farmer = data(owner.post("/api/v1/farmers", body("name", "Baldev Singh")), ".id");
        confirmedPurchase(owner, today, mandi, farmer, crop, godown, 100, "100000");

        // The client owed 10000 from the paper books, then bought twice: 10000 and 20000
        String client = data(owner.post("/api/v1/clients", body("name", "Bharat Rice Mill", "villageCity", "Samrala")), ".id");
        owner.post("/api/v1/opening-balances", body("type", "MONEY_ACCOUNT", "moneyAccountId", cash, "amount", "50000"));
        String opening = data(owner.post("/api/v1/opening-balances", body("type", "CLIENT", "partyId", client, "amount", "10000",
                "notes", "Rice, October")), ".id");
        String first = confirmedSale(staff, today, mandi, client, crop, godown, "500", "10000");
        String second = confirmedSale(staff, today, mandi, client, crop, godown, "1000", "20000");
        assertThat((String) data(owner.get("/api/v1/clients/" + client), ".balance")).isEqualTo("40000.00");

        // What a receipt can settle: the opening balance first, then the sales by date
        String receipts = "/api/v1/client-receipts";
        MockHttpServletResponse open = staff.get(receipts + "/open-bills?clientId=" + client);
        assertThat((List<String>) data(open, ".bills[*].id")).containsExactly(opening, first, second);
        assertThat((List<String>) data(open, ".bills[*].kind")).containsExactly("OPENING_BALANCE", "SALE", "SALE");
        assertThat((List<String>) data(open, ".bills[*].outstanding")).containsExactly("10000.00", "10000.00", "20000.00");
        assertThat((String) data(open, ".bills[1].client.name")).isEqualTo("Bharat Rice Mill");

        // What the form checks
        String receipt = """
                {"clientId":"%s","receiptDate":"%s","amount":"%s","moneyAccountId":"%s","mode":"CASH"%s}""";
        MockHttpServletResponse invalid = staff.post(receipts, receipt.formatted(client, plusDays(today, 1), "0.001", cash, ""));
        assertThat(code(invalid)).isEqualTo("VALIDATION_FAILED");
        assertThat((List<String>) JsonPath.read(invalid.getContentAsString(), "$.errors[*].field")).containsExactly("receiptDate", "amount");
        assertThat(code(staff.post(receipts, receipt.formatted(client, today, "20000", cash,
                ",\"allocations\":[{\"billId\":\"" + first + "\",\"amount\":\"10000.01\"}]"))))
                .isEqualTo("ALLOCATION_MORE_THAN_DUE");
        assertThat(code(staff.post(receipts, receipt.formatted(farmer, today, "100", cash, "")))).isEqualTo("PARTY_NOT_FOUND");
        assertThat(count("SELECT count(*) FROM payments WHERE firm_id = ? AND kind = 'client_receipt'", firmId)).isZero();

        // Staff receives 15000 and leaves the bills to the app: the opening balance, then 5000 of the first sale
        MockHttpServletResponse received = staff.post(receipts, receipt.formatted(client, today, "15000", cash, ""), "rct-tap-1");
        assertThat(received.getStatus()).isEqualTo(201);
        assertThat(staff.post(receipts, receipt.formatted(client, today, "15000", cash, ""), "rct-tap-1").getHeader("Idempotent-Replayed"))
                .isEqualTo("true");
        String firstReceipt = data(received, ".id");
        assertThat((String) data(received, ".voucherNo")).startsWith("RCT/").endsWith("/0001");
        assertThat((String) data(received, ".client.name")).isEqualTo("Bharat Rice Mill");
        assertThat((List<String>) data(received, ".allocations[*].billId")).containsExactly(opening, first);
        assertThat((List<String>) data(received, ".allocations[*].billKind")).containsExactly("OPENING_BALANCE", "SALE");
        assertThat((List<String>) data(received, ".allocations[*].amount")).containsExactly("10000.00", "5000.00");
        assertThat((String) data(received, ".advance")).isEqualTo("0.00");
        assertThat((String) data(owner.get("/api/v1/clients/" + client), ".balance")).isEqualTo("25000.00");
        assertThat((String) data(owner.get("/api/v1/money-accounts"), ".accounts[0].balance")).isEqualTo("65000.00");
        assertThat((String) data(owner.get("/api/v1/sales/" + first), ".paymentStatus")).isEqualTo("PARTIALLY_PAID");
        assertThat((String) data(owner.get("/api/v1/sales/" + first), ".outstanding")).isEqualTo("5000.00");
        assertThat((List<String>) data(owner.get("/api/v1/sales/" + first), ".receipts[*].voucherNo")).hasSize(1);

        // The owner receives 30000 against the second sale only: it is paid, and 10000 is an advance
        MockHttpServletResponse chosen = owner.post(receipts, """
                {"clientId":"%s","receiptDate":"%s","amount":"30000","moneyAccountId":"%s","mode":"NEFT_RTGS","reference":"UTR 123",
                 "allocations":[{"billId":"%s","amount":"20000"}]}""".formatted(client, today, cash, second));
        assertThat(chosen.getStatus()).isEqualTo(201);
        String secondReceipt = data(chosen, ".id");
        assertThat((String) data(chosen, ".voucherNo")).endsWith("/0002");
        assertThat((String) data(chosen, ".advance")).isEqualTo("10000.00");
        assertThat((String) data(owner.get("/api/v1/sales/" + second), ".paymentStatus")).isEqualTo("PAID");
        assertThat((String) data(owner.get("/api/v1/clients/" + client), ".balance")).isEqualTo("-5000.00");
        assertThat((List<String>) data(staff.get(receipts + "/open-bills?clientId=" + client), ".bills[*].id")).containsExactly(first);

        // The register: newest first, filters, the total of what matches
        MockHttpServletResponse register = staff.get(receipts + "?clientId=" + client);
        assertThat((Integer) data(register, ".total")).isEqualTo(2);
        assertThat((List<String>) data(register, ".items[*].id")).containsExactly(secondReceipt, firstReceipt);
        assertThat((String) data(register, ".totalAmount")).isEqualTo("45000.00");
        assertThat((Integer) data(staff.get(receipts + "?q=bharat&mode=NEFT_RTGS"), ".total")).isEqualTo(1);
        assertThat((Integer) data(staff.get("/api/v1/farmer-payments"), ".total")).isZero();

        // The next sale takes the advance by itself
        String third = confirmedSale(staff, today, mandi, client, crop, godown, "500", "10000");
        assertThat((String) data(owner.get("/api/v1/sales/" + third), ".paymentStatus")).isEqualTo("PAID");
        assertThat((String) data(owner.get("/api/v1/clients/" + client), ".balance")).isEqualTo("5000.00");
        assertThat((String) data(staff.get(receipts + "/" + secondReceipt), ".advance")).isEqualTo("0.00");

        // The client's ledger: every entry that changed the balance
        MockHttpServletResponse statement = staff.get("/api/v1/clients/" + client + "/statement");
        assertThat((List<String>) data(statement, ".entries[*].source")).containsExactly(
                "OPENING_BALANCE_ENTRY", "SALE", "SALE", "PAYMENT", "PAYMENT", "SALE");
        assertThat((List<String>) data(statement, ".entries[*].change")).containsExactly(
                "10000.00", "10000.00", "20000.00", "-15000.00", "-30000.00", "10000.00");
        assertThat((String) data(statement, ".entries[0].ref")).isEqualTo("Rice, October");
        assertThat((String) data(statement, ".entries[3].sourceId")).isEqualTo(firstReceipt);
        assertThat((String) data(statement, ".balance")).isEqualTo("5000.00");

        // Cancelling: owner only, with a reason; the bills it settled are owed again and the money is out
        String cancel = receipts + "/" + secondReceipt + "/cancel";
        assertThat(code(staff.post(cancel, body("reason", "Cheque bounced")))).isEqualTo("PERMISSION_REQUIRED");
        MockHttpServletResponse cancelled = owner.post(cancel, body("reason", "Cheque bounced"));
        assertThat((String) data(cancelled, ".status")).isEqualTo("CANCELLED");
        assertThat((List<String>) data(cancelled, ".allocations[*].status")).containsExactly("RELEASED", "RELEASED");
        assertThat((String) data(owner.get("/api/v1/sales/" + second), ".paymentStatus")).isEqualTo("UNPAID");
        assertThat((String) data(owner.get("/api/v1/sales/" + third), ".paymentStatus")).isEqualTo("UNPAID");
        assertThat((String) data(owner.get("/api/v1/clients/" + client), ".balance")).isEqualTo("35000.00");
        assertThat((String) data(owner.get("/api/v1/money-accounts"), ".accounts[0].balance")).isEqualTo("65000.00");
        assertThat(code(owner.post(cancel, body("reason", "Again")))).isEqualTo("RECEIPT_CANCELLED");
        assertThat(code(staff.get(receipts + "/" + UUID.randomUUID()))).isEqualTo("RECEIPT_NOT_FOUND");
        assertThat(jdbc.queryForObject("SELECT sum(debit) - sum(credit) FROM journal_lines WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'receipt'", firmId)).isEqualTo(3);

        // Cancelling a sale frees what was received on it: that part of the receipt is an advance again
        owner.post("/api/v1/sales/" + first + "/cancel", body("reason", "Mill returned it"));
        assertThat((String) data(staff.get(receipts + "/" + firstReceipt), ".advance")).isEqualTo("5000.00");

        // A locked date: nothing received or cancelled on or before it
        putJson(owner, "/api/v1/lock", body("lockDate", today));
        assertThat(code(staff.post(receipts, receipt.formatted(client, today, "100", cash, "")))).isEqualTo("DATE_LOCKED");
        assertThat(code(owner.post(receipts + "/" + firstReceipt + "/cancel", body("reason", "Late")))).isEqualTo("DATE_LOCKED");
    }

    @Test
    @SuppressWarnings("unchecked")
    void stockMovesBetweenGodownsAndTheOwnerAdjustsIt() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Stock Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String today = data(owner.get("/api/v1/firm-settings"), ".goLiveDate");
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        owner.post("/api/v1/firm-users", body("name", "Staff", "mobile", staffMobile, "role", "STAFF"));
        assertThat(putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);

        String mandi = defaultMandi(owner);
        Long firmMandiId = jdbc.queryForObject("SELECT id FROM firm_mandis WHERE firm_id = ? AND is_default", Long.class, firmId);
        String crop = data(owner.get("/api/v1/crops"), ".crops[0].id");
        Long cropId = jdbc.queryForObject("SELECT id FROM crops WHERE public_id = ?::uuid", Long.class, crop);
        String main = data(owner.get("/api/v1/godowns"), ".godowns[0].id");
        String back = data(owner.post("/api/v1/godowns", body("name", "Back godown")), ".id");
        String farmer = data(owner.post("/api/v1/farmers", body("name", "Gurmeet Singh")), ".id");
        for (String table : List.of("charge_rules", "weight_deduction_rules", "rounding_rules", "mandi_crop_defaults")) {
            jdbc.update("UPDATE " + table + " SET is_active = false WHERE firm_id = ?", firmId);
        }
        jdbc.update("INSERT INTO mandi_crop_defaults (firm_id, firm_mandi_id, crop_id, bag_weight_kg, effective_from) VALUES (?, ?, ?, 50, ?::date)",
                firmId, firmMandiId, cropId, today);
        // 5,000 kg in the main godown at Rs 20 a kg
        String purchase = confirmedPurchase(owner, today, mandi, farmer, crop, main, 100, "100000");
        String purchaseNo = data(owner.get("/api/v1/purchases/" + purchase), ".purchaseNo");

        MockHttpServletResponse stock = staff.get("/api/v1/stock");
        assertThat(stock.getStatus()).isEqualTo(200);
        assertThat((List<String>) data(stock, ".holdings[*].quantityKg")).containsExactly("5000.000");
        assertThat((List<Integer>) data(stock, ".holdings[*].bagCount")).containsExactly(100);
        assertThat((List<String>) data(stock, ".holdings[*].value")).containsExactly("100000.00");
        assertThat(new java.math.BigDecimal(((List<String>) data(stock, ".holdings[*].avgCostPerKg")).get(0))).isEqualByComparingTo("20");
        assertThat((List<Object>) data(stock, ".awaiting")).isEmpty();

        // Moving stock: any member; checked first
        String transfers = "/api/v1/stock/transfers";
        String move = """
                {"transferDate":"%s","cropId":"%s","fromGodownId":"%s","toGodownId":"%s","quantityKg":"%s","bagCount":%s}""";
        assertThat(code(staff.post(transfers, move.formatted(today, crop, main, main, "100", "null")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(staff.post(transfers, move.formatted(plusDays(today, 1), crop, main, back, "100", "null")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(staff.post(transfers, move.formatted(today, crop, main, back, "0", "null")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(staff.post(transfers, move.formatted(today, crop, main, back, "5000.001", "null")))).isEqualTo("STOCK_NOT_ENOUGH");
        assertThat(code(staff.post(transfers, move.formatted(today, crop, main, UUID.randomUUID(), "100", "null")))).isEqualTo("GODOWN_NOT_FOUND");

        // 1,000 kg (20 bags) to the back godown at the same cost; a double tap moves it once; no entry in the books
        MockHttpServletResponse moved = staff.post(transfers, move.formatted(today, crop, main, back, "1000", "20"), "move-tap-1");
        assertThat(moved.getStatus()).isEqualTo(201);
        assertThat(staff.post(transfers, move.formatted(today, crop, main, back, "1000", "20"), "move-tap-1").getHeader("Idempotent-Replayed"))
                .isEqualTo("true");
        String transfer = data(moved, ".id");
        assertThat((String) data(moved, ".value")).isEqualTo("20000.00");
        assertThat((String) data(moved, ".fromGodown.id")).isEqualTo(main);
        assertThat((String) data(moved, ".toGodown.name")).isEqualTo("Back godown");
        assertThat((String) data(moved, ".status")).isEqualTo("ACTIVE");
        stock = staff.get("/api/v1/stock");
        assertThat((List<String>) data(stock, ".holdings[*].godown.name")).containsExactly("Back godown", "Main godown");
        assertThat((List<String>) data(stock, ".holdings[*].quantityKg")).containsExactly("1000.000", "4000.000");
        assertThat((List<Integer>) data(stock, ".holdings[*].bagCount")).containsExactly(20, 80);
        assertThat((List<String>) data(stock, ".holdings[*].value")).containsExactly("20000.00", "80000.00");
        assertThat((List<String>) data(staff.get("/api/v1/stock?godownId=" + back), ".holdings[*].quantityKg")).containsExactly("1000.000");
        assertThat((List<Object>) data(staff.get("/api/v1/stock?godownId=" + UUID.randomUUID()), ".holdings")).isEmpty();
        assertThat(count("SELECT count(*) FROM journal_entries WHERE firm_id = ? AND source_type = 'stock_transfer'", firmId)).isZero();
        assertThat(balance(firmId, "stock")).isEqualByComparingTo("100000.00");

        // Adjusting: owner only, with a reason and a note, at the average cost; never below zero
        String adjustments = "/api/v1/stock/adjustments";
        String adjust = """
                {"adjustmentDate":"%s","godownId":"%s","cropId":"%s","quantityKg":"%s","reason":"%s","notes":%s}""";
        assertThat(code(staff.post(adjustments, adjust.formatted(today, main, crop, "-100", "MOISTURE_LOSS", "\"Dried\"")))).isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(owner.post(adjustments, adjust.formatted(today, main, crop, "0", "MOISTURE_LOSS", "\"Dried\"")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(owner.post(adjustments, adjust.formatted(today, main, crop, "-100", "MOISTURE_LOSS", "null")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(owner.post(adjustments, adjust.formatted(today, main, crop, "-4000.001", "DAMAGE", "\"Rain\"")))).isEqualTo("STOCK_NOT_ENOUGH");
        MockHttpServletResponse loss = owner.post(adjustments, adjust.formatted(today, main, crop, "-100", "MOISTURE_LOSS", "\"Dried in the sun\""));
        assertThat(loss.getStatus()).isEqualTo(201);
        String lossId = data(loss, ".id");
        assertThat((String) data(loss, ".quantityKg")).isEqualTo("-100.000");
        assertThat((String) data(loss, ".value")).isEqualTo("-2000.00");
        assertThat((String) data(loss, ".reason")).isEqualTo("MOISTURE_LOSS");
        MockHttpServletResponse gain = owner.post(adjustments, adjust.formatted(today, back, crop, "50", "COUNT_CORRECTION", "\"Recounted\""));
        assertThat((String) data(gain, ".value")).isEqualTo("1000.00");
        assertThat(balance(firmId, "stock")).isEqualByComparingTo("99000.00");
        assertThat(balance(firmId, "stock_adjustment_loss")).isEqualByComparingTo("2000.00");
        assertThat(balance(firmId, "stock_adjustment_gain")).isEqualByComparingTo("-1000.00");

        // The register: newest first, each with what made it and the godown's balance after it
        MockHttpServletResponse register = staff.get("/api/v1/stock/movements?godownId=" + main);
        assertThat((Integer) data(register, ".total")).isEqualTo(3);
        assertThat((List<String>) data(register, ".items[*].type")).containsExactly("ADJUSTMENT", "TRANSFER_OUT", "PURCHASE_RECEIPT");
        assertThat((List<String>) data(register, ".items[*].quantityKg")).containsExactly("-100.000", "-1000.000", "5000.000");
        assertThat((List<String>) data(register, ".items[*].balanceKg")).containsExactly("3900.000", "4000.000", "5000.000");
        assertThat((List<String>) data(register, ".items[*].sourceKind")).containsExactly("ADJUSTMENT", "TRANSFER", "PURCHASE");
        assertThat((List<String>) data(register, ".items[*].sourceId")).containsExactly(lossId, transfer, purchase);
        assertThat((String) data(register, ".items[2].ref")).isEqualTo(purchaseNo);
        assertThat((String) data(register, ".items[1].otherGodown.id")).isEqualTo(back);
        assertThat((String) data(register, ".items[1].sourceStatus")).isEqualTo("ACTIVE");
        assertThat((String) data(register, ".items[0].reason")).isEqualTo("MOISTURE_LOSS");
        assertThat((Integer) data(staff.get("/api/v1/stock/movements"), ".total")).isEqualTo(5);
        assertThat((Integer) data(staff.get("/api/v1/stock/movements?type=TRANSFER_IN"), ".total")).isEqualTo(1);
        assertThat((Integer) data(staff.get("/api/v1/stock/movements?from=" + plusDays(today, 1)), ".total")).isZero();

        // Cancelling a transfer: owner only, with a reason; the grain goes back; refused once the grain has left
        String move2 = data(staff.post(transfers, move.formatted(today, crop, main, back, "200", "null")), ".id");
        owner.post(adjustments, adjust.formatted(today, back, crop, "-1250", "DAMAGE", "\"Flooded\""));
        assertThat(code(staff.post(transfers + "/" + move2 + "/cancel", body("reason", "Wrong godown")))).isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(owner.post(transfers + "/" + move2 + "/cancel", body("reason", " ")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(owner.post(transfers + "/" + move2 + "/cancel", body("reason", "Wrong godown")))).isEqualTo("STOCK_NOT_ENOUGH");
        assertThat(code(owner.post(transfers + "/" + UUID.randomUUID() + "/cancel", body("reason", "x")))).isEqualTo("STOCK_TRANSFER_NOT_FOUND");
        String flood = data(staff.get("/api/v1/stock/movements?godownId=" + back + "&type=ADJUSTMENT"), ".items[0].sourceId");
        MockHttpServletResponse undone = owner.post(adjustments + "/" + flood + "/cancel", body("reason", "Not flooded after all"));
        assertThat((String) data(undone, ".status")).isEqualTo("CANCELLED");
        assertThat(code(owner.post(adjustments + "/" + flood + "/cancel", body("reason", "Again")))).isEqualTo("STOCK_ADJUSTMENT_CANCELLED");
        MockHttpServletResponse back2 = owner.post(transfers + "/" + move2 + "/cancel", body("reason", "Wrong godown"));
        assertThat((String) data(back2, ".status")).isEqualTo("CANCELLED");
        assertThat((String) data(back2, ".cancelReason")).isEqualTo("Wrong godown");
        assertThat(code(owner.post(transfers + "/" + move2 + "/cancel", body("reason", "Again")))).isEqualTo("STOCK_TRANSFER_CANCELLED");
        owner.post(transfers + "/" + transfer + "/cancel", body("reason", "Moved back"));
        owner.post(adjustments + "/" + lossId + "/cancel", body("reason", "Weighed again"));
        stock = staff.get("/api/v1/stock");
        assertThat((List<String>) data(stock, ".holdings[*].quantityKg")).containsExactly("50.000", "5000.000");
        assertThat((List<String>) data(stock, ".holdings[*].value")).containsExactly("1000.00", "100000.00");
        assertThat(balance(firmId, "stock")).isEqualByComparingTo("101000.00");
        assertThat(balance(firmId, "stock_adjustment_loss")).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("SELECT sum(debit) - sum(credit) FROM journal_lines WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        register = staff.get("/api/v1/stock/movements?godownId=" + main + "&size=2");
        assertThat((List<Boolean>) data(register, ".items[*].reversal")).containsExactly(true, true);
        assertThat((Integer) data(register, ".total")).isEqualTo(7);
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'stock_transfer'", firmId)).isEqualTo(4);
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'stock_adjustment'", firmId)).isEqualTo(5);

        // Bought but not received yet: listed apart, cannot be moved
        jdbc.update("UPDATE firms SET stock_receipt_mode = 'on_receipt' WHERE id = ?", firmId);
        String waiting = confirmedPurchase(owner, today, mandi, farmer, crop, main, 20, "20000");
        stock = staff.get("/api/v1/stock");
        assertThat((List<String>) data(stock, ".awaiting[*].purchaseId")).containsExactly(waiting);
        assertThat((List<String>) data(stock, ".awaiting[*].pendingKg")).containsExactly("1000.000");
        assertThat((List<String>) data(stock, ".awaiting[*].farmerName")).containsExactly("Gurmeet Singh");
        assertThat((List<String>) data(stock, ".holdings[*].quantityKg")).containsExactly("50.000", "5000.000");

        // A locked date: nothing moved, adjusted or cancelled on or before it
        putJson(owner, "/api/v1/lock", body("lockDate", today));
        assertThat(code(staff.post(transfers, move.formatted(today, crop, main, back, "10", "null")))).isEqualTo("DATE_LOCKED");
        assertThat(code(owner.post(adjustments, adjust.formatted(today, main, crop, "-10", "OTHER", "\"x\"")))).isEqualTo("DATE_LOCKED");
    }

    @Test
    @SuppressWarnings("unchecked")
    void expensesArePaidNowOrLaterAndTheOwnerCancelsThem() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Expense Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String today = data(owner.get("/api/v1/firm-settings"), ".goLiveDate");
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        owner.post("/api/v1/firm-users", body("name", "Staff", "mobile", staffMobile, "role", "STAFF"));
        assertThat(putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);

        String mandi = defaultMandi(owner);
        Long firmMandiId = jdbc.queryForObject("SELECT id FROM firm_mandis WHERE firm_id = ? AND is_default", Long.class, firmId);
        String crop = data(owner.get("/api/v1/crops"), ".crops[0].id");
        Long cropId = jdbc.queryForObject("SELECT id FROM crops WHERE public_id = ?::uuid", Long.class, crop);
        String godown = data(owner.get("/api/v1/godowns"), ".godowns[0].id");
        String cash = data(owner.get("/api/v1/money-accounts"), ".accounts[0].id");
        String farmer = data(owner.post("/api/v1/farmers", body("name", "Harjit Singh")), ".id");
        owner.post("/api/v1/opening-balances", body("type", "MONEY_ACCOUNT", "moneyAccountId", cash, "amount", "50000"));
        for (String table : List.of("charge_rules", "weight_deduction_rules", "rounding_rules", "mandi_crop_defaults")) {
            jdbc.update("UPDATE " + table + " SET is_active = false WHERE firm_id = ?", firmId);
        }
        Long weighmentId = jdbc.queryForObject("SELECT id FROM expense_categories WHERE firm_id = ? AND system_key = 'weighment'", Long.class, firmId);
        jdbc.update("""
                INSERT INTO charge_rules (firm_id, firm_mandi_id, applies_to, name_en, basis, rate, treatment, expense_category_id,
                                          auto_apply, sort_order, effective_from)
                VALUES (?, ?, 'purchase', 'Weighment', 'fixed', 50, 'firm_pays', ?, true, 1, ?::date)""",
                firmId, firmMandiId, weighmentId, today);
        jdbc.update("INSERT INTO mandi_crop_defaults (firm_id, firm_mandi_id, crop_id, bag_weight_kg, effective_from) VALUES (?, ?, ?, 50, ?::date)",
                firmId, firmMandiId, cropId, today);
        // A purchase whose weighment (50) the firm pays later: an unpaid expense made with it
        String purchase = confirmedPurchase(owner, today, mandi, farmer, crop, godown, 100, "100000");
        String purchaseNo = data(owner.get("/api/v1/purchases/" + purchase), ".purchaseNo");

        // The categories: the ten the firm started with, in their order
        MockHttpServletResponse categories = staff.get("/api/v1/expense-categories");
        assertThat((List<String>) data(categories, ".categories[*].systemKey")).hasSize(10).startsWith("LABOUR", "TRANSPORT");
        String labour = data(categories, ".categories[0].id");
        String weighment = jdbc.queryForObject("SELECT public_id::text FROM expense_categories WHERE id = ?", String.class, weighmentId);
        String rent = jdbc.queryForObject("SELECT public_id::text FROM expense_categories WHERE firm_id = ? AND system_key = 'rent'", String.class, firmId);

        // Checked first
        String expenses = "/api/v1/expenses";
        String paidNow = """
                {"expenseDate":"%s","categoryId":"%s","amount":"%s","payeeName":"Hamali team","paidNow":true,
                 "moneyAccountId":"%s","mode":"CASH","purchaseId":%s}""";
        assertThat(code(staff.post(expenses, body("expenseDate", today, "categoryId", labour, "amount", "100")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(staff.post(expenses, paidNow.formatted(plusDays(today, 1), labour, "100", cash, "null")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(staff.post(expenses, paidNow.formatted(today, labour, "0", cash, "null")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(staff.post(expenses, """
                {"expenseDate":"%s","categoryId":"%s","amount":"100","paidNow":true}""".formatted(today, labour))))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(code(staff.post(expenses, paidNow.formatted(today, UUID.randomUUID(), "100", cash, "null")))).isEqualTo("EXPENSE_CATEGORY_NOT_FOUND");
        assertThat(code(staff.post(expenses, paidNow.formatted(today, labour, "100", UUID.randomUUID(), "null")))).isEqualTo("MONEY_ACCOUNT_NOT_FOUND");
        // PRD 15.4: the purchase already carries its weighment as a charge the firm pays
        assertThat(code(staff.post(expenses, paidNow.formatted(today, weighment, "50", cash, "\"" + purchase + "\""))))
                .isEqualTo("EXPENSE_ALREADY_ON_BILL");

        // Paid now from cash (any member): an expense and its payment, money out once; a double tap records it once
        MockHttpServletResponse hamali = staff.post(expenses, paidNow.formatted(today, labour, "1200", cash, "null"), "expense-tap-1");
        assertThat(hamali.getStatus()).isEqualTo(201);
        assertThat(staff.post(expenses, paidNow.formatted(today, labour, "1200", cash, "null"), "expense-tap-1").getHeader("Idempotent-Replayed"))
                .isEqualTo("true");
        String hamaliId = data(hamali, ".id");
        assertThat((String) data(hamali, ".voucherNo")).startsWith("EXP/");
        assertThat((String) data(hamali, ".paymentStatus")).isEqualTo("PAID");
        assertThat((String) data(hamali, ".payment.voucherNo")).startsWith("PAY/");
        assertThat((String) data(hamali, ".payment.account.id")).isEqualTo(cash);
        assertThat((String) data(hamali, ".category.systemKey")).isEqualTo("LABOUR");
        assertThat((String) data(owner.get("/api/v1/money-accounts"), ".accounts[0].balance")).isEqualTo("48800.00");
        // Loading on the purchase is not a charge it carries: allowed, and linked to it
        MockHttpServletResponse loading = staff.post(expenses, paidNow.formatted(today, labour, "300", cash, "\"" + purchase + "\""));
        assertThat((String) data(loading, ".purchase.number")).isEqualTo(purchaseNo);
        assertThat((Boolean) data(loading, ".fromBill")).isFalse();
        String loadingId = data(loading, ".id");

        // Unpaid: money unchanged; the firm owes it
        MockHttpServletResponse rentDue = staff.post(expenses, """
                {"expenseDate":"%s","categoryId":"%s","amount":"5000","payeeName":"Godown owner","paidNow":false,
                 "godownId":"%s","description":"November rent"}""".formatted(today, rent, godown));
        assertThat((String) data(rentDue, ".paymentStatus")).isEqualTo("UNPAID");
        assertThat((Object) data(rentDue, ".payment")).isNull();
        assertThat((String) data(rentDue, ".godown.id")).isEqualTo(godown);
        String rentId = data(rentDue, ".id");
        assertThat((String) data(owner.get("/api/v1/money-accounts"), ".accounts[0].balance")).isEqualTo("48500.00");
        assertThat(balance(firmId, "expenses_payable")).isEqualByComparingTo("-5050.00");

        // The register: newest first, with totals over everything that matches
        MockHttpServletResponse list = staff.get(expenses);
        assertThat((Integer) data(list, ".total")).isEqualTo(4);
        assertThat((String) data(list, ".totalAmount")).isEqualTo("6550.00");
        assertThat((String) data(list, ".unpaidAmount")).isEqualTo("5050.00");
        assertThat((Integer) data(list, ".unpaidCount")).isEqualTo(2);
        assertThat((List<String>) data(list, ".items[*].id")).first().isEqualTo(rentId);
        String weighmentExpense = jdbc.queryForObject("SELECT public_id::text FROM expenses WHERE firm_id = ? AND purchase_charge_line_id IS NOT NULL",
                String.class, firmId);
        assertThat((Integer) data(staff.get(expenses + "?state=UNPAID"), ".total")).isEqualTo(2);
        assertThat((Integer) data(staff.get(expenses + "?state=PAID"), ".total")).isEqualTo(2);
        assertThat((Integer) data(staff.get(expenses + "?q=hamali"), ".total")).isEqualTo(2);
        assertThat((Integer) data(staff.get(expenses + "?q=" + purchaseNo), ".total")).isEqualTo(2);
        assertThat((Integer) data(staff.get(expenses + "?accountId=" + cash), ".total")).isEqualTo(2);
        assertThat((Integer) data(staff.get(expenses + "?categoryId=" + rent), ".total")).isEqualTo(1);
        assertThat((Integer) data(staff.get(expenses + "?categoryId=" + UUID.randomUUID()), ".total")).isZero();
        assertThat((Integer) data(staff.get(expenses + "?from=" + plusDays(today, 1)), ".total")).isZero();
        assertThat((List<Boolean>) data(staff.get(expenses + "?categoryId=" + weighment), ".items[*].fromBill")).containsExactly(true);

        // Paying later (any member), in full; not before the expense; once
        String pay = "/pay";
        assertThat(code(staff.post(expenses + "/" + rentId + pay, body("paymentDate", plusDays(today, 1), "moneyAccountId", cash, "mode", "CASH"))))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(code(staff.post(expenses + "/" + rentId + pay, body("paymentDate", plusDays(today, -1), "moneyAccountId", cash, "mode", "CASH"))))
                .isEqualTo("VALIDATION_FAILED");
        MockHttpServletResponse rentPaid = staff.post(expenses + "/" + rentId + pay, body("paymentDate", today, "moneyAccountId", cash,
                "mode", "UPI", "reference", "UTR 123"));
        assertThat((String) data(rentPaid, ".paymentStatus")).isEqualTo("PAID");
        assertThat((String) data(rentPaid, ".payment.reference")).isEqualTo("UTR 123");
        assertThat(code(staff.post(expenses + "/" + rentId + pay, body("paymentDate", today, "moneyAccountId", cash, "mode", "CASH"))))
                .isEqualTo("EXPENSE_ALREADY_PAID");
        assertThat(code(staff.post(expenses + "/" + UUID.randomUUID() + pay, body("paymentDate", today, "moneyAccountId", cash, "mode", "CASH"))))
                .isEqualTo("EXPENSE_NOT_FOUND");
        // The purchase's weighment too
        staff.post(expenses + "/" + weighmentExpense + pay, body("paymentDate", today, "moneyAccountId", cash, "mode", "CASH"));
        assertThat((String) data(owner.get("/api/v1/money-accounts"), ".accounts[0].balance")).isEqualTo("43450.00");
        assertThat(balance(firmId, "expenses_payable")).isEqualByComparingTo("0");
        assertThat((Integer) data(staff.get(expenses), ".unpaidCount")).isZero();

        // Cancelling: owner only, with a reason; not a purchase's charge; the payment goes back
        assertThat(code(staff.post(expenses + "/" + rentId + "/cancel", body("reason", "Wrong month")))).isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(owner.post(expenses + "/" + rentId + "/cancel", body("reason", " ")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(owner.post(expenses + "/" + weighmentExpense + "/cancel", body("reason", "x")))).isEqualTo("EXPENSE_FROM_BILL");
        MockHttpServletResponse rentCancelled = owner.post(expenses + "/" + rentId + "/cancel", body("reason", "Wrong month"));
        assertThat((String) data(rentCancelled, ".status")).isEqualTo("CANCELLED");
        assertThat((String) data(rentCancelled, ".cancelReason")).isEqualTo("Wrong month");
        assertThat(code(owner.post(expenses + "/" + rentId + "/cancel", body("reason", "Again")))).isEqualTo("EXPENSE_CANCELLED");
        assertThat(code(staff.post(expenses + "/" + rentId + pay, body("paymentDate", today, "moneyAccountId", cash, "mode", "CASH"))))
                .isEqualTo("EXPENSE_CANCELLED");
        owner.post(expenses + "/" + hamaliId + "/cancel", body("reason", "Entered twice"));
        assertThat((String) data(owner.get("/api/v1/money-accounts"), ".accounts[0].balance")).isEqualTo("49650.00");
        assertThat(count("SELECT count(*) FROM payments WHERE firm_id = ? AND kind = 'expense_payment' AND status = 'cancelled'", firmId)).isEqualTo(2);

        // Cancelling the purchase takes its weighment and that payment with it; the loading linked to it stays
        assertThat(owner.post("/api/v1/purchases/" + purchase + "/cancel", body("reason", "Wrong farmer")).getStatus()).isEqualTo(200);
        assertThat((String) data(owner.get("/api/v1/money-accounts"), ".accounts[0].balance")).isEqualTo("49700.00");
        list = staff.get(expenses + "?state=CANCELLED");
        assertThat((Integer) data(list, ".total")).isEqualTo(3);
        assertThat((List<String>) data(staff.get(expenses + "?state=PAID"), ".items[*].id")).containsExactly(loadingId);
        assertThat((String) data(staff.get(expenses), ".totalAmount")).isEqualTo("300.00");
        assertThat(balance(firmId, "expenses_payable")).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("SELECT sum(debit) - sum(credit) FROM journal_lines WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'expense'", firmId)).isEqualTo(7);

        // A locked date: nothing recorded, paid or cancelled on or before it
        putJson(owner, "/api/v1/lock", body("lockDate", today));
        assertThat(code(staff.post(expenses, paidNow.formatted(today, labour, "100", cash, "null")))).isEqualTo("DATE_LOCKED");
        assertThat(code(owner.post(expenses + "/" + loadingId + "/cancel", body("reason", "x")))).isEqualTo("DATE_LOCKED");
    }

    @Test
    @SuppressWarnings("unchecked")
    void ownerMoneyAndTransfersMoveCashAndBankAndShowInTheBooks() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Money Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String today = data(owner.get("/api/v1/firm-settings"), ".goLiveDate");
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        owner.post("/api/v1/firm-users", body("name", "Staff", "mobile", staffMobile, "role", "STAFF"));
        assertThat(putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);

        String cash = data(owner.get("/api/v1/money-accounts"), ".accounts[0].id");
        String bank = data(owner.post("/api/v1/money-accounts", body("name", "SBI Current", "type", "BANK")), ".id");
        owner.post("/api/v1/opening-balances", body("type", "MONEY_ACCOUNT", "moneyAccountId", cash, "amount", "10000"));
        String farmer = data(owner.post("/api/v1/farmers", body("name", "Harjit Singh")), ".id");
        staff.post("/api/v1/farmer-payments", body("farmerId", farmer, "paymentDate", today, "amount", "1000",
                "moneyAccountId", cash, "mode", "CASH"));

        // Owner money: owner only, checked first
        String ownerMoney = "/api/v1/owner-money";
        String add = """
                {"kind":"%s","entryDate":"%s","amount":"%s","moneyAccountId":"%s","mode":"%s","notes":%s}""";
        assertThat(code(staff.post(ownerMoney, add.formatted("OWNER_CAPITAL_IN", today, "500", bank, "NEFT_RTGS", "null"))))
                .isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(owner.post(ownerMoney, add.formatted("FARMER_PAYMENT", today, "500", bank, "NEFT_RTGS", "null"))))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(code(owner.post(ownerMoney, add.formatted("OWNER_CAPITAL_IN", plusDays(today, 1), "500", bank, "NEFT_RTGS", "null"))))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(code(owner.post(ownerMoney, add.formatted("OWNER_CAPITAL_IN", today, "0", bank, "NEFT_RTGS", "null"))))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(code(owner.post(ownerMoney, add.formatted("OWNER_CAPITAL_IN", today, "500", UUID.randomUUID(), "NEFT_RTGS", "null"))))
                .isEqualTo("MONEY_ACCOUNT_NOT_FOUND");

        // The owner adds 2,00,000 to the bank (RCT voucher), a double tap records it once
        MockHttpServletResponse capital = owner.post(ownerMoney,
                add.formatted("OWNER_CAPITAL_IN", today, "200000", bank, "NEFT_RTGS", "\"Capital for the season\""), "capital-tap-1");
        assertThat(capital.getStatus()).isEqualTo(201);
        assertThat(owner.post(ownerMoney, add.formatted("OWNER_CAPITAL_IN", today, "200000", bank, "NEFT_RTGS",
                "\"Capital for the season\""), "capital-tap-1").getHeader("Idempotent-Replayed")).isEqualTo("true");
        String capitalId = data(capital, ".id");
        assertThat((String) data(capital, ".voucherNo")).startsWith("RCT/");
        assertThat((String) data(capital, ".account.id")).isEqualTo(bank);
        assertThat((String) data(staff.get(ownerMoney + "/" + capitalId), ".notes")).isEqualTo("Capital for the season");
        // ... and withdraws 2,500 from cash (PAY voucher)
        MockHttpServletResponse drawing = owner.post(ownerMoney, add.formatted("OWNER_WITHDRAWAL", today, "2500", cash, "CASH",
                "\"Household\""));
        String drawingId = data(drawing, ".id");
        assertThat((String) data(drawing, ".voucherNo")).startsWith("PAY/");
        assertThat(balance(firmId, "owner_capital")).isEqualByComparingTo("-200000.00");
        assertThat(balance(firmId, "owner_drawings")).isEqualByComparingTo("2500.00");

        // Transfers: any member, two different active accounts; the total does not change
        String transfers = "/api/v1/money-transfers";
        String move = """
                {"transferDate":"%s","fromAccountId":"%s","toAccountId":"%s","amount":"%s","mode":"CASH","notes":"Drawn for payments"}""";
        assertThat(code(staff.post(transfers, move.formatted(today, bank, bank, "100")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(staff.post(transfers, move.formatted(today, bank, UUID.randomUUID(), "100")))).isEqualTo("MONEY_ACCOUNT_NOT_FOUND");
        MockHttpServletResponse drawn = staff.post(transfers, move.formatted(today, bank, cash, "50000"));
        assertThat(drawn.getStatus()).isEqualTo(201);
        String drawnId = data(drawn, ".id");
        assertThat((String) data(drawn, ".voucherNo")).startsWith("PAY/");
        assertThat((String) data(drawn, ".from.id")).isEqualTo(bank);
        assertThat((String) data(drawn, ".to.id")).isEqualTo(cash);
        MockHttpServletResponse accounts = owner.get("/api/v1/money-accounts");
        assertThat((List<String>) data(accounts, ".accounts[*].balance")).containsExactly("56500.00", "150000.00");
        // Going below zero is allowed (the screen warns first)
        String overdrawn = data(staff.post(transfers, move.formatted(today, cash, bank, "60000")), ".id");
        assertThat((String) data(owner.get("/api/v1/money-accounts"), ".accounts[0].balance")).isEqualTo("-3500.00");

        // The cash book: opening, the farmer payment, the withdrawal, both transfers, oldest first with running balances
        MockHttpServletResponse book = staff.get("/api/v1/money-accounts/" + cash + "/book");
        assertThat((String) data(book, ".openingBalance")).isEqualTo("0.00");
        assertThat((String) data(book, ".closingBalance")).isEqualTo("-3500.00");
        assertThat((List<String>) data(book, ".entries[*].source"))
                .containsExactly("OPENING_BALANCE_ENTRY", "PAYMENT", "PAYMENT", "PAYMENT", "PAYMENT");
        assertThat((List<String>) data(book, ".entries[*].paymentKind"))
                .containsExactly(null, "FARMER_PAYMENT", "OWNER_WITHDRAWAL", "ACCOUNT_TRANSFER", "ACCOUNT_TRANSFER");
        assertThat((List<String>) data(book, ".entries[*].change"))
                .containsExactly("10000.00", "-1000.00", "-2500.00", "50000.00", "-60000.00");
        assertThat((List<String>) data(book, ".entries[*].balance"))
                .containsExactly("10000.00", "9000.00", "6500.00", "56500.00", "-3500.00");
        assertThat((String) data(book, ".entries[1].party.name")).isEqualTo("Harjit Singh");
        assertThat((String) data(book, ".entries[2].detail")).isEqualTo("Household");
        assertThat((String) data(book, ".entries[3].otherAccount.name")).isEqualTo("SBI Current");
        assertThat((String) data(book, ".entries[3].recordId")).isEqualTo(drawnId);
        // The bank book sees the same transfer the other way
        MockHttpServletResponse bankBook = staff.get("/api/v1/money-accounts/" + bank + "/book");
        assertThat((List<String>) data(bankBook, ".entries[*].change")).containsExactly("200000.00", "-50000.00", "60000.00");
        assertThat((String) data(bankBook, ".entries[1].otherAccount.id")).isEqualTo(cash);
        // A period: what came before is brought forward
        assertThat((String) data(staff.get("/api/v1/money-accounts/" + cash + "/book?from=" + plusDays(today, 1)), ".openingBalance"))
                .isEqualTo("-3500.00");
        assertThat((List<?>) data(staff.get("/api/v1/money-accounts/" + cash + "/book?from=" + plusDays(today, 1)), ".entries")).isEmpty();
        assertThat(code(staff.get("/api/v1/money-accounts/" + cash + "/book?from=" + plusDays(today, 1) + "&to=" + today)))
                .isEqualTo("VALIDATION_FAILED");
        assertThat(code(staff.get("/api/v1/money-accounts/" + UUID.randomUUID() + "/book"))).isEqualTo("MONEY_ACCOUNT_NOT_FOUND");

        // Cancelling: owner only, with a reason, once; reversed on the original date, the record stays
        assertThat(code(staff.post(transfers + "/" + overdrawn + "/cancel", body("reason", "Wrong way")))).isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(owner.post(transfers + "/" + overdrawn + "/cancel", body("reason", " ")))).isEqualTo("VALIDATION_FAILED");
        MockHttpServletResponse undone = owner.post(transfers + "/" + overdrawn + "/cancel", body("reason", "Wrong way"));
        assertThat((String) data(undone, ".status")).isEqualTo("CANCELLED");
        assertThat((String) data(undone, ".cancelReason")).isEqualTo("Wrong way");
        assertThat(code(owner.post(transfers + "/" + overdrawn + "/cancel", body("reason", "Again")))).isEqualTo("MONEY_TRANSFER_CANCELLED");
        assertThat(code(owner.post(transfers + "/" + capitalId + "/cancel", body("reason", "x")))).isEqualTo("MONEY_TRANSFER_NOT_FOUND");
        assertThat(code(staff.post(ownerMoney + "/" + drawingId + "/cancel", body("reason", "x")))).isEqualTo("PERMISSION_REQUIRED");
        assertThat((String) data(owner.post(ownerMoney + "/" + drawingId + "/cancel", body("reason", "Not taken")), ".status"))
                .isEqualTo("CANCELLED");
        assertThat(code(owner.post(ownerMoney + "/" + drawingId + "/cancel", body("reason", "Again")))).isEqualTo("OWNER_MONEY_CANCELLED");
        assertThat(code(owner.post(ownerMoney + "/" + drawnId + "/cancel", body("reason", "x")))).isEqualTo("OWNER_MONEY_NOT_FOUND");
        assertThat((List<String>) data(owner.get("/api/v1/money-accounts"), ".accounts[*].balance"))
                .containsExactly("59000.00", "150000.00");
        assertThat(balance(firmId, "owner_drawings")).isEqualByComparingTo("0");
        book = staff.get("/api/v1/money-accounts/" + cash + "/book");
        assertThat((List<Boolean>) data(book, ".entries[*].reversal")).containsExactly(false, false, false, false, false, true, true);
        assertThat((List<String>) data(book, ".entries[*].recordStatus"))
                .containsExactly("ACTIVE", "ACTIVE", "CANCELLED", "ACTIVE", "CANCELLED", "CANCELLED", "CANCELLED");
        assertThat((String) data(book, ".closingBalance")).isEqualTo("59000.00");
        assertThat(jdbc.queryForObject("SELECT sum(debit) - sum(credit) FROM journal_lines WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'owner_money'", firmId)).isEqualTo(3);
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'money_transfer'", firmId)).isEqualTo(3);

        // A locked date: nothing recorded or cancelled on or before it
        putJson(owner, "/api/v1/lock", body("lockDate", today));
        assertThat(code(owner.post(ownerMoney, add.formatted("OWNER_CAPITAL_IN", today, "500", bank, "NEFT_RTGS", "null"))))
                .isEqualTo("DATE_LOCKED");
        assertThat(code(staff.post(transfers, move.formatted(today, bank, cash, "100")))).isEqualTo("DATE_LOCKED");
        assertThat(code(owner.post(ownerMoney + "/" + capitalId + "/cancel", body("reason", "x")))).isEqualTo("DATE_LOCKED");
        assertThat(code(owner.post(transfers + "/" + drawnId + "/cancel", body("reason", "x")))).isEqualTo("DATE_LOCKED");

        // Another firm sees none of it
        String otherMobile = newMobile();
        Browser other = registered(otherMobile, "mandi@123");
        other.post("/api/v1/firms", body("name", "Other Firm", "mobile", otherMobile));
        assertThat(code(other.get(ownerMoney + "/" + capitalId))).isEqualTo("OWNER_MONEY_NOT_FOUND");
        assertThat(code(other.get(transfers + "/" + drawnId))).isEqualTo("MONEY_TRANSFER_NOT_FOUND");
        assertThat(code(other.get("/api/v1/money-accounts/" + cash + "/book"))).isEqualTo("MONEY_ACCOUNT_NOT_FOUND");
    }

    @Test
    @SuppressWarnings("unchecked")
    void staffRequestsDeductionsThatOnlyTheOwnerApprovesRejectsOrCancels() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Deduction Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String today = data(owner.get("/api/v1/firm-settings"), ".goLiveDate");
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        owner.post("/api/v1/firm-users", body("name", "Staff", "mobile", staffMobile, "role", "STAFF"));
        assertThat(putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);

        // No charges: 50 kg bags at 2000 a quintal
        String mandi = defaultMandi(owner);
        Long firmMandiId = jdbc.queryForObject("SELECT id FROM firm_mandis WHERE firm_id = ? AND is_default", Long.class, firmId);
        String crop = data(owner.get("/api/v1/crops"), ".crops[0].id");
        Long cropId = jdbc.queryForObject("SELECT id FROM crops WHERE public_id = ?::uuid", Long.class, crop);
        String godown = data(owner.get("/api/v1/godowns"), ".godowns[0].id");
        String cash = data(owner.get("/api/v1/money-accounts"), ".accounts[0].id");
        for (String table : List.of("charge_rules", "weight_deduction_rules", "rounding_rules", "mandi_crop_defaults")) {
            jdbc.update("UPDATE " + table + " SET is_active = false WHERE firm_id = ?", firmId);
        }
        jdbc.update("INSERT INTO mandi_crop_defaults (firm_id, firm_mandi_id, crop_id, bag_weight_kg, effective_from) VALUES (?, ?, ?, 50, ?::date)",
                firmId, firmMandiId, cropId, today);
        owner.post("/api/v1/opening-balances", body("type", "MONEY_ACCOUNT", "moneyAccountId", cash, "amount", "50000"));

        String farmer = data(owner.post("/api/v1/farmers", body("name", "Jagtar Singh", "villageCity", "Bhadson")), ".id");
        String other = data(owner.post("/api/v1/farmers", body("name", "Gurmeet Kaur")), ".id");
        String first = confirmedPurchase(staff, today, mandi, farmer, crop, godown, 10, "10000");
        String second = confirmedPurchase(staff, today, mandi, farmer, crop, godown, 20, "20000");
        String theirs = confirmedPurchase(staff, today, mandi, other, crop, godown, 10, "10000");
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("30000.00");

        // What a request checks
        String deductions = "/api/v1/farmer-deductions";
        String request = """
                {"farmerId":"%s","requestDate":"%s","amount":"%s","reason":"%s","purchaseId":%s}""";
        MockHttpServletResponse invalid = staff.post(deductions, request.formatted(farmer, plusDays(today, 1), "0", " ", "null"));
        assertThat(code(invalid)).isEqualTo("VALIDATION_FAILED");
        assertThat((List<String>) JsonPath.read(invalid.getContentAsString(), "$.errors[*].field"))
                .containsExactly("requestDate", "amount", "reason");
        assertThat(code(staff.post(deductions, request.formatted(farmer, today, "10000.01", "Wet paddy", "\"" + first + "\""))))
                .isEqualTo("DEDUCTION_MORE_THAN_DUE");
        assertThat(code(staff.post(deductions, request.formatted(farmer, today, "10", "Wet paddy", "\"" + theirs + "\""))))
                .isEqualTo("DEDUCTION_PURCHASE_NOT_OPEN");
        assertThat(count("SELECT count(*) FROM farmer_adjustment_requests WHERE firm_id = ?", firmId)).isZero();

        // Staff asks for 500 off the first purchase (a double tap saves it once) and 300 off the balance two days ago
        MockHttpServletResponse asked = staff.post(deductions,
                request.formatted(farmer, today, "500", "Wet paddy", "\"" + first + "\""), "deduct-tap-1");
        assertThat(asked.getStatus()).isEqualTo(201);
        assertThat(staff.post(deductions, request.formatted(farmer, today, "500", "Wet paddy", "\"" + first + "\""), "deduct-tap-1")
                .getHeader("Idempotent-Replayed")).isEqualTo("true");
        String wet = data(asked, ".id");
        assertThat((String) data(asked, ".status")).isEqualTo("PENDING");
        assertThat((String) data(asked, ".farmer.name")).isEqualTo("Jagtar Singh");
        assertThat((String) data(asked, ".purchase.id")).isEqualTo(first);
        assertThat((String) data(asked, ".amount")).isEqualTo("500.00");
        assertThat((String) data(asked, ".requestedBy")).isEqualTo("Ramesh Kumar");
        String bags = data(staff.post(deductions, request.formatted(farmer, plusDays(today, -2), "300", "Bags not returned", "null")), ".id");

        // Nothing changes until the owner approves; the owner sees what waits
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("30000.00");
        MockHttpServletResponse waiting = owner.get(deductions + "?status=PENDING");
        assertThat((Integer) data(waiting, ".total")).isEqualTo(2);
        assertThat((List<String>) data(waiting, ".items[*].id")).containsExactly(wet, bags);
        assertThat((Integer) data(waiting, ".pendingCount")).isEqualTo(2);
        assertThat((String) data(waiting, ".pendingAmount")).isEqualTo("800.00");
        assertThat(code(staff.post(deductions + "/" + wet + "/approve", "{}"))).isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(staff.post(deductions + "/" + wet + "/reject", "{}"))).isEqualTo("PERMISSION_REQUIRED");

        // Approved: posted on its date, settling part of the first purchase
        MockHttpServletResponse approved = owner.post(deductions + "/" + wet + "/approve", body("note", "Checked the lot"));
        assertThat((String) data(approved, ".status")).isEqualTo("APPROVED");
        assertThat((String) data(approved, ".effectiveDate")).isEqualTo(today);
        assertThat((String) data(approved, ".decisionNote")).isEqualTo("Checked the lot");
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("29500.00");
        MockHttpServletResponse bill = owner.get("/api/v1/purchases/" + first);
        assertThat((String) data(bill, ".deductedAmount")).isEqualTo("500.00");
        assertThat((String) data(bill, ".outstanding")).isEqualTo("9500.00");
        assertThat((String) data(bill, ".paymentStatus")).isEqualTo("PARTIALLY_PAID");
        assertThat(balance(firmId, "farmer_adjustments_recovered")).isEqualByComparingTo("-500");
        assertThat((List<String>) data(staff.get("/api/v1/farmer-payments/open-bills?farmerId=" + farmer), ".bills[*].outstanding"))
                .containsExactly("9500.00", "20000.00");
        assertThat(code(owner.post(deductions + "/" + wet + "/approve", "{}"))).isEqualTo("DEDUCTION_NOT_PENDING");
        assertThat(code(owner.post("/api/v1/purchases/" + first + "/cancel", body("reason", "Wrong farmer"))))
                .isEqualTo("PURCHASE_HAS_DEDUCTIONS");

        // A request is checked again when approved: the second purchase was paid in full meanwhile
        String late = data(staff.post(deductions, request.formatted(farmer, today, "100", "Late delivery", "\"" + second + "\"")), ".id");
        assertThat(owner.post("/api/v1/farmer-payments", """
                {"farmerId":"%s","paymentDate":"%s","amount":"20000","moneyAccountId":"%s","mode":"CASH",
                 "allocations":[{"billId":"%s","amount":"20000"}]}""".formatted(farmer, today, cash, second)).getStatus()).isEqualTo(201);
        assertThat(code(owner.post(deductions + "/" + late + "/approve", "{}"))).isEqualTo("DEDUCTION_MORE_THAN_DUE");
        MockHttpServletResponse rejected = owner.post(deductions + "/" + late + "/reject", body("note", "Paid already"));
        assertThat((String) data(rejected, ".status")).isEqualTo("REJECTED");
        assertThat(code(owner.post(deductions + "/" + late + "/cancel", body("reason", "x")))).isEqualTo("DEDUCTION_NOT_APPROVED");
        assertThat((String) data(owner.get("/api/v1/purchases/" + second), ".paymentStatus")).isEqualTo("PAID");

        // A request on a locked date is posted on an open date the owner gives, not before the request
        putJson(owner, "/api/v1/lock", body("lockDate", plusDays(today, -1)));
        String approve = deductions + "/" + bags + "/approve";
        assertThat(code(owner.post(approve, "{}"))).isEqualTo("DATE_LOCKED");
        assertThat(code(owner.post(approve, body("effectiveDate", plusDays(today, -1))))).isEqualTo("DATE_LOCKED");
        assertThat(code(owner.post(approve, body("effectiveDate", plusDays(today, 1))))).isEqualTo("VALIDATION_FAILED");
        MockHttpServletResponse moved = owner.post(approve, body("effectiveDate", today));
        assertThat((String) data(moved, ".status")).isEqualTo("APPROVED");
        assertThat((String) data(moved, ".requestDate")).isEqualTo(plusDays(today, -2));
        assertThat((String) data(moved, ".effectiveDate")).isEqualTo(today);
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("9200.00");
        assertThat(code(staff.post(deductions, request.formatted(farmer, plusDays(today, -1), "10", "Late", "null"))))
                .isEqualTo("DATE_LOCKED");

        // The farmer's ledger shows each approved deduction with its reason
        MockHttpServletResponse statement = staff.get("/api/v1/farmers/" + farmer + "/statement");
        assertThat((List<String>) data(statement, ".entries[*].source")).containsExactly(
                "PURCHASE", "PURCHASE", "FARMER_ADJUSTMENT_REQUEST", "PAYMENT", "FARMER_ADJUSTMENT_REQUEST");
        assertThat((String) data(statement, ".entries[2].ref")).isEqualTo("Wet paddy");
        assertThat((String) data(statement, ".entries[2].sourceId")).isEqualTo(wet);
        assertThat((String) data(statement, ".entries[2].change")).isEqualTo("-500.00");

        // The register: filters, and one deduction
        assertThat((Integer) data(staff.get(deductions + "?farmerId=" + farmer), ".total")).isEqualTo(3);
        assertThat((Integer) data(staff.get(deductions + "?purchaseId=" + first), ".total")).isEqualTo(1);
        assertThat((Integer) data(staff.get(deductions + "?q=WET"), ".total")).isEqualTo(1);
        assertThat((Integer) data(staff.get(deductions + "?status=APPROVED"), ".total")).isEqualTo(2);
        assertThat((Integer) data(staff.get(deductions + "?farmerId=" + UUID.randomUUID()), ".total")).isZero();
        assertThat((Integer) data(staff.get(deductions), ".pendingCount")).isZero();
        assertThat((String) data(staff.get(deductions + "/" + late), ".decisionNote")).isEqualTo("Paid already");
        assertThat(code(staff.get(deductions + "/" + UUID.randomUUID()))).isEqualTo("DEDUCTION_NOT_FOUND");

        // Cancelling: owner only, with a reason; the purchase owes it again and can then be cancelled
        String cancel = deductions + "/" + wet + "/cancel";
        assertThat(code(staff.post(cancel, body("reason", "Dry after all")))).isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(owner.post(cancel, body("reason", " ")))).isEqualTo("VALIDATION_FAILED");
        MockHttpServletResponse cancelled = owner.post(cancel, body("reason", "Dry after all"));
        assertThat((String) data(cancelled, ".status")).isEqualTo("CANCELLED");
        assertThat((String) data(cancelled, ".cancelReason")).isEqualTo("Dry after all");
        assertThat((String) data(owner.get("/api/v1/farmers/" + farmer), ".balance")).isEqualTo("9700.00");
        assertThat((String) data(owner.get("/api/v1/purchases/" + first), ".paymentStatus")).isEqualTo("UNPAID");
        assertThat((String) data(owner.get("/api/v1/purchases/" + first), ".outstanding")).isEqualTo("10000.00");
        assertThat(code(owner.post(cancel, body("reason", "Again")))).isEqualTo("DEDUCTION_NOT_APPROVED");
        assertThat(owner.post("/api/v1/purchases/" + first + "/cancel", body("reason", "Wrong farmer")).getStatus()).isEqualTo(200);
        assertThat(code(staff.post(deductions, request.formatted(farmer, today, "10", "Wet", "\"" + first + "\""))))
                .isEqualTo("DEDUCTION_PURCHASE_NOT_OPEN");

        assertThat(jdbc.queryForObject("SELECT sum(debit) - sum(credit) FROM journal_lines WHERE firm_id = ?", java.math.BigDecimal.class, firmId))
                .isEqualByComparingTo("0");
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'farmer_adjustment_request'", firmId))
                .isEqualTo(7);
    }

    @Test
    @SuppressWarnings("unchecked")
    void reportsOverviewAndDashboardAreReadFromTheBooks() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Report Firm", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String today = data(owner.get("/api/v1/firm-settings"), ".goLiveDate");
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        owner.post("/api/v1/firm-users", body("name", "Staff", "mobile", staffMobile, "role", "STAFF"));
        assertThat(putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);

        // Purchase charges: 100 taken from the farmer, 50 weighment the firm pays (left unpaid). No sale charges.
        String mandi = defaultMandi(owner);
        Long firmMandiId = jdbc.queryForObject("SELECT id FROM firm_mandis WHERE firm_id = ? AND is_default", Long.class, firmId);
        String crop = data(owner.get("/api/v1/crops"), ".crops[0].id");
        Long cropId = jdbc.queryForObject("SELECT id FROM crops WHERE public_id = ?::uuid", Long.class, crop);
        String godown = data(owner.get("/api/v1/godowns"), ".godowns[0].id");
        String cash = data(owner.get("/api/v1/money-accounts"), ".accounts[0].id");
        for (String table : List.of("charge_rules", "weight_deduction_rules", "rounding_rules", "mandi_crop_defaults")) {
            jdbc.update("UPDATE " + table + " SET is_active = false WHERE firm_id = ?", firmId);
        }
        Long weighmentId = jdbc.queryForObject("SELECT id FROM expense_categories WHERE firm_id = ? AND system_key = 'weighment'", Long.class, firmId);
        jdbc.update("""
                INSERT INTO charge_rules (firm_id, firm_mandi_id, applies_to, name_en, basis, rate, treatment, expense_category_id,
                                          auto_apply, sort_order, effective_from)
                VALUES (?, ?, 'purchase', 'Dharmada', 'fixed', 100, 'deduct_from_farmer', null, true, 1, ?::date),
                       (?, ?, 'purchase', 'Weighment', 'fixed', 50, 'firm_pays', ?, true, 2, ?::date)""",
                firmId, firmMandiId, today, firmId, firmMandiId, weighmentId, today);
        jdbc.update("INSERT INTO mandi_crop_defaults (firm_id, firm_mandi_id, crop_id, bag_weight_kg, effective_from) VALUES (?, ?, ?, 50, ?::date)",
                firmId, firmMandiId, cropId, today);

        // Nothing recorded yet: everything is zero and the sides agree
        MockHttpServletResponse empty = staff.get("/api/v1/financial-overview");
        assertThat((String) data(empty, ".assets")).isEqualTo("0.00");
        assertThat((String) data(empty, ".ownerSide")).isEqualTo("0.00");
        assertThat((String) data(staff.get("/api/v1/reports/profit"), ".profit")).isEqualTo("0.00");

        // A day of trade
        owner.post("/api/v1/opening-balances", body("type", "MONEY_ACCOUNT", "moneyAccountId", cash, "amount", "50000"));
        String farmer = data(owner.post("/api/v1/farmers", body("name", "Jagtar Singh")), ".id");
        String other = data(owner.post("/api/v1/farmers", body("name", "Gurmeet Kaur")), ".id");
        String client = data(owner.post("/api/v1/clients", body("name", "Bharat Rice Mill")), ".id");
        String purchase = confirmedPurchase(staff, today, mandi, farmer, crop, godown, 10, "9900");   // 500 kg, gross 10000
        String sale = data(staff.post("/api/v1/sales", """
                {"saleDate":"%s","clientId":"%s","cropId":"%s","godownId":"%s","mandiId":"%s","quantityKg":"300",
                 "rate":"2500","rateUnit":"PER_QUINTAL"}""".formatted(today, client, crop, godown, mandi)), ".id");
        assertThat(staff.post("/api/v1/sales/" + sale + "/confirm", body("expectedNetReceivable", "7500")).getStatus()).isEqualTo(200);
        String labour = data(staff.get("/api/v1/expense-categories"), ".categories[0].id");
        assertThat(staff.post("/api/v1/expenses", """
                {"expenseDate":"%s","categoryId":"%s","amount":"200","paidNow":true,"moneyAccountId":"%s","mode":"CASH"}"""
                .formatted(today, labour, cash)).getStatus()).isEqualTo(201);
        String deduction = data(staff.post("/api/v1/farmer-deductions", """
                {"farmerId":"%s","requestDate":"%s","amount":"300","reason":"Wet paddy","purchaseId":"%s"}"""
                .formatted(farmer, today, purchase)), ".id");
        owner.post("/api/v1/farmer-deductions/" + deduction + "/approve", "{}");
        String money = """
                {"kind":"%s","entryDate":"%s","amount":"%s","moneyAccountId":"%s","mode":"CASH"}""";
        assertThat(owner.post("/api/v1/owner-money", money.formatted("OWNER_CAPITAL_IN", today, "1000", cash)).getStatus()).isEqualTo(201);
        assertThat(owner.post("/api/v1/owner-money", money.formatted("OWNER_WITHDRAWAL", today, "500", cash)).getStatus()).isEqualTo(201);
        assertThat(staff.post("/api/v1/farmer-payments", """
                {"farmerId":"%s","paymentDate":"%s","amount":"1000","moneyAccountId":"%s","mode":"CASH"}"""
                .formatted(other, today, cash)).getStatus()).isEqualTo(201);   // an advance: nothing to settle

        // Profit = 7500 sales - 6000 cost + 100 taken from the farmer + 300 approved deduction - 250 expenses = 1650
        MockHttpServletResponse profit = staff.get("/api/v1/reports/profit?from=" + today + "&to=" + today);
        assertThat((String) data(profit, ".grossSales")).isEqualTo("7500.00");
        assertThat((String) data(profit, ".netSales")).isEqualTo("7500.00");
        assertThat((String) data(profit, ".costOfGoods")).isEqualTo("6000.00");
        assertThat((String) data(profit, ".farmerDeductions")).isEqualTo("100.00");
        assertThat((String) data(profit, ".approvedDeductions")).isEqualTo("300.00");
        assertThat((String) data(profit, ".expenses")).isEqualTo("250.00");
        assertThat((String) data(profit, ".profit")).isEqualTo("1650.00");
        assertThat((Integer) data(profit, ".saleCount")).isEqualTo(1);
        assertThat((List<String>) data(profit, ".expensesByCategory[*].systemKey")).containsExactly("LABOUR", "WEIGHMENT");
        assertThat((String) data(staff.get("/api/v1/reports/profit?from=" + plusDays(today, -3) + "&to=" + plusDays(today, -1)), ".profit"))
                .isEqualTo("0.00");
        assertThat(code(staff.get("/api/v1/reports/profit?from=" + today + "&to=" + plusDays(today, -1)))).isEqualTo("VALIDATION_FAILED");

        // Margin per sale, charges and expenses by category
        MockHttpServletResponse margins = staff.get("/api/v1/reports/sale-margins");
        assertThat((List<String>) data(margins, ".rows[*].id")).containsExactly(sale);
        assertThat((String) data(margins, ".rows[0].client")).isEqualTo("Bharat Rice Mill");
        assertThat((String) data(margins, ".rows[0].costOfGoods")).isEqualTo("6000.00");
        assertThat((String) data(margins, ".margin")).isEqualTo("1500.00");
        MockHttpServletResponse charges = staff.get("/api/v1/reports/charges");
        assertThat((List<String>) data(charges, ".rows[*].nameEn")).containsExactly("Dharmada", "Weighment");
        assertThat((List<String>) data(charges, ".rows[*].treatment")).containsExactly("DEDUCT_FROM_FARMER", "FIRM_PAYS");
        assertThat((List<String>) data(charges, ".rows[*].amount")).containsExactly("100.00", "50.00");
        assertThat((List<?>) data(staff.get("/api/v1/reports/charges?side=SALE"), ".rows")).isEmpty();
        MockHttpServletResponse byCategory = staff.get("/api/v1/reports/expenses-by-category");
        assertThat((List<String>) data(byCategory, ".rows[*].systemKey")).containsExactly("LABOUR", "WEIGHMENT");
        assertThat((List<String>) data(byCategory, ".rows[*].paid")).containsExactly("200.00", "0.00");
        assertThat((List<String>) data(byCategory, ".rows[*].unpaid")).containsExactly("0.00", "50.00");
        assertThat((List<String>) data(byCategory, ".rows[*].fromBills")).containsExactly("0.00", "50.00");

        // The position: cash 50000 + 1000 - 500 - 200 - 1000, stock 10000 - 6000, the mill owes 7500, a farmer holds 1000 ahead;
        // the farmer is owed 9900 - 300, the weighment 50 is unpaid. Both sides: 52150.
        MockHttpServletResponse overview = staff.get("/api/v1/financial-overview");
        assertThat((String) data(overview, ".cashTotal")).isEqualTo("49300.00");
        assertThat((String) data(overview, ".stockValue")).isEqualTo("4000.00");
        assertThat((String) data(overview, ".clientReceivables")).isEqualTo("7500.00");
        assertThat((String) data(overview, ".farmerAdvances")).isEqualTo("1000.00");
        assertThat((String) data(overview, ".assets")).isEqualTo("61800.00");
        assertThat((String) data(overview, ".farmerPayables")).isEqualTo("9600.00");
        assertThat((String) data(overview, ".unpaidExpenses")).isEqualTo("50.00");
        assertThat((String) data(overview, ".liabilities")).isEqualTo("9650.00");
        assertThat((String) data(overview, ".openingNet")).isEqualTo("50000.00");
        assertThat((String) data(overview, ".ownerAdded")).isEqualTo("1000.00");
        assertThat((String) data(overview, ".ownerWithdrawn")).isEqualTo("500.00");
        assertThat((String) data(overview, ".profitToDate")).isEqualTo("1650.00");
        assertThat((String) data(overview, ".ownerSide")).isEqualTo("52150.00");
        assertThat((String) data(staff.get("/api/v1/financial-overview?asOf=" + plusDays(today, -1)), ".assets")).isEqualTo("0.00");
        assertThat(code(staff.get("/api/v1/financial-overview?asOf=" + plusDays(today, 1)))).isEqualTo("VALIDATION_FAILED");

        // The dashboard: each figure on its own
        MockHttpServletResponse dashboard = staff.get("/api/v1/dashboard");
        assertThat((Integer) data(dashboard, ".purchasesToday.count")).isEqualTo(1);
        assertThat((String) data(dashboard, ".purchasesToday.amount")).isEqualTo("9900.00");
        assertThat((String) data(dashboard, ".salesToday.amount")).isEqualTo("7500.00");
        assertThat((String) data(dashboard, ".farmerPayables")).isEqualTo("9600.00");
        assertThat((String) data(dashboard, ".farmerAdvances")).isEqualTo("1000.00");
        assertThat((String) data(dashboard, ".clientReceivables")).isEqualTo("7500.00");
        assertThat((String) data(dashboard, ".clientAdvances")).isEqualTo("0.00");
        assertThat((String) data(dashboard, ".stock[0].value")).isEqualTo("4000.00");
        assertThat(new java.math.BigDecimal((String) data(dashboard, ".stock[0].quantityKg"))).isEqualByComparingTo("200");
        assertThat((String) data(dashboard, ".totalMoney")).isEqualTo("49300.00");
        assertThat((Integer) data(dashboard, ".unpaidExpenseCount")).isEqualTo(1);
        assertThat((String) data(dashboard, ".unpaidExpenses")).isEqualTo("50.00");
        assertThat((Integer) data(dashboard, ".pendingDeductionCount")).isZero();
        assertThat((List<String>) data(dashboard, ".recent[*].kind"))
                .containsExactlyInAnyOrder("PURCHASE", "SALE", "FARMER_PAYMENT", "EXPENSE");
    }

    /** A sale of {@code kg} at 2000 a quintal, confirmed (the firm's rules have no sale charges). */
    private String confirmedSale(Browser browser, String date, String mandi, String client, String crop, String godown,
                                 String kg, String netReceivable) throws Exception {
        String id = data(browser.post("/api/v1/sales", """
                {"saleDate":"%s","clientId":"%s","cropId":"%s","godownId":"%s","mandiId":"%s","quantityKg":"%s",
                 "rate":"2000","rateUnit":"PER_QUINTAL"}""".formatted(date, client, crop, godown, mandi, kg)), ".id");
        MockHttpServletResponse confirmed = browser.post("/api/v1/sales/" + id + "/confirm", body("expectedNetReceivable", netReceivable));
        assertThat(confirmed.getStatus()).isEqualTo(200);
        return id;
    }

    /** A purchase of {@code bags} 50 kg bags at 2000 a quintal, confirmed (the firm's rules have no charges). */
    private String confirmedPurchase(Browser browser, String date, String mandi, String farmer, String crop, String godown,
                                     int bags, String netPayable) throws Exception {
        String id = data(browser.post("/api/v1/purchases", """
                {"purchaseDate":"%s","mandiId":"%s","farmerId":"%s","cropId":"%s","godownId":"%s","weightMode":"BAGS",
                 "bagCount":%d,"rate":"2000","rateUnit":"PER_QUINTAL","vehicleCount":1}"""
                .formatted(date, mandi, farmer, crop, godown, bags)), ".id");
        MockHttpServletResponse confirmed = browser.post("/api/v1/purchases/" + id + "/confirm", body("expectedNetPayable", netPayable));
        assertThat(confirmed.getStatus()).isEqualTo(200);
        return id;
    }

    /** Debits less credits on a system ledger account of the firm. */
    private java.math.BigDecimal balance(Long firmId, String systemKey) {
        java.math.BigDecimal b = jdbc.queryForObject("""
                SELECT coalesce(sum(l.debit) - sum(l.credit), 0) FROM journal_lines l
                JOIN ledger_accounts a ON a.id = l.ledger_account_id
                WHERE l.firm_id = ? AND a.system_key = ?""", java.math.BigDecimal.class, firmId, systemKey);
        return b;
    }

    /** One party line (Farmer payable or Client receivable) on its own entry: enough for the balance (a real posting has its other side too). */
    private void postToParty(Long firmId, Long payableAccountId, Long partyId, String date, String debit, String credit) {
        Long entryId = jdbc.queryForObject("""
                INSERT INTO journal_entries (firm_id, entry_date, financial_year, source_type, source_id)
                VALUES (?, ?::date, '2026-27', 'purchase', 1) RETURNING id""", Long.class, firmId, date);
        jdbc.update("""
                INSERT INTO journal_lines (firm_id, journal_entry_id, ledger_account_id, party_id, debit, credit)
                VALUES (?, ?, ?, ?, ?::numeric, ?::numeric)""", firmId, entryId, payableAccountId, partyId, debit, credit);
    }

    private int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    // ------------------------------------------------------------------ audit log

    @Test
    @SuppressWarnings("unchecked")
    void ownerReadsTheFirmsAuditLogWithNamesNotIds() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Audit Firm", "mobile", ownerMobile)), ".id");
        String godown = data(owner.post("/api/v1/godowns", body("name", "Back godown")), ".id");
        assertThat(putJson(owner, "/api/v1/godowns/" + godown, body("name", "Highway godown")).getStatus()).isEqualTo(200);
        String farmer = data(owner.post("/api/v1/farmers", body("name", "Gurpreet Singh")), ".id");

        MockHttpServletResponse log = owner.get("/api/v1/audit-log");
        assertThat(log.getStatus()).isEqualTo(200);
        // Newest first: the farmer, the rename, the new godown, then the firm being created
        assertThat((List<String>) data(log, ".items[*].entity")).containsSubsequence("party", "godown", "godown", "firm");
        assertThat((String) data(log, ".items[0].type")).isEqualTo("PARTY");
        assertThat((String) data(log, ".items[0].action")).isEqualTo("CREATE");
        assertThat((String) data(log, ".items[0].ref")).isEqualTo("Gurpreet Singh");
        assertThat((String) data(log, ".items[0].user")).isEqualTo("Ramesh Kumar");
        assertThat((String) data(log, ".items[0].link.page")).isEqualTo("farmer");
        assertThat((String) data(log, ".items[0].link.id")).isEqualTo(farmer);

        Map<String, Object> rename = JsonPath.<List<Map<String, Object>>>read(log.getContentAsString(),
                "$.data.items[?(@.entity == 'godown' && @.action == 'UPDATE')]").getFirst();
        assertThat(rename.get("ref")).isEqualTo("Highway godown");
        assertThat(rename.get("type")).isEqualTo("SETTINGS");
        assertThat((Map<String, Object>) rename.get("link")).containsEntry("page", "godowns");
        assertThat((List<Map<String, Object>>) rename.get("changes"))
                .contains(Map.of("field", "name", "before", "Back godown", "after", "Highway godown"));
        // No internal id leaves the backend
        assertThat((List<String>) data(log, ".items[*].changes[*].field")).noneMatch(f -> f.endsWith("Id") || f.equals("id"));

        // Filters: record type + action, the person, dates (business dates, India time)
        MockHttpServletResponse updates = owner.get("/api/v1/audit-log?type=SETTINGS&action=UPDATE");
        assertThat((List<String>) data(updates, ".items[*].action")).isNotEmpty().allMatch("UPDATE"::equals);
        assertThat((List<String>) data(updates, ".items[*].type")).allMatch("SETTINGS"::equals);
        int total = data(log, ".total");
        String me = data(log, ".members[0].id");
        assertThat((Integer) data(owner.get("/api/v1/audit-log?memberId=" + me), ".total")).isEqualTo(total);
        assertThat((Integer) data(owner.get("/api/v1/audit-log?memberId=" + UUID.randomUUID()), ".total")).isZero();
        java.time.LocalDate today = java.time.LocalDate.now(ZoneId.of("Asia/Kolkata"));
        assertThat((Integer) data(owner.get("/api/v1/audit-log?from=" + today.plusDays(2)), ".total")).isZero();
        assertThat((Integer) data(owner.get("/api/v1/audit-log?to=" + today.minusDays(2)), ".total")).isZero();
        assertThat((Integer) data(owner.get("/api/v1/audit-log?from=" + today.minusDays(1) + "&to=" + today.plusDays(1)), ".total"))
                .isEqualTo(total);
        // Paging keeps the order and the total
        MockHttpServletResponse second = owner.get("/api/v1/audit-log?page=2&size=1");
        assertThat((Integer) data(second, ".total")).isEqualTo(total);
        assertThat((String) data(second, ".items[0].entity")).isEqualTo(data(log, ".items[1].entity"));

        // Staff can't read it; another firm sees only its own
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        addStaff(firmIdOf(firmPublicId), staffMobile);
        assertThat(putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);
        MockHttpServletResponse refused = staff.get("/api/v1/audit-log");
        assertThat(refused.getStatus()).isEqualTo(403);
        assertThat(code(refused)).isEqualTo("PERMISSION_REQUIRED");

        String otherMobile = newMobile();
        Browser other = registered(otherMobile, "mandi@123");
        other.post("/api/v1/firms", body("name", "Other Firm", "mobile", otherMobile));
        MockHttpServletResponse theirs = other.get("/api/v1/audit-log");
        assertThat((List<String>) data(theirs, ".items[*].ref")).doesNotContain("Gurpreet Singh", "Highway godown");
    }

    // ------------------------------------------------------------------ permissions

    /** Reads any member of the firm may make: the entry screens need them. Amounts in them follow the ticks. */
    private static final java.util.Set<String> OPEN_TO_ANY_MEMBER = java.util.Set.of(
            "GET /crops", "GET /firm-settings", "GET /godowns", "GET /firm-mandis", "GET /firm-mandis/{id}/rules",
            "GET /money-accounts", "GET /opening-balances", "GET /lock", "GET /dashboard", "GET /expense-categories");

    /** Who may do what is the owner's alone: no tick opens these. */
    private static final String OWNER_ONLY_ENDPOINTS = """
            GET /firm-users
            POST /firm-users                  | {"name":"Ravi","mobile":"9876543210"}
            PUT /firm-users/{id}/role         | {"role":"OWNER"}
            PUT /firm-users/{id}/permissions  | {"permissions":[]}
            POST /firm-users/{id}/deactivate
            POST /firm-users/{id}/reactivate
            GET /firm-roles
            POST /firm-roles                  | {"name":"Helper","permissions":[]}
            PUT /firm-roles/{id}              | {"name":"Helper","permissions":[]}
            DELETE /firm-roles/{id}
            POST /firm-roles/{id}/apply       | {"memberIds":["{id}"]}""";

    /** Every other endpoint of a firm, the ticks that open it (any one is enough) and a body that passes the first checks. */
    private static final String TICKED_ENDPOINTS = """
            GET /farmers                      | farmer.view purchase.draft purchase.edit_others_drafts farmer_payment.record deduction.request report.party_ledger settings.opening_balances
            POST /farmers                     | farmer.edit | {"name":"Jagtar Singh"}
            GET /farmers/{id}                 | farmer.view
            PUT /farmers/{id}                 | farmer.edit | {"name":"Jagtar Singh"}
            POST /farmers/{id}/deactivate     | farmer.deactivate
            POST /farmers/{id}/reactivate     | farmer.deactivate
            GET /farmers/{id}/statement       | farmer.statement report.party_ledger
            GET /clients                      | client.view sale.draft sale.edit_others_drafts client_receipt.record report.party_ledger settings.opening_balances
            POST /clients                     | client.edit | {"name":"Bharat Rice Mill"}
            GET /clients/{id}                 | client.view
            PUT /clients/{id}                 | client.edit | {"name":"Bharat Rice Mill"}
            POST /clients/{id}/deactivate     | client.deactivate
            POST /clients/{id}/reactivate     | client.deactivate
            GET /clients/{id}/statement       | client.statement report.party_ledger
            GET /parties/same-mobile?mobile=9876543210 | farmer.edit client.edit
            GET /purchases                    | purchase.view report.purchase_register
            GET /purchases/settings-bundle    | purchase.calculator
            GET /purchases/settings?mandiId={id} | purchase.draft purchase.edit_others_drafts purchase.confirm purchase.calculator
            GET /purchases/same-parchi?mandiId={id}&number=17&date=2026-04-01 | purchase.draft purchase.edit_others_drafts purchase.confirm
            GET /purchases/{id}               | purchase.view
            POST /purchases                   | purchase.draft
            PUT /purchases/{id}               | purchase.draft purchase.edit_others_drafts
            DELETE /purchases/{id}            | purchase.draft purchase.edit_others_drafts
            POST /purchases/{id}/confirm      | purchase.confirm
            POST /purchases/{id}/cancel       | purchase.cancel
            POST /purchases/{id}/receipts     | stock_receipt.receive
            POST /purchases/{id}/receipts/{id}/cancel | stock_receipt.cancel
            PUT /purchases/{id}/details       | purchase.draft purchase.confirm
            POST /purchases/{id}/print        | purchase.print
            GET /sales                        | sale.view report.sales_register
            GET /sales/settings               | sale.draft sale.edit_others_drafts sale.confirm
            GET /sales/{id}                   | sale.view
            POST /sales                       | sale.draft
            PUT /sales/{id}                   | sale.draft sale.edit_others_drafts
            DELETE /sales/{id}                | sale.draft sale.edit_others_drafts
            POST /sales/{id}/confirm          | sale.confirm
            POST /sales/{id}/cancel           | sale.cancel
            PUT /sales/{id}/details           | sale.draft sale.confirm
            POST /sales/{id}/print            | sale.print
            GET /farmer-payments              | farmer_payment.view
            GET /farmer-payments/open-bills?farmerId={id} | farmer_payment.view farmer.view
            GET /farmer-payments/{id}         | farmer_payment.view
            POST /farmer-payments             | farmer_payment.record
            POST /farmer-payments/{id}/cancel | farmer_payment.cancel
            GET /client-receipts              | client_receipt.view
            GET /client-receipts/open-bills?clientId={id} | client_receipt.view client.view
            GET /client-receipts/{id}         | client_receipt.view
            POST /client-receipts             | client_receipt.record
            POST /client-receipts/{id}/cancel | client_receipt.cancel
            GET /farmer-deductions            | deduction.view
            GET /farmer-deductions/{id}       | deduction.view
            POST /farmer-deductions           | deduction.request
            POST /farmer-deductions/{id}/approve | deduction.approve
            POST /farmer-deductions/{id}/reject | deduction.approve
            POST /farmer-deductions/{id}/cancel | deduction.cancel
            GET /expenses                     | expense.view
            POST /expenses                    | expense.record
            POST /expenses/{id}/pay           | expense.pay
            POST /expenses/{id}/cancel        | expense.cancel
            POST /money-accounts              | money.add_account
            GET /money-accounts/{id}/book     | money.view
            GET /money-transfers/{id}         | money.view
            POST /money-transfers             | money.transfer
            POST /money-transfers/{id}/cancel | money.cancel_transfer
            GET /owner-money/{id}             | money.view
            POST /owner-money                 | money.owner_money
            POST /owner-money/{id}/cancel     | money.cancel_owner_money
            GET /stock                        | stock.view report.stock
            GET /stock/movements              | stock.view report.stock
            POST /stock/transfers             | stock.transfer
            POST /stock/transfers/{id}/cancel | stock.cancel_transfer
            POST /stock/adjustments           | stock.adjust
            POST /stock/adjustments/{id}/cancel | stock.cancel_adjustment
            POST /stock/bag-corrections       | stock.adjust
            POST /stock/bag-corrections/{id}/cancel | stock.cancel_adjustment
            GET /reports/profit?from=2026-04-01&to=2026-04-30 | report.profit
            GET /reports/sale-margins?from=2026-04-01&to=2026-04-30 | report.profit
            GET /reports/charges?side=PURCHASE&from=2026-04-01&to=2026-04-30 | report.profit
            GET /reports/expenses-by-category?from=2026-04-01&to=2026-04-30 | report.profit
            GET /financial-overview           | report.financial_overview
            PUT /firm-settings/profile        | settings.firm | {"name":"Ticks","mobile":"9876543210"}
            PUT /firm-settings/preferences    | settings.firm | {"stockReceiptMode":"ON_CONFIRM","defaultBillLanguage":"EN","defaultGodownId":"{id}","defaultMandiId":"{id}"}
            POST /firm-mandis                 | settings.mandis | {"mandiId":"{id}"}
            PUT /firm-mandis/{id}/default     | settings.mandis
            PUT /firm-mandis/{id}/options     | settings.mandis | {"amountWeightBasis":"GROSS_WEIGHT","partBagMode":"FROM_KG","partBagMinKg":"10"}
            POST /firm-mandis/{id}/charges    | settings.mandis | {"appliesTo":"PURCHASE","nameEn":"Fee","basis":"FIXED","rate":"1","treatment":"DEDUCT_FROM_FARMER","effectiveFrom":"2026-04-01"}
            PUT /firm-mandis/{id}/charges/{id} | settings.mandis | {"nameEn":"Fee","basis":"FIXED","rate":"1","treatment":"DEDUCT_FROM_FARMER","effectiveFrom":"2026-04-01"}
            POST /firm-mandis/{id}/charges/{id}/end | settings.mandis | {"from":"2026-04-01"}
            POST /firm-mandis/{id}/weight-rules | settings.mandis | {"basis":"PER_BAG_KG","value":"1","effectiveFrom":"2026-04-01"}
            PUT /firm-mandis/{id}/weight-rules/{id} | settings.mandis | {"basis":"PER_BAG_KG","value":"1","effectiveFrom":"2026-04-01"}
            POST /firm-mandis/{id}/weight-rules/{id}/end | settings.mandis | {"from":"2026-04-01"}
            POST /firm-mandis/{id}/rounding-rules | settings.mandis | {"target":"NET_PAYABLE","precision":"1","mode":"HALF_UP","effectiveFrom":"2026-04-01"}
            PUT /firm-mandis/{id}/rounding-rules/{id} | settings.mandis | {"precision":"1","mode":"HALF_UP","effectiveFrom":"2026-04-01"}
            POST /firm-mandis/{id}/rounding-rules/{id}/end | settings.mandis | {"from":"2026-04-01"}
            PUT /firm-mandis/{id}/bag-weights/{id} | settings.mandis | {"bagWeightKg":"50","effectiveFrom":"2026-04-01"}
            GET /firm-mandis/{id}/standard-update | settings.mandis
            POST /firm-mandis/{id}/standard-update | settings.mandis | {"effectiveFrom":"2026-04-01"}
            POST /crops                       | settings.crops | {"nameEn":"Ticked crop"}
            PUT /crops/{id}                   | settings.crops | {"nameEn":"Ticked crop"}
            PUT /crops/{id}/bag-weight        | settings.crops | {"bagWeightKg":"50"}
            POST /crops/{id}/deactivate       | settings.crops
            POST /crops/{id}/reactivate       | settings.crops
            POST /godowns                     | settings.godowns | {"name":"Ticked godown"}
            PUT /godowns/{id}                 | settings.godowns | {"name":"Ticked godown"}
            PUT /godowns/{id}/default         | settings.godowns
            POST /godowns/{id}/deactivate     | settings.godowns
            POST /godowns/{id}/reactivate     | settings.godowns
            POST /opening-balances            | settings.opening_balances | {"type":"MONEY_ACCOUNT","amount":"1"}
            POST /opening-balances/{id}/cancel | settings.opening_balances
            PUT /lock                         | settings.lock
            POST /lock/close-year             | settings.lock | {"financialYear":"2020-21"}
            GET /audit-log                    | settings.audit_log
            GET /activity                     | settings.audit_log
            POST /exports                     | report.export""";

    @Autowired
    @org.springframework.beans.factory.annotation.Qualifier("requestMappingHandlerMapping")
    org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping mappings;

    /** A new endpoint must be put in one of the lists above, so nobody can add one and forget who may use it. */
    @Test
    void everyFirmEndpointIsInThePermissionLists() {
        java.util.Set<String> served = new java.util.TreeSet<>();
        mappings.getHandlerMethods().keySet().forEach(m -> m.getPatternValues().stream()
                .filter(p -> p.startsWith("/api/v1/"))
                // Signing in, the person's own account, the administrators' side and the public lists have no firm ticks
                .filter(p -> !p.matches("/api/v1/(auth|me|admin|system|mandis|firms)(/.*)?"))
                .forEach(p -> m.getMethodsCondition().getMethods().forEach(method ->
                        served.add(method + " " + p.substring("/api/v1".length()).replaceAll("\\{\\w+}", "{id}")))));
        java.util.Set<String> listed = new java.util.TreeSet<>(OPEN_TO_ANY_MEMBER);
        for (String line : (OWNER_ONLY_ENDPOINTS + "\n" + TICKED_ENDPOINTS).split("\n")) {
            listed.add(line.split("\\|")[0].trim().replaceAll("\\?.*", ""));
        }
        assertThat(served).isEqualTo(listed);
    }

    /**
     * Each endpoint is refused with every tick but its own, and gets past the check with only one of its own.
     * The owner, who has no ticks stored, is never refused.
     */
    @Test
    void eachEndpointNeedsItsOwnTick() throws Exception {
        TickedFirm f = tickedFirm("Ticks");
        for (String line : TICKED_ENDPOINTS.split("\n")) {
            String[] parts = line.split("\\|");
            String call = parts[0].trim();
            String json = parts.length > 2 ? parts[2].trim() : "{}";
            java.util.Set<Permission> anyOf = java.util.EnumSet.noneOf(Permission.class);
            for (String key : parts[1].trim().split(" ")) {
                anyOf.add(Permission.fromKey(key).orElseThrow());
            }

            setTicks(f.id, f.staffMobile, java.util.EnumSet.complementOf(java.util.EnumSet.copyOf(anyOf)));
            MockHttpServletResponse refused = send(f.staff, call, json);
            assertThat(refused.getStatus()).as("without the tick: " + call).isEqualTo(403);
            assertThat(code(refused)).as("without the tick: " + call).isEqualTo("PERMISSION_REQUIRED");

            for (Permission one : anyOf) {
                setTicks(f.id, f.staffMobile, List.of(one));
                passed(send(f.staff, call, json), call, "with only " + one.key());
            }
            passed(send(f.owner, call, json), call, "as the owner");
        }
    }

    @Test
    void someEndpointsNeedNoTickAndSomeAreTheOwnersOnly() throws Exception {
        TickedFirm f = tickedFirm("No Ticks");
        setTicks(f.id, f.staffMobile, List.of());
        for (String call : OPEN_TO_ANY_MEMBER) {
            passed(send(f.staff, call, "{}"), call, "with no ticks");
        }
        setTicks(f.id, f.staffMobile, List.of(Permission.values()));
        for (String line : OWNER_ONLY_ENDPOINTS.split("\n")) {
            String[] parts = line.split("\\|");
            String json = parts.length > 1 ? parts[1].trim() : "{}";
            MockHttpServletResponse refused = send(f.staff, parts[0].trim(), json);
            assertThat(refused.getStatus()).as("with every tick: " + line).isEqualTo(403);
            assertThat(code(refused)).as("with every tick: " + line).isEqualTo("OWNER_ONLY");
            passed(send(f.owner, parts[0].trim(), json), line, "as the owner");
        }
    }

    /** Past the permission check: a list opens, anything else may still be refused for what was sent. */
    private static void passed(MockHttpServletResponse response, String call, String who) throws Exception {
        if (call.startsWith("GET ") && !call.contains("{id}")) {
            assertThat(response.getStatus()).as(who + ": " + call).isEqualTo(200);
        } else {
            assertThat(response.getStatus()).as(who + ": " + call).isNotEqualTo(403).isLessThan(500);
        }
    }

    /** Sends "METHOD /path" with an unknown id for every {id}. */
    private MockHttpServletResponse send(Browser who, String call, String json) throws Exception {
        String[] parts = call.replace("{id}", UUID.randomUUID().toString()).split(" ", 2);
        String content = json.replace("{id}", UUID.randomUUID().toString());
        String path = "/api/v1" + parts[1];
        return switch (parts[0]) {
            case "GET" -> who.get(path);
            case "POST" -> who.post(path, content);
            case "PUT" -> putJson(who, path, content);
            default -> who.send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(path));
        };
    }

    /** A firm with its owner and one staff member, both signed in to it. */
    private final class TickedFirm {
        String publicId;
        Long id;
        Browser owner;
        Browser staff;
        String staffMobile;
        String today;
        String mandi;
        String crop;
        String godown;
        String cash;
        final java.util.Set<Permission> done = java.util.EnumSet.noneOf(Permission.class);

        /** The firm's rules: 100 taken from the farmer on a purchase and from the invoice on a sale, nothing else. */
        void simpleRules() throws Exception {
            today = data(owner.get("/api/v1/firm-settings"), ".goLiveDate");
            mandi = defaultMandi(owner);
            crop = data(owner.get("/api/v1/crops"), ".crops[0].id");
            godown = data(owner.get("/api/v1/godowns"), ".godowns[0].id");
            cash = data(owner.get("/api/v1/money-accounts"), ".accounts[0].id");
            for (String table : List.of("charge_rules", "weight_deduction_rules", "rounding_rules", "mandi_crop_defaults")) {
                jdbc.update("UPDATE " + table + " SET is_active = false WHERE firm_id = ?", id);
            }
            jdbc.update("""
                    INSERT INTO charge_rules (firm_id, firm_mandi_id, applies_to, name_en, basis, rate, treatment, auto_apply, sort_order, effective_from)
                    SELECT firm_id, id, side, 'Dharmada', 'fixed', 100, treatment, true, 1, ?::date
                    FROM firm_mandis, (VALUES ('purchase', 'deduct_from_farmer'), ('sale', 'deduct_from_invoice')) r(side, treatment)
                    WHERE firm_id = ? AND is_default""", today, id);
        }

        /** 10 bags of 50 kg at 2000 a quintal: 10000, less the 100. */
        String purchaseJson(String farmer, String lines) {
            return """
                    {"purchaseDate":"%s","mandiId":"%s","farmerId":"%s","cropId":"%s","godownId":"%s","weightMode":"BAGS",
                     "bagCount":10,"bagWeightKg":"50","rate":"2000","rateUnit":"PER_QUINTAL","vehicleCount":1,"lines":%s}"""
                    .formatted(today, mandi, farmer, crop, godown, lines);
        }

        /** 100 kg at 2500 a quintal: 2500, less the 100. */
        String saleJson(String client, String lines) {
            return """
                    {"saleDate":"%s","clientId":"%s","cropId":"%s","godownId":"%s","mandiId":"%s","quantityKg":"100",
                     "rate":"2500","rateUnit":"PER_QUINTAL","lines":%s}""".formatted(today, client, crop, godown, mandi, lines);
        }

        /**
         * The staff member does a job: refused with every tick but {@code tick} (and {@code instead}, which opens it
         * too), then done with only the tick and the "see" it comes with.
         */
        MockHttpServletResponse does(Permission tick, Job job, Permission... instead) throws Exception {
            java.util.Set<Permission> others = java.util.EnumSet.allOf(Permission.class);
            others.remove(tick);
            others.removeAll(List.of(instead));
            setTicks(id, staffMobile, others);
            MockHttpServletResponse refused = job.by(staff);
            assertThat(refused.getStatus()).as("without " + tick.key()).isEqualTo(403);
            assertThat(code(refused)).as("without " + tick.key()).isEqualTo("PERMISSION_REQUIRED");

            setTicks(id, staffMobile, tick.requires() == null ? List.of(tick) : List.of(tick, tick.requires()));
            MockHttpServletResponse response = job.by(staff);
            assertThat(response.getStatus()).as("with only " + tick.key() + ": " + response.getContentAsString()).isBetween(200, 299);
            done.add(tick);
            return response;
        }

        MockHttpServletResponse posts(Permission tick, String path, String json) throws Exception {
            return does(tick, who -> who.post("/api/v1" + path, json));
        }

        MockHttpServletResponse puts(Permission tick, String path, String json) throws Exception {
            return does(tick, who -> putJson(who, "/api/v1" + path, json));
        }

        MockHttpServletResponse reads(Permission tick, String path, Permission... instead) throws Exception {
            return does(tick, who -> who.get("/api/v1" + path), instead);
        }
    }

    private interface Job {
        MockHttpServletResponse by(Browser who) throws Exception;
    }

    private TickedFirm tickedFirm(String name) throws Exception {
        TickedFirm f = new TickedFirm();
        String ownerMobile = newMobile();
        f.owner = registered(ownerMobile, "mandi@123");
        f.publicId = data(f.owner.post("/api/v1/firms", body("name", name, "mobile", ownerMobile)), ".id");
        f.id = firmIdOf(f.publicId);
        f.staffMobile = newMobile();
        f.staff = registered(f.staffMobile, "mandi@123");
        addStaff(f.id, f.staffMobile);
        putJson(f.staff, "/api/v1/me/active-firm", body("firmId", f.publicId));
        return f;
    }

    /** Every job in the list, really done by someone with only its tick: nothing else is secretly needed. */
    @Test
    void eachTickAloneIsEnoughToDoItsJob() throws Exception {
        TickedFirm f = tickedFirm("One Tick Each");
        f.simpleRules();
        String today = f.today;
        String why = body("reason", "Entered twice");

        // Farmers and clients
        String farmer = data(f.posts(Permission.FARMER_EDIT, "/farmers", body("name", "Jagtar Singh")), ".id");
        f.reads(Permission.FARMER_VIEW, "/farmers/" + farmer);
        f.reads(Permission.FARMER_STATEMENT, "/farmers/" + farmer + "/statement", Permission.REPORT_PARTY_LEDGER);
        f.reads(Permission.REPORT_PARTY_LEDGER, "/farmers/" + farmer + "/statement", Permission.FARMER_STATEMENT);
        String oldFarmer = data(f.owner.post("/api/v1/farmers", body("name", "Gurmeet Kaur")), ".id");
        f.posts(Permission.FARMER_DEACTIVATE, "/farmers/" + oldFarmer + "/deactivate", "{}");
        String client = data(f.posts(Permission.CLIENT_EDIT, "/clients", body("name", "Bharat Rice Mill")), ".id");
        f.reads(Permission.CLIENT_VIEW, "/clients/" + client);
        f.reads(Permission.CLIENT_STATEMENT, "/clients/" + client + "/statement", Permission.REPORT_PARTY_LEDGER);
        String oldClient = data(f.owner.post("/api/v1/clients", body("name", "Closed Mill")), ".id");
        f.posts(Permission.CLIENT_DEACTIVATE, "/clients/" + oldClient + "/deactivate", "{}");

        // Settings
        String back = data(f.posts(Permission.SETTINGS_GODOWNS, "/godowns", body("name", "Back godown")), ".id");
        f.posts(Permission.SETTINGS_CROPS, "/crops", body("nameEn", "Local barley"));
        f.puts(Permission.SETTINGS_FIRM, "/firm-settings/preferences", body("stockReceiptMode", "ON_CONFIRM",
                "defaultBillLanguage", "HI", "defaultGodownId", f.godown, "defaultMandiId", f.mandi));
        f.puts(Permission.SETTINGS_MANDIS, "/firm-mandis/" + f.mandi + "/options", body("amountWeightBasis", "GROSS_WEIGHT",
                "partBagMode", "FROM_KG", "partBagMinKg", "12"));
        String bank = data(f.posts(Permission.MONEY_ADD_ACCOUNT, "/money-accounts", body("name", "SBI", "type", "BANK")), ".id");
        f.posts(Permission.SETTINGS_OPENING_BALANCES, "/opening-balances",
                body("type", "MONEY_ACCOUNT", "moneyAccountId", f.cash, "amount", "50000"));

        // Purchases: one stays, one is cancelled, one is received later
        f.reads(Permission.PURCHASE_CALCULATOR, "/purchases/settings-bundle");
        String purchase = data(f.posts(Permission.PURCHASE_DRAFT, "/purchases", f.purchaseJson(farmer, "[]")), ".id");
        f.reads(Permission.PURCHASE_VIEW, "/purchases/" + purchase);
        f.posts(Permission.PURCHASE_CONFIRM, "/purchases/" + purchase + "/confirm", body("expectedNetPayable", "9900"));
        f.posts(Permission.PURCHASE_PRINT, "/purchases/" + purchase + "/print", body("language", "HI", "format", "A4"));
        String wrong = data(f.owner.post("/api/v1/purchases", f.purchaseJson(farmer, "[]")), ".id");
        assertThat(f.owner.post("/api/v1/purchases/" + wrong + "/confirm", body("expectedNetPayable", "9900")).getStatus()).isEqualTo(200);
        f.posts(Permission.PURCHASE_CANCEL, "/purchases/" + wrong + "/cancel", why);
        jdbc.update("UPDATE firms SET stock_receipt_mode = 'on_receipt' WHERE id = ?", f.id);
        String later = data(f.owner.post("/api/v1/purchases", f.purchaseJson(farmer, "[]")), ".id");
        assertThat(f.owner.post("/api/v1/purchases/" + later + "/confirm", body("expectedNetPayable", "9900")).getStatus()).isEqualTo(200);
        f.posts(Permission.STOCK_RECEIPT_RECEIVE, "/purchases/" + later + "/receipts",
                body("receiptDate", today, "godownId", f.godown, "quantityKg", "200"));
        String receipt = data(f.owner.get("/api/v1/purchases/" + later), ".receipts[0].id");
        f.posts(Permission.STOCK_RECEIPT_CANCEL, "/purchases/" + later + "/receipts/" + receipt + "/cancel", why);

        // Sales
        String sale = data(f.posts(Permission.SALE_DRAFT, "/sales", f.saleJson(client, "[]")), ".id");
        f.reads(Permission.SALE_VIEW, "/sales/" + sale);
        f.posts(Permission.SALE_CONFIRM, "/sales/" + sale + "/confirm", body("expectedNetReceivable", "2400"));
        f.posts(Permission.SALE_PRINT, "/sales/" + sale + "/print", body("language", "EN", "format", "A4"));
        String wrongSale = data(f.owner.post("/api/v1/sales", f.saleJson(client, "[]")), ".id");
        assertThat(f.owner.post("/api/v1/sales/" + wrongSale + "/confirm", body("expectedNetReceivable", "2400")).getStatus()).isEqualTo(200);
        f.posts(Permission.SALE_CANCEL, "/sales/" + wrongSale + "/cancel", why);

        // Money with farmers and clients
        String payment = data(f.posts(Permission.FARMER_PAYMENT_RECORD, "/farmer-payments", body("farmerId", farmer,
                "paymentDate", today, "amount", "1000", "moneyAccountId", f.cash, "mode", "CASH")), ".id");
        f.reads(Permission.FARMER_PAYMENT_VIEW, "/farmer-payments/" + payment);
        f.posts(Permission.FARMER_PAYMENT_CANCEL, "/farmer-payments/" + payment + "/cancel", why);
        String received = data(f.posts(Permission.CLIENT_RECEIPT_RECORD, "/client-receipts", body("clientId", client,
                "receiptDate", today, "amount", "500", "moneyAccountId", f.cash, "mode", "CASH")), ".id");
        f.reads(Permission.CLIENT_RECEIPT_VIEW, "/client-receipts/" + received);
        f.posts(Permission.CLIENT_RECEIPT_CANCEL, "/client-receipts/" + received + "/cancel", why);
        String deduction = data(f.posts(Permission.DEDUCTION_REQUEST, "/farmer-deductions", body("farmerId", farmer,
                "requestDate", today, "amount", "50", "reason", "Wet paddy", "purchaseId", purchase)), ".id");
        f.reads(Permission.DEDUCTION_VIEW, "/farmer-deductions/" + deduction);
        f.posts(Permission.DEDUCTION_APPROVE, "/farmer-deductions/" + deduction + "/approve", body("effectiveDate", today));
        f.posts(Permission.DEDUCTION_CANCEL, "/farmer-deductions/" + deduction + "/cancel", why);

        // Expenses, cash and bank
        String category = data(f.owner.get("/api/v1/expense-categories"), ".categories[0].id");
        String expense = data(f.posts(Permission.EXPENSE_RECORD, "/expenses", """
                {"expenseDate":"%s","categoryId":"%s","amount":"200","payeeName":"Hamal","paidNow":false}""".formatted(today, category)), ".id");
        f.reads(Permission.EXPENSE_VIEW, "/expenses");
        f.posts(Permission.EXPENSE_PAY, "/expenses/" + expense + "/pay", body("paymentDate", today, "moneyAccountId", f.cash, "mode", "CASH"));
        f.posts(Permission.EXPENSE_CANCEL, "/expenses/" + expense + "/cancel", why);
        f.reads(Permission.MONEY_VIEW, "/money-accounts/" + f.cash + "/book");
        String put = data(f.posts(Permission.MONEY_OWNER_MONEY, "/owner-money", body("kind", "OWNER_CAPITAL_IN", "entryDate", today,
                "amount", "5000", "moneyAccountId", f.cash, "mode", "CASH")), ".id");
        f.posts(Permission.MONEY_CANCEL_OWNER_MONEY, "/owner-money/" + put + "/cancel", why);
        String moved = data(f.posts(Permission.MONEY_TRANSFER, "/money-transfers", body("transferDate", today, "fromAccountId", f.cash,
                "toAccountId", bank, "amount", "1000", "mode", "CASH")), ".id");
        f.posts(Permission.MONEY_CANCEL_TRANSFER, "/money-transfers/" + moved + "/cancel", why);

        // Stock
        f.reads(Permission.STOCK_VIEW, "/stock", Permission.REPORT_STOCK);
        String shifted = data(f.posts(Permission.STOCK_TRANSFER, "/stock/transfers", body("transferDate", today, "cropId", f.crop,
                "fromGodownId", f.godown, "toGodownId", back, "quantityKg", "50")), ".id");
        f.posts(Permission.STOCK_CANCEL_TRANSFER, "/stock/transfers/" + shifted + "/cancel", why);
        String loss = data(f.posts(Permission.STOCK_ADJUST, "/stock/adjustments", body("adjustmentDate", today, "godownId", f.godown,
                "cropId", f.crop, "quantityKg", "-5", "reason", "DAMAGE", "notes", "Rain")), ".id");
        f.posts(Permission.STOCK_CANCEL_ADJUSTMENT, "/stock/adjustments/" + loss + "/cancel", why);
        int bags = data(f.owner.get("/api/v1/stock?godownId=" + f.godown + "&cropId=" + f.crop), ".holdings[0].bagCount");
        String recount = data(f.posts(Permission.STOCK_ADJUST, "/stock/bag-corrections", """
                {"godownId":"%s","cropId":"%s","countedBags":%d,"expectedBags":%d,"reason":"MERGED"}"""
                .formatted(f.godown, f.crop, bags + 1, bags)), ".id");
        f.posts(Permission.STOCK_CANCEL_ADJUSTMENT, "/stock/bag-corrections/" + recount + "/cancel", why);

        // Reports, the audit log, and the lock date last: it closes the days above
        f.reads(Permission.REPORT_PURCHASE_REGISTER, "/purchases", Permission.PURCHASE_VIEW);
        f.reads(Permission.REPORT_SALES_REGISTER, "/sales", Permission.SALE_VIEW);
        f.reads(Permission.REPORT_STOCK, "/stock/movements", Permission.STOCK_VIEW);
        f.reads(Permission.REPORT_PROFIT, "/reports/profit");
        f.reads(Permission.REPORT_FINANCIAL_OVERVIEW, "/financial-overview");
        f.reads(Permission.SETTINGS_AUDIT_LOG, "/audit-log");
        f.posts(Permission.REPORT_EXPORT, "/exports", "{\"report\":\"PROFIT\",\"format\":\"XLSX\",\"rows\":9}");
        f.puts(Permission.SETTINGS_LOCK, "/lock", body("lockDate", today, "reason", "Month checked"));

        // The rest change what another job may do (the next tests)
        assertThat(java.util.EnumSet.complementOf(java.util.EnumSet.copyOf(f.done))).containsExactlyInAnyOrder(
                Permission.PURCHASE_OVERRIDE_CHARGE, Permission.PURCHASE_EDIT_OTHERS_DRAFTS, Permission.SALE_OVERRIDE_CHARGE,
                Permission.SALE_EDIT_OTHERS_DRAFTS, Permission.REPORT_DASHBOARD_MONEY);
    }

    @Test
    void changingACalculatedChargeNeedsItsTick() throws Exception {
        TickedFirm f = tickedFirm("Overrides");
        f.simpleRules();
        String farmer = data(f.owner.post("/api/v1/farmers", body("name", "Jagtar Singh")), ".id");
        String client = data(f.owner.post("/api/v1/clients", body("name", "Bharat Rice Mill")), ".id");
        checkOverrides(f, "/api/v1/purchases", lines -> f.purchaseJson(farmer, lines), Permission.PURCHASE_DRAFT, Permission.PURCHASE_OVERRIDE_CHARGE);
        checkOverrides(f, "/api/v1/sales", lines -> f.saleJson(client, lines), Permission.SALE_DRAFT, Permission.SALE_OVERRIDE_CHARGE);
    }

    private void checkOverrides(TickedFirm f, String path, java.util.function.UnaryOperator<String> withLines, Permission draft,
                                Permission override) throws Exception {
        java.util.Set<Permission> without = java.util.EnumSet.complementOf(java.util.EnumSet.of(override));
        setTicks(f.id, f.staffMobile, without);
        MockHttpServletResponse saved = f.staff.post(path, withLines.apply("[]"));
        assertThat(saved.getStatus()).as(path + saved.getContentAsString()).isEqualTo(201);
        String bill = path + "/" + data(saved, ".id");
        String key = data(saved, ".lines[0].key");
        String line = "[{\"ruleId\":\"" + key + "\",\"removed\":%s,\"overrideAmount\":%s,\"overrideReason\":\"Agreed\"}]";
        String changed = withLines.apply(line.formatted("false", "\"80\""));
        String removed = withLines.apply(line.formatted("true", "null"));

        // Changing or removing the charge: refused on a new bill and on a saved one, and nothing is changed
        for (String json : List.of(changed, removed)) {
            assertThat(code(f.staff.post(path, json))).as(path).isEqualTo("PERMISSION_REQUIRED");
            assertThat(code(putJson(f.staff, bill, json))).as(path).isEqualTo("PERMISSION_REQUIRED");
        }
        assertThat((String) data(f.staff.get(bill), ".lines[0].finalAmount")).isEqualTo("100.00");

        // With the tick it is saved; without it the saved change may stay, not become another, and go back
        setTicks(f.id, f.staffMobile, List.of(draft, draft.requires(), override));
        MockHttpServletResponse done = putJson(f.staff, bill, changed);
        assertThat(done.getStatus()).as(path + done.getContentAsString()).isEqualTo(200);
        assertThat((String) data(done, ".lines[0].finalAmount")).isEqualTo("80.00");
        setTicks(f.id, f.staffMobile, without);
        assertThat(putJson(f.staff, bill, changed).getStatus()).as(path).isEqualTo(200);
        assertThat(code(putJson(f.staff, bill, withLines.apply(line.formatted("false", "\"70\""))))).as(path).isEqualTo("PERMISSION_REQUIRED");
        MockHttpServletResponse undone = putJson(f.staff, bill, withLines.apply("[]"));
        assertThat((String) data(undone, ".lines[0].finalAmount")).isEqualTo("100.00");
    }

    @Test
    void otherPeoplesDraftsNeedTheirTick() throws Exception {
        TickedFirm f = tickedFirm("Others' Drafts");
        f.simpleRules();
        String farmer = data(f.owner.post("/api/v1/farmers", body("name", "Jagtar Singh")), ".id");
        String client = data(f.owner.post("/api/v1/clients", body("name", "Bharat Rice Mill")), ".id");
        checkOthersDrafts(f, "/api/v1/purchases", f.purchaseJson(farmer, "[]"), "expectedNetPayable", Permission.PURCHASE_EDIT_OTHERS_DRAFTS);
        checkOthersDrafts(f, "/api/v1/sales", f.saleJson(client, "[]"), "expectedNetReceivable", Permission.SALE_EDIT_OTHERS_DRAFTS);
    }

    private void checkOthersDrafts(TickedFirm f, String path, String json, String expected, Permission others) throws Exception {
        String bill = path + "/" + data(f.owner.post(path, json), ".id");
        setTicks(f.id, f.staffMobile, java.util.EnumSet.complementOf(java.util.EnumSet.of(others)));
        MockHttpServletRequestBuilder delete = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(bill);
        assertThat(f.staff.get(bill).getStatus()).isEqualTo(200);
        assertThat(code(putJson(f.staff, bill, json))).as(path).isEqualTo("DRAFT_NOT_YOURS");
        assertThat(code(f.staff.post(bill + "/confirm", body(expected, "1")))).as(path).isEqualTo("DRAFT_NOT_YOURS");
        assertThat(code(f.staff.send(delete))).as(path).isEqualTo("DRAFT_NOT_YOURS");

        setTicks(f.id, f.staffMobile, List.of(others, others.requires()));
        assertThat(putJson(f.staff, bill, json).getStatus()).as(path).isEqualTo(200);
        assertThat(f.staff.send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(bill)).getStatus())
                .as(path).isEqualTo(204);
        assertThat(code(f.staff.post(path, json))).as(path).isEqualTo("PERMISSION_REQUIRED");
    }

    /** Correcting the bag count changes bags only: never the weight, value, average cost or books. */
    @Test
    void theBagCountIsCorrectedWithoutTouchingWeightOrMoney() throws Exception {
        TickedFirm f = tickedFirm("Bags");
        f.simpleRules();
        String farmer = data(f.owner.post("/api/v1/farmers", body("name", "Karnail Singh")), ".id");
        String purchase = data(f.owner.post("/api/v1/purchases", f.purchaseJson(farmer, "[]")), ".id");
        assertThat(f.owner.post("/api/v1/purchases/" + purchase + "/confirm", body("expectedNetPayable", "9900")).getStatus()).isEqualTo(200);
        String stock = "/api/v1/stock?godownId=" + f.godown + "&cropId=" + f.crop;
        MockHttpServletResponse start = f.owner.get(stock);
        int bags = data(start, ".holdings[0].bagCount");
        String kg = data(start, ".holdings[0].quantityKg");
        String value = data(start, ".holdings[0].value");
        String cost = data(start, ".holdings[0].avgCostPerKg");
        int entries = count("SELECT count(*) FROM journal_entries WHERE firm_id = ?", f.id);
        String url = "/api/v1/stock/bag-corrections";
        String json = "{\"godownId\":\"%s\",\"cropId\":\"%s\",\"countedBags\":%s,\"expectedBags\":%s,\"reason\":\"%s\"}";

        // Refused: no tick, nothing typed, below zero, no change, an old count, another crop, another firm's godown
        assertThat(code(f.staff.post(url, json.formatted(f.godown, f.crop, bags + 1, bags, "MERGED")))).isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(f.owner.post(url, "{}"))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(f.owner.post(url, json.formatted(f.godown, f.crop, -1, bags, "TORN")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(f.owner.post(url, json.formatted(f.godown, f.crop, bags, bags, "MERGED")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(f.owner.post(url, json.formatted(f.godown, f.crop, bags + 1, bags - 1, "MERGED")))).isEqualTo("BAG_COUNT_CHANGED");
        String empty = data(f.owner.post("/api/v1/godowns", body("name", "Empty godown")), ".id");
        assertThat(code(f.owner.post(url, json.formatted(empty, f.crop, 5, 0, "MERGED")))).isEqualTo("BAG_CORRECTION_NO_STOCK");
        TickedFirm other = tickedFirm("Bags Two");
        other.simpleRules();
        assertThat(code(f.owner.post(url, json.formatted(other.godown, f.crop, bags + 1, bags, "MERGED")))).isEqualTo("GODOWN_NOT_FOUND");

        // Merged into one more full bag; a double tap corrects once
        String merge = json.formatted(f.godown, f.crop, bags + 1, bags, "MERGED");
        MockHttpServletResponse merged = f.owner.post(url, merge, "bags-tap-1");
        assertThat(merged.getStatus()).isEqualTo(201);
        assertThat(f.owner.post(url, merge, "bags-tap-1").getHeader("Idempotent-Replayed")).isEqualTo("true");
        String mergedId = data(merged, ".id");
        assertThat((String) data(merged, ".correctionDate")).isEqualTo(f.today);
        assertThat((Integer) data(merged, ".oldCount")).isEqualTo(bags);
        assertThat((Integer) data(merged, ".newCount")).isEqualTo(bags + 1);
        assertBags(f.owner.get(stock), bags + 1, kg, value, cost);

        // Torn: down to none while the grain is still there, then cancelled after a later movement
        MockHttpServletResponse torn = f.owner.post(url, json.formatted(f.godown, f.crop, 0, bags + 1, "TORN"));
        assertThat(torn.getStatus()).isEqualTo(201);
        assertBags(f.owner.get(stock), 0, kg, value, cost);
        // The bag the first correction added is gone, so it cannot be taken back now
        assertThat(code(f.owner.post(url + "/" + mergedId + "/cancel", body("reason", "Wrong")))).isEqualTo("BAG_COUNT_BELOW_ZERO");
        String tornId = data(torn, ".id");
        assertThat(code(f.staff.post(url + "/" + tornId + "/cancel", body("reason", "Wrong")))).isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(f.owner.post(url + "/" + tornId + "/cancel", body("reason", " ")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(f.owner.post(url + "/" + UUID.randomUUID() + "/cancel", body("reason", "x")))).isEqualTo("BAG_CORRECTION_NOT_FOUND");
        assertThat((String) data(f.owner.post(url + "/" + tornId + "/cancel", body("reason", "Wrong godown")), ".status")).isEqualTo("CANCELLED");
        assertThat(code(f.owner.post(url + "/" + tornId + "/cancel", body("reason", "Again")))).isEqualTo("BAG_CORRECTION_CANCELLED");
        assertBags(f.owner.get(stock), bags + 1, kg, value, cost);

        // Cancelling takes back the difference, not the old count: a transfer of 1 bag since then still counts
        f.owner.post("/api/v1/stock/transfers", """
                {"transferDate":"%s","cropId":"%s","fromGodownId":"%s","toGodownId":"%s","quantityKg":"10","bagCount":1}"""
                .formatted(f.today, f.crop, f.godown, empty));
        assertThat(f.owner.post(url + "/" + mergedId + "/cancel", body("reason", "Counted again")).getStatus()).isEqualTo(200);
        assertThat((Integer) data(f.owner.get(stock), ".holdings[0].bagCount")).isEqualTo(bags - 1);

        // The register: bags with no weight or value, the reason, and what can still be cancelled
        MockHttpServletResponse register = f.owner.get("/api/v1/stock/movements?type=BAG_CORRECTION");
        assertThat((List<Integer>) data(register, ".items[*].bagCount")).containsExactly(-(bags + 1), 1);
        assertThat((List<String>) data(register, ".items[*].quantityKg")).containsExactly("0.000", "0.000");
        assertThat((List<String>) data(register, ".items[*].value")).containsExactly("0.00", "0.00");
        assertThat((List<String>) data(register, ".items[*].bagReason")).containsExactly("TORN", "MERGED");
        assertThat((List<String>) data(register, ".items[*].sourceKind")).containsExactly("BAG_CORRECTION", "BAG_CORRECTION");
        assertThat((List<String>) data(register, ".items[*].sourceStatus")).containsExactly("CANCELLED", "CANCELLED");
        assertThat(count("SELECT count(*) FROM stock_movements WHERE firm_id = ? AND source_type = 'stock_bag_correction'", f.id)).isEqualTo(4);

        // Nothing in the books; everything in the audit log, and the weights still add up to the balances
        assertThat(count("SELECT count(*) FROM journal_entries WHERE firm_id = ?", f.id)).isEqualTo(entries);
        MockHttpServletResponse log = f.owner.get("/api/v1/audit-log?type=STOCK");
        assertThat((List<String>) data(log, ".items[?(@.entity == 'stock_bag_correction')].action")).hasSize(4);
        assertThat(count("""
                SELECT count(*) FROM stock_balances b JOIN LATERAL
                  (SELECT sum(m.quantity_kg) AS kg, sum(m.total_cost) AS value FROM stock_movements m
                    WHERE m.firm_id = b.firm_id AND m.godown_id = b.godown_id AND m.crop_id = b.crop_id) s ON true
                 WHERE b.firm_id = ? AND (b.quantity_kg <> s.kg OR b.total_value <> s.value)""", f.id)).isZero();

        // Everything sold or moved out: a correction on a holding that is now empty leaves it empty
        MockHttpServletResponse last = f.owner.post(url, json.formatted(f.godown, f.crop, bags - 2, bags - 1, "COUNTING_MISTAKE"));
        assertThat(last.getStatus()).isEqualTo(201);
        String left = data(f.owner.get(stock), ".holdings[0].quantityKg");
        f.owner.post("/api/v1/stock/transfers", """
                {"transferDate":"%s","cropId":"%s","fromGodownId":"%s","toGodownId":"%s","quantityKg":"%s"}"""
                .formatted(f.today, f.crop, f.godown, empty, left));
        assertThat(f.owner.post(url + "/" + data(last, ".id") + "/cancel", body("reason", "Not needed")).getStatus()).isEqualTo(200);
        assertThat(count("SELECT sum(bag_count) FROM stock_balances b JOIN godowns g ON g.id = b.godown_id WHERE b.firm_id = ? AND b.quantity_kg = 0", f.id)).isZero();

        // Locked today: neither recorded nor cancelled
        int there = data(f.owner.get("/api/v1/stock?godownId=" + empty), ".holdings[0].bagCount");
        String open = data(f.owner.post(url, json.formatted(empty, f.crop, there + 2, there, "SPLIT")), ".id");
        putJson(f.owner, "/api/v1/lock", body("lockDate", f.today));
        assertThat(code(f.owner.post(url, json.formatted(empty, f.crop, there, there + 2, "SPLIT")))).isEqualTo("DATE_LOCKED");
        assertThat(code(f.owner.post(url + "/" + open + "/cancel", body("reason", "x")))).isEqualTo("DATE_LOCKED");
    }

    /** An export has every row that matches, needs both ticks, refuses a file that is too long and is recorded. */
    /** Settings → Activity: every number is the number of entries the audit log opens for it, and values leave out what was cancelled. */
    @Test
    void activityCountsWhatEachPersonDid() throws Exception {
        TickedFirm f = tickedFirm("Activity");
        f.simpleRules();
        String farmer = data(f.owner.post("/api/v1/farmers", body("name", "Karnail Singh", "villageCity", "Khanna")), ".id");
        setTicks(f.id, f.staffMobile, StarterRoles.STAFF.permissions());
        // Staff: two purchases confirmed and a payment. The owner cancels one of the purchases.
        String cancelled = null;
        for (int i = 0; i < 2; i++) {
            cancelled = data(f.staff.post("/api/v1/purchases", f.purchaseJson(farmer, "[]")), ".id");
            assertThat(f.staff.post("/api/v1/purchases/" + cancelled + "/confirm", body("expectedNetPayable", "9900")).getStatus()).isEqualTo(200);
        }
        assertThat(f.staff.post("/api/v1/farmer-payments", body("farmerId", farmer, "paymentDate", f.today, "amount", "10",
                "moneyAccountId", f.cash, "mode", "CASH")).getStatus()).isLessThan(300);
        assertThat(f.owner.post("/api/v1/purchases/" + cancelled + "/cancel", body("reason", "Entered twice")).getStatus()).isEqualTo(200);

        MockHttpServletResponse seen = f.owner.get("/api/v1/activity");
        assertThat(seen.getStatus()).isEqualTo(200);
        List<java.util.Map<String, Object>> people = data(seen, ".people");
        assertThat(people).hasSize(2);
        assertThat(people.get(0).get("role")).isEqualTo("OWNER");
        java.util.Map<String, java.util.Map<String, Object>> staff = counts(people.get(1));
        assertThat(staff.get("PURCHASE_DRAFTED").get("count")).isEqualTo(2);
        assertThat(staff.get("PURCHASE_CONFIRMED").get("count")).isEqualTo(2);
        assertThat(String.valueOf(staff.get("PURCHASE_CONFIRMED").get("value"))).isEqualTo("9900.00");
        assertThat(String.valueOf(staff.get("FARMER_PAID").get("value"))).isEqualTo("10.00");
        assertThat(staff).doesNotContainKey("CANCELLED");
        java.util.Map<String, java.util.Map<String, Object>> owner = counts(people.get(0));
        assertThat(owner.get("CANCELLED").get("count")).isEqualTo(1);
        assertThat(owner).containsKeys("PARTY_CHANGED", "SETTINGS_CHANGED").doesNotContainKey("PURCHASE_CONFIRMED");

        // Each count opens exactly that many entries, and together they are all of the person's entries
        for (var person : people) {
            String log = "/api/v1/audit-log?from=" + f.today + "&to=" + f.today + "&memberId=" + person.get("memberId");
            int all = 0;
            for (var count : counts(person).entrySet()) {
                int n = (Integer) count.getValue().get("count");
                assertThat((Integer) data(f.owner.get(log + "&activity=" + count.getKey()), ".total")).as(count.getKey()).isEqualTo(n);
                all += n;
            }
            assertThat((Integer) data(f.owner.get(log), ".total")).isEqualTo(all);
            assertThat(person.get("latestEntry")).isNotNull();
        }

        // Another period and another firm have none of it; staff need the audit log tick
        List<java.util.Map<String, Object>> before = data(f.owner.get("/api/v1/activity?from=2020-01-01&to=2020-01-31"), ".people");
        assertThat(before).hasSize(2).allSatisfy(p -> assertThat((List<?>) p.get("counts")).isEmpty());
        List<java.util.Map<String, Object>> others = data(tickedFirm("Activity Two").owner.get("/api/v1/activity"), ".people");
        assertThat(others).allSatisfy(p -> assertThat(counts(p)).doesNotContainKeys("PURCHASE_CONFIRMED", "FARMER_PAID"));
        assertThat(code(f.staff.get("/api/v1/activity"))).isEqualTo("PERMISSION_REQUIRED");
        setTicks(f.id, f.staffMobile, List.of(Permission.SETTINGS_AUDIT_LOG));
        assertThat(f.staff.get("/api/v1/activity").getStatus()).isEqualTo(200);
    }

    @SuppressWarnings("unchecked")
    private static java.util.Map<String, java.util.Map<String, Object>> counts(java.util.Map<String, Object> person) {
        return ((List<java.util.Map<String, Object>>) person.get("counts")).stream()
                .collect(java.util.stream.Collectors.toMap(c -> (String) c.get("activity"), c -> c));
    }

    @Test
    void exportsHaveEveryMatchingRowAndAreRecorded() throws Exception {
        TickedFirm f = tickedFirm("Exports");
        f.simpleRules();
        String farmer = data(f.owner.post("/api/v1/farmers", body("name", "Karnail Singh", "villageCity", "Khanna")), ".id");
        String client = data(f.owner.post("/api/v1/clients", body("name", "Bharat Rice Mill")), ".id");
        for (int i = 0; i < 2; i++) {
            String purchase = data(f.owner.post("/api/v1/purchases", f.purchaseJson(farmer, "[]")), ".id");
            assertThat(f.owner.post("/api/v1/purchases/" + purchase + "/confirm", body("expectedNetPayable", "9900")).getStatus()).isEqualTo(200);
            f.owner.post("/api/v1/sales", f.saleJson(client, "[]"));
            f.owner.post("/api/v1/farmer-payments", body("farmerId", farmer, "paymentDate", f.today, "amount", "10",
                    "moneyAccountId", f.cash, "mode", "CASH"));
        }
        java.util.Map<String, Permission> registers = java.util.Map.of("/purchases", Permission.PURCHASE_VIEW,
                "/sales", Permission.SALE_VIEW, "/farmer-payments", Permission.FARMER_PAYMENT_VIEW,
                "/client-receipts", Permission.CLIENT_RECEIPT_VIEW, "/farmer-deductions", Permission.DEDUCTION_VIEW,
                "/expenses", Permission.EXPENSE_VIEW, "/stock/movements", Permission.STOCK_VIEW);
        for (var register : registers.entrySet()) {
            String path = "/api/v1" + register.getKey();
            // Neither the page nor the size limits an export; the filters do
            MockHttpServletResponse all = f.owner.get(path + "?export=true&size=1&page=2");
            assertThat(all.getStatus()).as(path).isEqualTo(200);
            int total = data(all, ".total");
            assertThat((List<?>) data(all, ".items")).as(path).hasSize(total);
            // Each date filter works alone and with the other, on the page and in the export
            for (String mode : List.of("?", "?export=true&")) {
                assertThat((Integer) data(f.owner.get(path + mode + "to=2000-01-01"), ".total")).as(path).isZero();
                assertThat((Integer) data(f.owner.get(path + mode + "from=2099-01-01"), ".total")).as(path).isZero();
                assertThat((Integer) data(f.owner.get(path + mode + "from=2000-01-01&to=2099-01-01"), ".total")).as(path).isEqualTo(total);
            }
            // Seeing it is not enough, and neither is the export tick alone
            setTicks(f.id, f.staffMobile, List.of(register.getValue()));
            assertThat(f.staff.get(path).getStatus()).as(path).isEqualTo(200);
            assertThat(code(f.staff.get(path + "?export=true"))).as(path).isEqualTo("PERMISSION_REQUIRED");
            setTicks(f.id, f.staffMobile, List.of(Permission.REPORT_EXPORT));
            assertThat(code(f.staff.get(path + "?export=true"))).as(path).isEqualTo("PERMISSION_REQUIRED");
            setTicks(f.id, f.staffMobile, List.of(Permission.REPORT_EXPORT, register.getValue()));
            assertThat(f.staff.get(path + "?export=true").getStatus()).as(path).isEqualTo(200);
        }
        MockHttpServletResponse purchases = f.owner.get("/api/v1/purchases?export=true");
        assertThat((List<?>) data(purchases, ".items")).hasSize(2);
        assertThat((String) data(purchases, ".items[0].farmer.villageCity")).isEqualTo("Khanna");
        assertThat((Integer) data(purchases, ".items[0].bagCount")).isEqualTo(10);
        assertThat((String) data(purchases, ".items[0].grossWeightKg")).isEqualTo("500.000");

        // Another firm's rows never come along
        assertThat((Integer) data(tickedFirm("Exports Two").owner.get("/api/v1/purchases?export=true"), ".total")).isZero();

        // 10,000 rows are given, one more is refused: never cut off silently
        jdbc.update("""
                INSERT INTO purchases (firm_id, firm_mandi_id, purchase_date, created_by)
                SELECT p.firm_id, p.firm_mandi_id, p.purchase_date, p.created_by FROM (SELECT * FROM purchases WHERE firm_id = ? LIMIT 1) p,
                       generate_series(1, 9998)""", f.id);
        assertThat((List<?>) data(f.owner.get("/api/v1/purchases?export=true"), ".items")).hasSize(10_000);
        jdbc.update("INSERT INTO purchases (firm_id, firm_mandi_id, purchase_date, created_by) SELECT firm_id, firm_mandi_id, purchase_date, created_by FROM purchases WHERE firm_id = ? LIMIT 1", f.id);
        assertThat(code(f.owner.get("/api/v1/purchases?export=true"))).isEqualTo("EXPORT_TOO_LARGE");
        assertThat((List<?>) data(f.owner.get("/api/v1/purchases?export=true&status=CONFIRMED"), ".items")).hasSize(2);

        // Recorded: who, what, whose, the dates, the kind of file and how many rows
        assertThat(code(f.owner.post("/api/v1/exports", "{}"))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(f.owner.post("/api/v1/exports", "{\"report\":\"EXPENSE_REGISTER\",\"format\":\"CSV\",\"rows\":10001}"))).isEqualTo("EXPORT_TOO_LARGE");
        assertThat(f.owner.post("/api/v1/exports", """
                {"report":"FARMER_STATEMENT","format":"XLSX","name":"Karnail Singh","from":"2026-04-01","to":"2026-12-25","rows":7}""")
                .getStatus()).isEqualTo(204);
        MockHttpServletResponse log = f.owner.get("/api/v1/audit-log?type=EXPORT&action=EXPORT");
        assertThat((Integer) data(log, ".total")).isEqualTo(1);
        assertThat((String) data(log, ".items[0].entity")).isEqualTo("export");
        assertThat((String) data(log, ".items[0].ref")).isEqualTo("Karnail Singh");
        assertThat((List<String>) data(log, ".items[0].changes[*].after"))
                .containsExactlyInAnyOrder("farmer_statement", "Karnail Singh", "2026-04-01", "2026-12-25", "xlsx", "7");
    }

    private static void assertBags(MockHttpServletResponse stock, int bags, String kg, String value, String cost) throws Exception {
        assertThat((Integer) data(stock, ".holdings[0].bagCount")).isEqualTo(bags);
        assertThat((String) data(stock, ".holdings[0].quantityKg")).isEqualTo(kg);
        assertThat((String) data(stock, ".holdings[0].value")).isEqualTo(value);
        assertThat((String) data(stock, ".holdings[0].avgCostPerKg")).isEqualTo(cost);
    }

    /** The Boli Parchi No.: optional, listed, searched, and a warning (never a refusal) when it is used twice. */
    @Test
    void theBoliParchiNumberIsListedSearchedAndWarnsWhenUsedTwice() throws Exception {
        TickedFirm f = tickedFirm("Parchi");
        f.simpleRules();
        jdbc.update("UPDATE firms SET stock_receipt_mode = 'on_receipt' WHERE id = ?", f.id);
        String farmer = data(f.owner.post("/api/v1/farmers", body("name", "Jagtar Singh")), ".id");
        String plain = f.purchaseJson(farmer, "[]");
        String withParchi = plain.replaceFirst("\\{", "{\"lotRef\":\" ab-0017 \",");
        String first = data(f.owner.post("/api/v1/purchases", withParchi), ".id");
        String same = "/api/v1/purchases/same-parchi?mandiId=" + f.mandi + "&date=" + f.today + "&number=";

        // A draft counts, capitals and outer spaces do not; its own number does not warn
        MockHttpServletResponse found = f.staff.get(same + " AB-0017 ");
        assertThat((List<String>) data(found, ".purchases[*].id")).containsExactly(first);
        assertThat((String) data(found, ".purchases[0].farmerName")).isEqualTo("Jagtar Singh");
        assertThat((List<Object>) data(f.staff.get(same + "AB-0017&exceptId=" + first), ".purchases")).isEmpty();
        assertThat((List<Object>) data(f.staff.get(same + "AB-001"), ".purchases")).isEmpty();
        assertThat((List<Object>) data(f.staff.get(same + " "), ".purchases")).isEmpty();
        // The next financial year starts its numbers again, and another mandi or firm has its own
        assertThat((List<Object>) data(f.staff.get(same.replace(f.today, plusDays(f.today, 366)) + "AB-0017"), ".purchases")).isEmpty();
        assertThat((List<Object>) data(f.staff.get(same.replace(f.mandi, UUID.randomUUID().toString()) + "AB-0017"), ".purchases")).isEmpty();
        Long mandiRow = jdbc.queryForObject("INSERT INTO mandis (name_en, name_hi, state) VALUES (?, 'दूसरी मंडी', 'Punjab') RETURNING id",
                Long.class, "Other mandi " + UUID.randomUUID());
        String otherMandi = jdbc.queryForObject("SELECT public_id::text FROM mandis WHERE id = ?", String.class, mandiRow);
        assertThat(f.owner.post("/api/v1/firm-mandis", body("mandiId", otherMandi)).getStatus()).isEqualTo(201);
        assertThat((List<Object>) data(f.staff.get(same.replace(f.mandi, otherMandi) + "AB-0017"), ".purchases")).isEmpty();
        TickedFirm other = tickedFirm("Parchi Two");
        other.simpleRules();
        assertThat((List<Object>) data(other.owner.get("/api/v1/purchases/same-parchi?mandiId=" + other.mandi + "&date="
                + other.today + "&number=AB-0017"), ".purchases")).isEmpty();

        // Shown in the register, found by the search, and beside the bill in stock, dues and the statement
        assertThat(f.owner.post("/api/v1/purchases/" + first + "/confirm", body("expectedNetPayable", "9900")).getStatus()).isEqualTo(200);
        MockHttpServletResponse searched = f.staff.get("/api/v1/purchases?q=B-0017");
        assertThat((List<String>) data(searched, ".items[*].lotRef")).containsExactly("ab-0017");
        assertThat((List<Object>) data(f.staff.get("/api/v1/purchases?q=B-0018"), ".items")).isEmpty();
        assertThat((String) data(f.staff.get("/api/v1/stock"), ".awaiting[0].lotRef")).isEqualTo("ab-0017");
        assertThat((String) data(f.staff.get("/api/v1/farmer-payments/open-bills?farmerId=" + farmer), ".bills[0].lotRef")).isEqualTo("ab-0017");
        assertThat((String) data(f.staff.get("/api/v1/farmers/" + farmer + "/statement"), ".entries[0].lotRef")).isEqualTo("ab-0017");

        // The same number again is saved, not refused; it can be added after confirming too
        String second = data(f.owner.post("/api/v1/purchases", plain), ".id");
        assertThat(f.owner.post("/api/v1/purchases/" + second + "/confirm", body("expectedNetPayable", "9900")).getStatus()).isEqualTo(200);
        MockHttpServletResponse added = putJson(f.staff, "/api/v1/purchases/" + second + "/details", body("lotRef", "AB-0017"));
        assertThat((String) data(added, ".lotRef")).isEqualTo("AB-0017");
        assertThat((List<Object>) data(f.staff.get(same + "ab-0017"), ".purchases")).hasSize(2);

        // A cancelled purchase does not warn
        f.owner.post("/api/v1/purchases/" + first + "/cancel", body("reason", "Entered twice"));
        assertThat((List<String>) data(f.staff.get(same + "ab-0017"), ".purchases[*].id")).containsExactly(second);
    }

    @Test
    void dashboardRupeesNeedTheirTick() throws Exception {
        TickedFirm f = tickedFirm("Dashboard");
        f.simpleRules();
        String farmer = data(f.owner.post("/api/v1/farmers", body("name", "Jagtar Singh")), ".id");
        String purchase = data(f.owner.post("/api/v1/purchases", f.purchaseJson(farmer, "[]")), ".id");
        assertThat(f.owner.post("/api/v1/purchases/" + purchase + "/confirm", body("expectedNetPayable", "9900")).getStatus()).isEqualTo(200);

        setTicks(f.id, f.staffMobile, java.util.EnumSet.complementOf(java.util.EnumSet.of(Permission.REPORT_DASHBOARD_MONEY)));
        MockHttpServletResponse hidden = f.staff.get("/api/v1/dashboard");
        assertThat((Integer) data(hidden, ".purchasesToday.count")).isEqualTo(1);
        assertThat((Object) data(hidden, ".purchasesToday.amount")).isNull();
        assertThat((Object) data(hidden, ".farmerPayables")).isNull();
        assertThat((Object) data(hidden, ".totalMoney")).isNull();
        assertThat((List<Object>) data(hidden, ".accounts")).isEmpty();

        setTicks(f.id, f.staffMobile, List.of(Permission.REPORT_DASHBOARD_MONEY));
        MockHttpServletResponse money = f.staff.get("/api/v1/dashboard");
        assertThat((String) data(money, ".farmerPayables")).isEqualTo("9900.00");
        assertThat((Object) data(money, ".purchasesToday")).isNull();
        assertThat((Object) data(f.owner.get("/api/v1/dashboard"), ".purchasesToday.amount")).isNotNull();
    }

    @Test
    void amountsAreLeftOutForThoseWhoMayNotSeeThem() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Hidden Money", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        owner.post("/api/v1/farmers", body("name", "Gurpreet Singh"));
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        addStaff(firmId, staffMobile);
        putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId));

        assertThat((Object) data(staff.get("/api/v1/money-accounts"), ".accounts[0].balance")).isEqualTo("0.00");
        assertThat((Object) data(staff.get("/api/v1/farmers"), ".parties[0].balance")).isEqualTo("0.00");
        assertThat((Object) data(staff.get("/api/v1/dashboard"), ".totalMoney")).isNotNull();

        // Picks an account and a farmer, sees no balance; the dashboard shows only what the ticks allow
        setTicks(firmId, staffMobile, List.of(Permission.PURCHASE_VIEW, Permission.PURCHASE_DRAFT));
        assertThat(staff.get("/api/v1/money-accounts").getContentAsString()).contains("\"name\"").doesNotContain("\"0.00\"");
        assertThat(staff.get("/api/v1/farmers").getContentAsString()).contains("Gurpreet Singh").doesNotContain("\"0.00\"");
        MockHttpServletResponse dashboard = staff.get("/api/v1/dashboard");
        assertThat(dashboard.getStatus()).isEqualTo(200);
        assertThat((Integer) data(dashboard, ".purchasesToday.count")).isZero();
        assertThat((List<Object>) data(dashboard, ".accounts")).isEmpty();
        assertThat(dashboard.getContentAsString()).doesNotContain("\"0.00\"");
    }

    @Test
    void ownerManagesRolesAndEachPersonsTicks() throws Exception {
        String ownerMobile = newMobile();
        Browser owner = registered(ownerMobile, "mandi@123");
        String firmPublicId = data(owner.post("/api/v1/firms", body("name", "Roles", "mobile", ownerMobile)), ".id");
        Long firmId = firmIdOf(firmPublicId);
        String staffMobile = newMobile();
        Browser staff = registered(staffMobile, "mandi@123");
        MockHttpServletResponse roles = owner.get("/api/v1/firm-roles");
        assertThat((List<String>) data(roles, ".roles[*].starterKey")).containsExactly("staff", "buying_agent", "accountant", "godown_keeper");
        assertThat((List<Object>) data(roles, ".catalogue")).hasSize(Permission.values().length);
        String agentRole = data(roles, ".roles[1].id");

        // Added with a chosen role: its ticks are copied, and "who am I" gives them
        MockHttpServletResponse added = owner.post("/api/v1/firm-users", body("name", "Ravi", "mobile", staffMobile, "firmRoleId", agentRole));
        assertThat((String) data(added, ".firmRole.starterKey")).isEqualTo("buying_agent");
        assertThat((Boolean) data(added, ".customised")).isFalse();
        String ravi = data(added, ".id");
        assertThat((List<String>) data(owner.get("/api/v1/me"), ".permissions")).hasSize(Permission.values().length);
        putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId));
        assertThat((List<String>) data(staff.get("/api/v1/me"), ".permissions")).contains("purchase.confirm").doesNotContain("sale.view");
        assertThat(code(staff.get("/api/v1/sales"))).isEqualTo("PERMISSION_REQUIRED");

        // Ticking for one person works from their next action, without signing in again
        String ticks = "{\"firmRoleId\":\"" + agentRole + "\",\"permissions\":[%s]}";
        String path = "/api/v1/firm-users/" + ravi + "/permissions";
        MockHttpServletResponse saved = putJson(owner, path, ticks.formatted("\"sale.view\""));
        assertThat((Boolean) data(saved, ".customised")).isTrue();
        assertThat((List<String>) data(saved, ".permissions")).containsExactly("sale.view");
        assertThat(staff.get("/api/v1/sales").getStatus()).isEqualTo(200);
        assertThat(code(staff.get("/api/v1/purchases"))).isEqualTo("PERMISSION_REQUIRED");
        assertThat(code(putJson(owner, path, ticks.formatted("\"sale.cancel\"")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(putJson(owner, path, ticks.formatted("\"sale.fly\"")))).isEqualTo("VALIDATION_FAILED");
        assertThat(code(putJson(staff, path, ticks.formatted("\"sale.view\"")))).isEqualTo("OWNER_ONLY");
        assertThat(code(staff.get("/api/v1/firm-roles"))).isEqualTo("OWNER_ONLY");
        String me = data(owner.get("/api/v1/firm-users"), ".members[0].id");
        assertThat(code(putJson(owner, "/api/v1/firm-users/" + me + "/permissions", ticks.formatted("")))).isEqualTo("MEMBER_IS_YOU");

        // Changing the role leaves Ravi alone until it is applied
        String rolePath = "/api/v1/firm-roles/" + agentRole;
        MockHttpServletResponse changed = putJson(owner, rolePath, "{\"name\":\"Buyer\",\"permissions\":[\"purchase.view\"]}");
        assertThat((String) data(changed, ".starterKey")).isEqualTo("buying_agent");
        assertThat((Integer) data(changed, ".users")).isEqualTo(1);
        assertThat((List<String>) data(staff.get("/api/v1/me"), ".permissions")).containsExactly("sale.view");
        assertThat(owner.post(rolePath + "/apply", "{\"memberIds\":[\"" + ravi + "\"]}").getStatus()).isEqualTo(200);
        assertThat((List<String>) data(staff.get("/api/v1/me"), ".permissions")).containsExactly("purchase.view");
        assertThat(code(owner.post(rolePath + "/apply", "{\"memberIds\":[\"" + me + "\"]}"))).isEqualTo("CONFLICT");

        // Add, a name used twice, delete: the ticks stay and the role is gone
        String own = "{\"name\":\"%s\",\"permissions\":[]}";
        assertThat(owner.post("/api/v1/firm-roles", own.formatted("Helper")).getStatus()).isEqualTo(201);
        assertThat(code(owner.post("/api/v1/firm-roles", own.formatted("helper")))).isEqualTo("ROLE_NAME_TAKEN");
        assertThat(owner.send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(rolePath)).getStatus()).isEqualTo(204);
        assertThat(code(putJson(owner, path, ticks.formatted("")))).isEqualTo("ROLE_NOT_FOUND");
        assertThat((List<String>) data(staff.get("/api/v1/me"), ".permissions")).containsExactly("purchase.view");
        MockHttpServletResponse after = owner.get("/api/v1/firm-users");
        assertThat((Object) data(after, ".members[1].firmRole")).isNull();
        assertThat(count("SELECT count(*) FROM audit_log WHERE firm_id = ? AND entity_type = 'firm_role'", firmId)).isEqualTo(3);
        assertThat(owner.get("/api/v1/audit-log?type=USER").getStatus()).isEqualTo(200);
    }
}
