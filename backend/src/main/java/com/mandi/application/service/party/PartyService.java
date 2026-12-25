package com.mandi.application.service.party;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CreatePartyUseCase;
import com.mandi.application.port.in.DeactivatePartyUseCase;
import com.mandi.application.port.in.FindSameMobileUseCase;
import com.mandi.application.port.in.GetPartyUseCase;
import com.mandi.application.port.in.ListPartiesUseCase;
import com.mandi.application.port.in.ReactivatePartyUseCase;
import com.mandi.application.port.in.UpdatePartyUseCase;
import com.mandi.application.port.in.dto.CreatePartyCommand;
import com.mandi.application.port.in.dto.PartiesQuery;
import com.mandi.application.port.in.dto.PartyCommand;
import com.mandi.application.port.in.dto.PartyDetailsCommand;
import com.mandi.application.port.in.dto.PartyListResult;
import com.mandi.application.port.in.dto.PartyQuery;
import com.mandi.application.port.in.dto.PartyResult;
import com.mandi.application.port.in.dto.SameMobileQuery;
import com.mandi.application.port.in.dto.SameMobileResult;
import com.mandi.application.port.in.dto.UpdatePartyCommand;
import com.mandi.application.port.out.PartyBalanceView;
import com.mandi.application.port.out.PartyRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.parties.Party;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.PartyType;
import com.mandi.domain.enums.Permission;
import com.mandi.domain.policy.MobileNumber;

/**
 * Farmers and clients (PRD 7). Seeing, adding and editing, and deactivating are separate
 * permissions for farmers and for clients (docs/permissions-plan.md).
 *
 * <p>Rules (db/migration/V1_04__parties.sql): records are per firm; only the name is required; the same
 * mobile number on two records is allowed (families share a phone; the screen warns, PRD 7.3);
 * nothing is deleted, a party is deactivated (PRD 7.5), and not while it has a balance, so a
 * farmer the firm owes never disappears from the payment screen. Names need not be unique: two
 * farmers called Gurpreet Singh are normal, the village tells them apart.
 *
 * <p>The balance and last activity come from the journal (Farmer payable / Client receivable
 * lines carrying the party), so they are right as soon as purchases, sales and payments post.
 */
