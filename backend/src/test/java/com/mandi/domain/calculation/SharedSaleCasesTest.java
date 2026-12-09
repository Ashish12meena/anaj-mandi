package com.mandi.domain.calculation;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicNode;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.RateUnit;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs every case in {@code calc-test-cases/sale} (repo root) through {@link SaleCalculator}. The
 * frontend runs the same files through {@code previewSale} (sharedCases.test.ts), so the sale screen
 * and the confirmed sale agree to the paisa. Only the keys a case gives are checked; decimals are
 * compared as numbers.
 */
class SharedSaleCasesTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @TestFactory
    Stream<DynamicNode> everySharedCase() throws IOException {
        Path folder = folder();
        List<Path> files;
        try (Stream<Path> list = Files.list(folder)) {
            files = list.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
        assertThat(files).as("case files in " + folder).isNotEmpty();
        List<DynamicNode> nodes = new ArrayList<>();
        for (Path file : files) {
            List<DynamicNode> cases = new ArrayList<>();
            for (JsonNode c : JSON.readTree(file.toFile())) {
                cases.add(DynamicTest.dynamicTest(c.get("name").asString(), () -> check(c)));
            }
            nodes.add(DynamicContainer.dynamicContainer(file.getFileName().toString(), cases));
        }
        return nodes.stream();
    }

    /** Maven runs from backend/; an IDE may run from the repo root. */
    private static Path folder() {
        for (String candidate : List.of("../calc-test-cases/sale", "calc-test-cases/sale")) {
            Path p = Path.of(candidate);
            if (Files.isDirectory(p)) {
                return p;
            }
        }
        throw new IllegalStateException("calc-test-cases/sale not found from " + Path.of("").toAbsolutePath());
    }

    // ------------------------------------------------------------------ check

    private static void check(JsonNode c) {
        SaleCalculation s = SaleCalculator.calculate(settings(c.get("settings")), input(c.get("input")));
        JsonNode x = c.get("expected");
        if (x.has("missing")) {
            List<String> missing = new ArrayList<>();
            x.get("missing").forEach(m -> missing.add(m.asString()));
            assertThat(s.missing()).as("missing").isEqualTo(missing);
        }
        if (x.has("insufficientStock")) {
            assertThat(s.insufficientStock()).as("insufficientStock").isEqualTo(x.get("insufficientStock").asBoolean());
        }
        if (x.has("grossAmount")) {
            roundedValue(s.grossAmount(), x.get("grossAmount"), "grossAmount");
        }
        lines(s.invoiceLines(), x.get("invoiceLines"), "invoiceLines");
        lines(s.firmLines(), x.get("firmLines"), "firmLines");
        lines(s.otherLines(), x.get("otherLines"), "otherLines");
        decimalIf(s.invoiceDeductionsTotal(), x, "invoiceDeductionsTotal");
        decimalIf(s.firmChargesTotal(), x, "firmChargesTotal");
        decimalIf(s.netReceivable(), x, "netReceivable");
        decimalIf(s.costOfGoods(), x, "costOfGoods");
        decimalIf(s.margin(), x, "margin");
        decimalIf(s.stockAfterKg(), x, "stockAfterKg");
    }

    private static void decimalIf(BigDecimal actual, JsonNode expected, String key) {
        if (expected.has(key)) {
            decimal(actual, expected.get(key), key);
        }
    }

    private static void decimal(BigDecimal actual, JsonNode expected, String what) {
        if (expected == null || expected.isNull()) {
            assertThat(actual).as(what).isNull();
            return;
        }
        assertThat(actual).as(what).isNotNull();
        assertThat(actual).as(what).isEqualByComparingTo(new BigDecimal(expected.asString()));
    }

    private static void roundedValue(PurchaseCalculation.Rounded actual, JsonNode e, String what) {
        if (e.isNull()) {
            assertThat(actual).as(what).isNull();
            return;
        }
        assertThat(actual).as(what).isNotNull();
        decimal(actual.value(), e.get("value"), what + ".value");
        if (e.has("unrounded")) {
            decimal(actual.unrounded(), e.get("unrounded"), what + ".unrounded");
        }
    }

    private static void lines(List<PurchaseCalculation.Line> actual, JsonNode expected, String what) {
        if (expected == null) {
            return;
        }
        assertThat(actual).as(what + " count").hasSize(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            JsonNode e = expected.get(i);
            PurchaseCalculation.Line a = actual.get(i);
            String at = what + "[" + a.charge().id() + "]";
            if (e.has("id")) {
                assertThat(a.charge().id()).as(what + "[" + i + "].id").isEqualTo(e.get("id").asString());
            }
            if (e.has("base")) {
                decimal(a.base(), e.get("base"), at + ".base");
            }
            if (e.has("calculated")) {
                roundedValue(a.calculated(), e.get("calculated"), at + ".calculated");
            }
            if (e.has("removed")) {
                assertThat(a.removed()).as(at + ".removed").isEqualTo(e.get("removed").asBoolean());
            }
            if (e.has("overridden")) {
                assertThat(a.overridden()).as(at + ".overridden").isEqualTo(e.get("overridden").asBoolean());
            }
            if (e.has("final")) {
                decimal(a.finalAmount(), e.get("final"), at + ".final");
            }
        }
    }

    // ------------------------------------------------------------------ reading a case

    private static SaleSettings settings(JsonNode s) {
        List<PurchaseSettings.Charge> charges = new ArrayList<>();
        s.get("charges").forEach(c -> charges.add(new PurchaseSettings.Charge(c.get("id").asString(), c.get("nameEn").asString(),
                text(c.get("nameHi")), enumOf(ChargeBasis.class, c.get("basis")), dec(c.get("rate")),
                enumOf(ChargeTreatment.class, c.get("treatment")), c.get("autoApply").asBoolean(),
                text(c.get("expenseCategory")), c.has("oneOff") && c.get("oneOff").asBoolean())));
        return new SaleSettings(charges);
    }

    private static SaleInput input(JsonNode i) {
        List<String> added = new ArrayList<>();
        if (i.has("addedRuleIds")) {
            i.get("addedRuleIds").forEach(a -> added.add(a.asString()));
        }
        List<PurchaseInput.LineChoice> lines = new ArrayList<>();
        if (i.has("lines")) {
            i.get("lines").forEach(l -> lines.add(new PurchaseInput.LineChoice(l.get("ruleId").asString(),
                    l.has("removed") && l.get("removed").asBoolean(), dec(l.get("overrideAmount")), text(l.get("overrideReason")))));
        }
        JsonNode st = i.get("stock");
        SaleInput.Stock stock = st == null || st.isNull() ? null
                : new SaleInput.Stock(dec(st.get("availableKg")), dec(st.get("avgCostPerKg")), dec(st.get("valueRs")));
        return new SaleInput(dec(i.get("quantityKg")), dec(i.get("rate")), enumOf(RateUnit.class, i.get("rateUnit")),
                dec(i.get("bagCount")), stock, added, lines);
    }

    private static BigDecimal dec(JsonNode n) {
        return n == null || n.isNull() ? null : new BigDecimal(n.asString());
    }

    private static String text(JsonNode n) {
        return n == null || n.isNull() ? null : n.asString();
    }

    private static <E extends Enum<E>> E enumOf(Class<E> type, JsonNode n) {
        return n == null || n.isNull() ? null : Enum.valueOf(type, n.asString().toUpperCase(Locale.ROOT));
    }
}
