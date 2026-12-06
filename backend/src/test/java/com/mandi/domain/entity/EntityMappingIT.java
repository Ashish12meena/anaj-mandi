package com.mandi.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.entity.identity.FirmMembership;
import com.mandi.domain.entity.identity.User;
import com.mandi.domain.entity.ledger.JournalEntry;
import com.mandi.domain.entity.ledger.JournalLine;
import com.mandi.domain.entity.ledger.LedgerAccount;
import com.mandi.domain.entity.ledger.MoneyAccount;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.entity.money.Payment;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.entity.purchase.Purchase;
import com.mandi.domain.entity.purchase.PurchaseChargeLine;
import com.mandi.domain.entity.settings.FirmMandi;
import com.mandi.domain.enums.AccountType;
import com.mandi.domain.enums.ChargeBasis;
import com.mandi.domain.enums.ChargeTreatment;
import com.mandi.domain.enums.DocSeries;
import com.mandi.domain.enums.DocumentStatus;
import com.mandi.domain.enums.JournalSourceType;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.MoneyAccountType;
import com.mandi.domain.enums.PartBagMode;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.enums.PaymentKind;
import com.mandi.domain.enums.PaymentMode;

import jakarta.persistence.EntityManager;

/**
 * Writes and reads real rows through the entities, against a database built from sql/v1.
 * Everything is rolled back at the end.
 *
 * <p>Runs only when {@code MANDI_IT_DB_URL} is set (plus {@code MANDI_IT_DB_USER},
 * {@code MANDI_IT_DB_PASSWORD}). Will move to Testcontainers once Docker is available.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@EnabledIfEnvironmentVariable(named = "MANDI_IT_DB_URL", matches = ".+")
@Transactional
class EntityMappingIT {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("MANDI_IT_DB_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("MANDI_IT_DB_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("MANDI_IT_DB_PASSWORD"));
    }

    @Autowired
    EntityManager em;

    @Test
    void entitiesRoundTripThroughTheRealSchema() {
        // ---- firm with owner, godown, mandi, crop, farmer
        User owner = new User();
        owner.setName("Ramesh");
        owner.setMobile("+919876500001");
        owner.setAlternateMobile("+919876500002");
        owner.setCity("Khanna");
        em.persist(owner);

        Firm firm = new Firm();
        firm.setName("Ramesh Traders");
        firm.setMobile("+919876500001");
        firm.setGoLiveDate(LocalDate.of(2026, 11, 1));
        firm.setCreatedBy(owner.getId());
        em.persist(firm);

        FirmMembership membership = new FirmMembership();
        membership.setFirmId(firm.getId());
        membership.setUserId(owner.getId());
        membership.setRole(MembershipRole.OWNER);
        em.persist(membership);

        Godown godown = new Godown();
        godown.setFirmId(firm.getId());
        godown.setName("Main godown");
        godown.setDefault(true);
        em.persist(godown);

        Mandi mandi = new Mandi();
        mandi.setNameEn("Khanna (test)");
        mandi.setPartBagMode(PartBagMode.FROM_KG);
        mandi.setPartBagMinKg(new BigDecimal("10"));
        em.persist(mandi);

        Crop wheat = new Crop();
        wheat.setNameEn("Wheat (test)");
        wheat.setNameHi("गेहूं");
        em.persist(wheat);

        FirmMandi firmMandi = new FirmMandi();
        firmMandi.setFirmId(firm.getId());
        firmMandi.setMandiId(mandi.getId());
        firmMandi.setDefault(true);
        firmMandi.setPartBagMode(PartBagMode.ANY_WEIGHT);
        em.persist(firmMandi);

        Party farmer = new Party();
        farmer.setFirmId(firm.getId());
        farmer.setPartyType(PartyType.FARMER);
        farmer.setName("Gurpreet");
        em.persist(farmer);

        // ---- draft purchase with one charge line (saved by cascade)
        Purchase purchase = new Purchase();
        purchase.setFirmId(firm.getId());
        purchase.setPurchaseDate(LocalDate.of(2026, 11, 20));
        purchase.setFirmMandiId(firmMandi.getId());
        purchase.setFarmerId(farmer.getId());
        purchase.setCropId(wheat.getId());
        purchase.setBagCount(50);
        purchase.setExtraWeightKg(new BigDecimal("30"));
        purchase.setCalcSnapshot("{\"draft\": true}");

        PurchaseChargeLine hamali = new PurchaseChargeLine();
        hamali.setFirmId(firm.getId());
        hamali.setNameEn("Hamali");
        hamali.setBasis(ChargeBasis.PER_BAG);
        hamali.setRate(new BigDecimal("5"));
        hamali.setTreatment(ChargeTreatment.DEDUCT_FROM_FARMER);
        hamali.setBaseValue(new BigDecimal("50"));
        hamali.setCalculatedAmountUnrounded(new BigDecimal("250"));
        hamali.setCalculatedAmount(new BigDecimal("250.00"));
        hamali.setFinalAmount(new BigDecimal("250.00"));
        purchase.addChargeLine(hamali);
        em.persist(purchase);

        // ---- money: a ledger account, the cash account, an owner deposit
        LedgerAccount cashLedger = new LedgerAccount();
        cashLedger.setFirmId(firm.getId());
        cashLedger.setCode("1101");
        cashLedger.setNameEn("Cash");
        cashLedger.setAccountType(AccountType.ASSET);
        em.persist(cashLedger);

        LedgerAccount capital = new LedgerAccount();
        capital.setFirmId(firm.getId());
        capital.setCode("3001");
        capital.setNameEn("Owner capital");
        capital.setAccountType(AccountType.EQUITY);
        capital.setSystemKey("owner_capital");
        em.persist(capital);

        MoneyAccount cash = new MoneyAccount();
        cash.setFirmId(firm.getId());
        cash.setName("Cash");
        cash.setType(MoneyAccountType.CASH);
        cash.setLedgerAccountId(cashLedger.getId());
        em.persist(cash);

        Payment deposit = new Payment();
        deposit.setFirmId(firm.getId());
        deposit.setVoucherNo("RCT/2026-27/0001");
        deposit.setFinancialYear("2026-27");
        deposit.setPaymentDate(LocalDate.of(2026, 11, 20));
        deposit.setKind(PaymentKind.OWNER_CAPITAL_IN);
        deposit.setMoneyAccountId(cash.getId());
        deposit.setAmount(new BigDecimal("10000.00"));
        deposit.setMode(PaymentMode.CASH);
        em.persist(deposit);

        // ---- a balanced journal entry with two lines (saved by cascade)
        JournalEntry entry = new JournalEntry();
        entry.setFirmId(firm.getId());
        entry.setEntryDate(LocalDate.of(2026, 11, 20));
        entry.setFinancialYear("2026-27");
        entry.setSourceType(JournalSourceType.PAYMENT);
        entry.setSourceId(deposit.getId());
        entry.addLine(line(firm, cashLedger, "10000.00", "0"));
        entry.addLine(line(firm, capital, "0", "10000.00"));
        em.persist(entry);

        em.flush();
        em.clear();

        // ---- read back through the entities
        Purchase loaded = em.find(Purchase.class, purchase.getId());
        assertThat(loaded.getStatus()).isEqualTo(DocumentStatus.DRAFT);
        assertThat(loaded.getPublicId()).isEqualTo(purchase.getPublicId());
        assertThat(loaded.getCreatedAt()).isNotNull();
        assertThat(loaded.getChargeLines()).hasSize(1);
        assertThat(loaded.getChargeLines().getFirst().getBasis()).isEqualTo(ChargeBasis.PER_BAG);
        assertThat(loaded.getChargeLines().getFirst().getFinalAmount()).isEqualByComparingTo("250");
        assertThat(loaded.getCalcSnapshot()).contains("draft");
        assertThat(loaded.getExtraWeightKg()).isEqualByComparingTo("30");

        // part-filled bag rule and My account fields
        assertThat(em.find(Mandi.class, mandi.getId()).getPartBagMinKg()).isEqualByComparingTo("10");
        assertThat(em.find(FirmMandi.class, firmMandi.getId()).getPartBagMode()).isEqualTo(PartBagMode.ANY_WEIGHT);
        assertThat(em.find(User.class, owner.getId()).getAlternateMobile()).isEqualTo("+919876500002");

        // the database worked out the voucher series from the kind
        assertThat(em.find(Payment.class, deposit.getId()).getDocSeries()).isEqualTo(DocSeries.RECEIPT);

        assertThat(em.find(JournalEntry.class, entry.getId()).getLines()).hasSize(2);

        // ---- and the database holds the lower-case values its CHECK constraints expect
        @SuppressWarnings("unchecked")
        List<Object[]> raw = em.createNativeQuery(
                "SELECT p.status, p.stock_status, p.payment_status, p.weight_input_mode, m.part_bag_mode"
                        + " FROM purchases p JOIN firm_mandis m ON m.id = p.firm_mandi_id WHERE p.id = ?1")
                .setParameter(1, purchase.getId())
                .getResultList();
        assertThat(raw.getFirst()).containsExactly("draft", "not_received", "unpaid", "bags", "any_weight");
    }

    private static JournalLine line(Firm firm, LedgerAccount account, String debit, String credit) {
        JournalLine line = new JournalLine();
        line.setFirmId(firm.getId());
        line.setLedgerAccountId(account.getId());
        line.setDebit(new BigDecimal(debit));
        line.setCredit(new BigDecimal(credit));
        return line;
    }
}
