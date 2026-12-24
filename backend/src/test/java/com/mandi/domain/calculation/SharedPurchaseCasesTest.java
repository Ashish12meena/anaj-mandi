package com.mandi.domain.calculation;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicNode;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import com.mandi.domain.enums.AmountWeightBasis;
import com.mandi.domain.enums.BagWeightSource;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.PartBagMode;
import com.mandi.domain.enums.RateUnit;
import com.mandi.domain.enums.RoundingMethod;
import com.mandi.domain.enums.RoundingTarget;
import com.mandi.domain.enums.WeightDeductionBasis;
import com.mandi.domain.enums.WeightInputMode;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs every case in {@code calc-test-cases/purchase} (repo root) through {@link PurchaseCalculator}.
 * The frontend runs the same files through its TypeScript engine (sharedCases.test.ts), so the live
 * preview and the confirmed purchase agree to the paisa (Tech Stack 6.1). Only the keys a case gives
 * are checked; decimals are compared as numbers.
 */
class SharedPurchaseCasesTest {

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
        for (String candidate : List.of("../calc-test-cases/purchase", "calc-test-cases/purchase")) {
            Path p = Path.of(candidate);
            if (Files.isDirectory(p)) {
                return p;
            }
        }
        throw new IllegalStateException("calc-test-cases/purchase not found from " + Path.of("").toAbsolutePath());
    }

    // ------------------------------------------------------------------ check

    private static void check(JsonNode c) {
        PurchaseCalculation p = PurchaseCalculator.calculate(settings(c.get("settings")), input(c.get("input")));
        JsonNode x = c.get("expected");
        if (x.has("missing")) {
            List<String> missing = new ArrayList<>();
            x.get("missing").forEach(m -> missing.add(m.asString()));
            assertThat(p.missing()).as("missing").isEqualTo(missing);
        }
        if (x.has("bagWeight")) {
            JsonNode bw = x.get("bagWeight");
            if (bw.isNull()) {
                assertThat(p.bagWeight()).as("bagWeight").isNull();
            } else {
                assertThat(p.bagWeight()).as("bagWeight").isNotNull();
                decimal(p.bagWeight().value(), bw.get("value"), "bagWeight.value");
                assertThat(p.bagWeight().source()).as("bagWeight.source").isEqualTo(enumOf(BagWeightSource.class, bw.get("source")));
            }
        }
        if (x.has("bagCount")) {
            decimal(p.bagCount(), x.get("bagCount"), "bagCount");
        }
        if (x.has("extraWeight")) {
            decimal(p.extraWeight(), x.get("extraWeight"), "extraWeight");
        }
        if (x.has("partBagCounted")) {
            assertThat(p.partBagCounted()).as("partBagCounted").isEqualTo(x.get("partBagCounted").asBoolean());
        }
        if (x.has("chargeBagCount")) {
            decimal(p.chargeBagCount(), x.get("chargeBagCount"), "chargeBagCount");
        }
        rounded(p.grossWeight(), x, "grossWeight");
        rounded(p.weightDeduction(), x, "weightDeduction");
        rounded(p.netWeight(), x, "netWeight");
        if (x.has("amountWeight")) {
            decimal(p.amountWeight(), x.get("amountWeight"), "amountWeight");
        }
        rounded(p.grossAmount(), x, "grossAmount");
        lines(p.farmerLines(), x.get("farmerLines"), "farmerLines");
        lines(p.firmLines(), x.get("firmLines"), "firmLines");
        if (x.has("farmerDeductionsTotal")) {
            decimal(p.farmerDeductionsTotal(), x.get("farmerDeductionsTotal"), "farmerDeductionsTotal");
        }
        if (x.has("firmChargesTotal")) {
            decimal(p.firmChargesTotal(), x.get("firmChargesTotal"), "firmChargesTotal");
        }
        rounded(p.netPayable(), x, "netPayable");
    }

    private static void decimal(BigDecimal actual, JsonNode expected, String what) {
        if (expected == null || expected.isNull()) {
            assertThat(actual).as(what).isNull();
            return;
        }
        assertThat(actual).as(what).isNotNull();
        assertThat(actual).as(what).isEqualByComparingTo(new BigDecimal(expected.asString()));
    }

    private static void rounded(PurchaseCalculation.Rounded actual, JsonNode expected, String key) {
        if (!expected.has(key)) {
            return;
        }
        JsonNode e = expected.get(key);
        roundedValue(actual, e, key);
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
            if (e.has("includesPartBag")) {
                assertThat(a.includesPartBag()).as(at + ".includesPartBag").isEqualTo(e.get("includesPartBag").asBoolean());
            }
        }
    }

    // ------------------------------------------------------------------ reading a case

    private static PurchaseSettings settings(JsonNode s) {
        JsonNode bw = s.get("bagWeightDefault");
        PurchaseSettings.BagWeightDefault bagWeight = bw == null || bw.isNull() ? null
                : new PurchaseSettings.BagWeightDefault(dec(bw.get("value")), enumOf(BagWeightSource.class, bw.get("source")));
        List<PurchaseSettings.WeightDeduction> deductions = new ArrayList<>();
        s.get("weightDeductions").forEach(d -> deductions.add(new PurchaseSettings.WeightDeduction(
                enumOf(WeightDeductionBasis.class, d.get("basis")), dec(d.get("value")))));
        List<PurchaseSettings.Charge> charges = new ArrayList<>();
        s.get("charges").forEach(c -> charges.add(new PurchaseSettings.Charge(c.get("id").asString(), c.get("nameEn").asString(),
                text(c.get("nameHi")), enumOf(ChargeBasis.class, c.get("basis")), dec(c.get("rate")),
                enumOf(ChargeTreatment.class, c.get("treatment")), c.get("autoApply").asBoolean(),
                text(c.get("expenseCategory")), c.has("oneOff") && c.get("oneOff").asBoolean())));
        Map<RoundingTarget, CalcRounding> rounding = new EnumMap<>(RoundingTarget.class);
        s.get("rounding").properties().forEach(e -> rounding.put(enumOf(RoundingTarget.class, e.getKey()),
                new CalcRounding(dec(e.getValue().get("precision")), enumOf(RoundingMethod.class, e.getValue().get("mode")))));
        JsonNode pb = s.get("partBag");
        PurchaseSettings.PartBag partBag = pb == null || pb.isNull() ? null
                : new PurchaseSettings.PartBag(enumOf(PartBagMode.class, pb.get("mode")), dec(pb.get("minKg")));
        return new PurchaseSettings(bagWeight, deductions, enumOf(AmountWeightBasis.class, s.get("amountWeightBasis")),
                charges, rounding, partBag);
    }

    private static PurchaseInput input(JsonNode i) {
        List<String> added = new ArrayList<>();
        if (i.has("addedRuleIds")) {
            i.get("addedRuleIds").forEach(a -> added.add(a.asString()));
        }
        List<PurchaseInput.LineChoice> lines = new ArrayList<>();
        if (i.has("lines")) {
            i.get("lines").forEach(l -> lines.add(new PurchaseInput.LineChoice(l.get("ruleId").asString(),
                    l.has("removed") && l.get("removed").asBoolean(), dec(l.get("overrideAmount")), text(l.get("overrideReason")))));
        }
        return new PurchaseInput(enumOf(WeightInputMode.class, i.get("weightMode")), dec(i.get("bagCount")),
                dec(i.get("bagWeightKg")), dec(i.get("extraWeightKg")), dec(i.get("actualWeightKg")), dec(i.get("rate")),
                enumOf(RateUnit.class, i.get("rateUnit")), dec(i.get("vehicleCount")), added, lines);
    }

    private static BigDecimal dec(JsonNode n) {
        return n == null || n.isNull() ? null : new BigDecimal(n.asString());
    }

    private static String text(JsonNode n) {
        return n == null || n.isNull() ? null : n.asString();
    }

    private static <E extends Enum<E>> E enumOf(Class<E> type, JsonNode n) {
        return n == null || n.isNull() ? null : enumOf(type, n.asString());
    }

    private static <E extends Enum<E>> E enumOf(Class<E> type, String lowerCase) {
        return Enum.valueOf(type, lowerCase.toUpperCase(Locale.ROOT));
    }
}