@Service
class PartyService implements ListPartiesUseCase, GetPartyUseCase, CreatePartyUseCase, UpdatePartyUseCase,
        DeactivatePartyUseCase, ReactivatePartyUseCase, FindSameMobileUseCase {

    private static final String ENTITY = "party";
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final PartyRepositoryPort parties;
    private final FirmAccess access;
    private final AuditRecorder audit;

    PartyService(PartyRepositoryPort parties, FirmAccess access, AuditRecorder audit) {
        this.parties = parties;
        this.access = access;
        this.audit = audit;
    }

    @Override
    @Transactional(readOnly = true)
    public PartyListResult list(PartiesQuery query) {
        FirmAccess.Member member = access.requireAny(query.firmId(), query.actorUserId(), listedFor(query.type()));
        boolean showBalances = member.canAny(balanceFor(query.type()));
        Map<Long, PartyBalanceView> balances = parties.findBalances(query.firmId()).stream()
                .collect(Collectors.toMap(PartyBalanceView::partyId, Function.identity()));
        return new PartyListResult(parties.findAll(query.firmId(), query.type()).stream()
                .map(p -> toResult(p, balances.get(p.getId())))
                .map(r -> showBalances ? r : r.withoutBalance())
                .toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PartyResult get(PartyQuery query) {
        access.require(query.firmId(), query.actorUserId(), view(query.type()));
        return withBalance(load(query.firmId(), query.type(), query.partyId()));
    }

    @Override
    @Transactional
    public PartyResult create(CreatePartyCommand command) {
        Long firmId = command.firmId();
        access.require(firmId, command.actorUserId(), edit(command.type()));
        Details details = valid(command.details());

        Party party = new Party();
        party.setFirmId(firmId);
        party.setPartyType(command.type());
        details.applyTo(party);
        party.setCreatedBy(command.actorUserId());
        party = parties.save(party);

        audit.record(firmId, command.actorUserId(), ENTITY, party.getId(), AuditAction.CREATE, null,
                withType(command.type(), details.asMap()), null);
        return toResult(party, null);
    }

    @Override
    @Transactional
    public PartyResult update(UpdatePartyCommand command) {
        Long firmId = command.firmId();
        access.require(firmId, command.actorUserId(), edit(command.type()));
        Party party = load(firmId, command.type(), command.partyId());
        Details details = valid(command.details());

        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        Map<String, Object> was = Details.of(party).asMap();
        details.asMap().forEach((field, value) -> {
            if (!Objects.equals(was.get(field), value)) {
                before.put(field, was.get(field));
                after.put(field, value);
            }
        });
        if (!after.isEmpty()) {
            details.applyTo(party);
            party.setUpdatedBy(command.actorUserId());
            party = parties.save(party);
            audit.record(firmId, command.actorUserId(), ENTITY, party.getId(), AuditAction.UPDATE, before, after, null);
        }
        return withBalance(party);
    }

    @Override
    @Transactional
    public PartyResult deactivate(PartyCommand command) {
        Long firmId = command.firmId();
        access.require(firmId, command.actorUserId(), deactivate(command.type()));
        // Locked: a payment or purchase posting to this party waits, then sees it inactive.
        Party party = parties.findForUpdate(firmId, command.type(), command.partyId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
        if (!party.isActive()) {
            return withBalance(party);
        }
        Optional<PartyBalanceView> journal = parties.findBalance(firmId, party.getId());
        if (journal.isPresent() && journal.get().creditMinusDebit().signum() != 0) {
            throw ApiException.of(MandiErrorCode.PARTY_HAS_BALANCE);
        }
        return setActive(party, false, command.actorUserId());
    }

    @Override
    @Transactional
    public PartyResult reactivate(PartyCommand command) {
        Long firmId = command.firmId();
        access.require(firmId, command.actorUserId(), deactivate(command.type()));
        Party party = load(firmId, command.type(), command.partyId());
        if (party.isActive()) {
            return withBalance(party);
        }
        return setActive(party, true, command.actorUserId());
    }

    @Override
    @Transactional(readOnly = true)
    public SameMobileResult find(SameMobileQuery query) {
        Long firmId = query.firmId();
        access.requireAny(firmId, query.actorUserId(), Permission.FARMER_EDIT, Permission.CLIENT_EDIT);
        Optional<String> mobile = MobileNumber.normalise(query.mobile());
        if (mobile.isEmpty()) {
            return new SameMobileResult(List.of());
        }
        Long exceptId = null;
        if (query.exceptPartyId() != null) {
            exceptId = parties.find(firmId, PartyType.FARMER, query.exceptPartyId())
                    .or(() -> parties.find(firmId, PartyType.CLIENT, query.exceptPartyId()))
                    .map(Party::getId)
                    .orElse(null);
        }
        return new SameMobileResult(parties.findByMobile(firmId, mobile.get(), exceptId).stream()
                .map(p -> new SameMobileResult.Match(p.getPublicId(), p.getPartyType(), p.getName(), p.getVillageCity(),
                        p.isActive()))
                .toList());
    }

    // ---- permissions -----------------------------------------------------------

    private static Permission view(PartyType type) {
        return type == PartyType.FARMER ? Permission.FARMER_VIEW : Permission.CLIENT_VIEW;
    }

    private static Permission edit(PartyType type) {
        return type == PartyType.FARMER ? Permission.FARMER_EDIT : Permission.CLIENT_EDIT;
    }

    private static Permission deactivate(PartyType type) {
        return type == PartyType.FARMER ? Permission.FARMER_DEACTIVATE : Permission.CLIENT_DEACTIVATE;
    }

    /** Who may read the list: those who see the parties, and those whose entry screens choose one. */
    private static Permission[] listedFor(PartyType type) {
        return type == PartyType.FARMER
                ? new Permission[] {Permission.FARMER_VIEW, Permission.PURCHASE_DRAFT, Permission.PURCHASE_EDIT_OTHERS_DRAFTS,
                        Permission.FARMER_PAYMENT_RECORD, Permission.DEDUCTION_REQUEST, Permission.REPORT_PARTY_LEDGER,
                        Permission.SETTINGS_OPENING_BALANCES}
                : new Permission[] {Permission.CLIENT_VIEW, Permission.SALE_DRAFT, Permission.SALE_EDIT_OTHERS_DRAFTS,
                        Permission.CLIENT_RECEIPT_RECORD, Permission.REPORT_PARTY_LEDGER,
                        Permission.SETTINGS_OPENING_BALANCES};
    }

    /** Of those, who also sees each party's balance and last activity. */
    private static Permission[] balanceFor(PartyType type) {
        return type == PartyType.FARMER
                ? new Permission[] {Permission.FARMER_VIEW, Permission.FARMER_PAYMENT_RECORD, Permission.REPORT_PARTY_LEDGER}
                : new Permission[] {Permission.CLIENT_VIEW, Permission.CLIENT_RECEIPT_RECORD, Permission.REPORT_PARTY_LEDGER};
    }

    private PartyResult setActive(Party party, boolean active, Long actor) {
        party.setActive(active);
        party.setUpdatedBy(actor);
        Party saved = parties.save(party);
        audit.record(saved.getFirmId(), actor, ENTITY, saved.getId(), AuditAction.UPDATE,
                Map.of("isActive", !active), Map.of("isActive", active), null);
        return withBalance(saved);
    }

    private Party load(Long firmId, PartyType type, UUID partyId) {
        return parties.find(firmId, type, partyId).orElseThrow(() -> ApiException.of(MandiErrorCode.PARTY_NOT_FOUND));
    }

    private PartyResult withBalance(Party party) {
        return toResult(party, parties.findBalance(party.getFirmId(), party.getId()).orElse(null));
    }

    private static PartyResult toResult(Party p, PartyBalanceView journal) {
        BigDecimal creditMinusDebit = journal == null ? BigDecimal.ZERO : journal.creditMinusDebit();
        // Farmer payable is a liability (credit raises it); client receivable is an asset (debit raises it).
        BigDecimal balance = p.getPartyType() == PartyType.FARMER ? creditMinusDebit : creditMinusDebit.negate();
        return new PartyResult(p.getPublicId(), p.getPartyType(), p.getName(), p.getMobile(), p.getEmail(),
                p.getVillageCity(), p.getAddress(), p.getDistrict(), p.getState(), p.getNotes(), p.isActive(),
                balance.setScale(2), journal == null ? null : journal.lastEntryOn(), p.getCreatedAt());
    }

    private static Map<String, Object> withType(PartyType type, Map<String, Object> details) {
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("type", type.name().toLowerCase());
        all.putAll(details);
        return all;
    }

    /** The request DTO checks lengths; this checks what a length cannot. */
    private static Details valid(PartyDetailsCommand in) {
        List<FieldViolation> problems = new ArrayList<>();
        String name = in.name() == null ? "" : in.name().strip().replaceAll("\\s+", " ");
        if (name.isEmpty()) {
            problems.add(new FieldViolation("name", FieldErrorCode.REQUIRED, "Enter the name."));
        }
        String mobile = null;
        if (in.mobile() != null && !in.mobile().isBlank()) {
            mobile = MobileNumber.normalise(in.mobile()).orElse(null);
            if (mobile == null) {
                problems.add(new FieldViolation("mobile", FieldErrorCode.INVALID_FORMAT,
                        "Enter a 10-digit Indian mobile number, or leave it empty."));
            }
        }
        String email = blankToNull(in.email());
        if (email != null && !EMAIL.matcher(email).matches()) {
            problems.add(new FieldViolation("email", FieldErrorCode.INVALID_FORMAT, "Enter a valid email address, or leave it empty."));
        }
        if (!problems.isEmpty()) {
            throw ApiException.invalid(problems);
        }
        return new Details(name, mobile, email, oneLine(in.villageCity()), blankToNull(in.address()),
                oneLine(in.district()), oneLine(in.state()), blankToNull(in.notes()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    /** Village, district and state: spaces tidied, so the village filter groups them. */
    private static String oneLine(String value) {
        String v = blankToNull(value);
        return v == null ? null : v.replaceAll("\\s+", " ");
    }

    /** The editable fields, cleaned. */
    private record Details(String name, String mobile, String email, String villageCity, String address,
                           String district, String state, String notes) {

        static Details of(Party p) {
            return new Details(p.getName(), p.getMobile(), p.getEmail(), p.getVillageCity(), p.getAddress(),
                    p.getDistrict(), p.getState(), p.getNotes());
        }

        void applyTo(Party p) {
            p.setName(name);
            p.setMobile(mobile);
            p.setEmail(email);
            p.setVillageCity(villageCity);
            p.setAddress(address);
            p.setDistrict(district);
            p.setState(state);
            p.setNotes(notes);
        }

        Map<String, Object> asMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", name);
            m.put("mobile", mobile);
            m.put("email", email);
            m.put("villageCity", villageCity);
            m.put("address", address);
            m.put("district", district);
            m.put("state", state);
            m.put("notes", notes);
            return m;
        }
    }
}
