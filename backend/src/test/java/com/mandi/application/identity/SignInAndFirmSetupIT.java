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
import com.mandi.application.port.out.SmsPort;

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
            return this;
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

        MockHttpServletResponse post(String path, String json) throws Exception {
            return send(MockMvcRequestBuilders.post(path).contentType(MediaType.APPLICATION_JSON).content(json));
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
        assertThat((String) data(settings, ".myRole")).isEqualTo("OWNER");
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
        jdbc.update("""
                INSERT INTO firm_memberships (firm_id, user_id, role, status)
                SELECT ?, id, 'staff', 'active' FROM users WHERE mobile = ?""", firmIdOf(firmPublicId), "+91" + staffMobile);

        MockHttpServletResponse noFirm = staff.get("/api/v1/firm-settings");
        assertThat(noFirm.getStatus()).isEqualTo(409);
        assertThat(code(noFirm)).isEqualTo("NO_ACTIVE_FIRM");

        assertThat(putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId)).getStatus()).isEqualTo(200);
        MockHttpServletResponse read = staff.get("/api/v1/firm-settings");
        assertThat(read.getStatus()).isEqualTo(200);
        assertThat((String) data(read, ".myRole")).isEqualTo("STAFF");

        MockHttpServletResponse refused = putJson(staff, "/api/v1/firm-settings/profile",
                body("name", "Taken over", "mobile", staffMobile));
        assertThat(refused.getStatus()).isEqualTo(403);
        assertThat(code(refused)).isEqualTo("OWNER_ONLY");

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
        assertThat((String) data(start, ".myRole")).isEqualTo("OWNER");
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
        jdbc.update("""
                INSERT INTO firm_memberships (firm_id, user_id, role, status)
                SELECT ?, id, 'staff', 'active' FROM users WHERE mobile = ?""", firmIdOf(firmPublicId), "+91" + staffMobile);
        putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId));

        MockHttpServletResponse list = staff.get("/api/v1/godowns");
        assertThat(list.getStatus()).isEqualTo(200);
        assertThat((String) data(list, ".myRole")).isEqualTo("STAFF");
        MockHttpServletResponse refused = staff.post("/api/v1/godowns", body("name", "Staff godown"));
        assertThat(refused.getStatus()).isEqualTo(403);
        assertThat(code(refused)).isEqualTo("OWNER_ONLY");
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
        jdbc.update("""
                INSERT INTO firm_memberships (firm_id, user_id, role, status)
                SELECT ?, id, 'staff', 'active' FROM users WHERE mobile = ?""", firmIdOf(firmPublicId), "+91" + staffMobile);
        putJson(staff, "/api/v1/me/active-firm", body("firmId", firmPublicId));

        assertThat((String) data(staff.get("/api/v1/crops"), ".myRole")).isEqualTo("STAFF");
        assertThat(code(staff.post("/api/v1/crops", json("nameEn", "Staff crop")))).isEqualTo("OWNER_ONLY");
    }

    private int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }
}
