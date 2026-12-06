package com.mandi.application.service.firm;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.GetFirmSettingsUseCase;
import com.mandi.application.port.in.UpdateFirmPreferencesUseCase;
import com.mandi.application.port.in.UpdateFirmProfileUseCase;
import com.mandi.application.port.in.dto.DocumentNumberResult;
import com.mandi.application.port.in.dto.FirmMandiOptionResult;
import com.mandi.application.port.in.dto.FirmSettingsQuery;
import com.mandi.application.port.in.dto.FirmSettingsResult;
import com.mandi.application.port.in.dto.GodownOptionResult;
import com.mandi.application.port.in.dto.UpdateFirmPreferencesCommand;
import com.mandi.application.port.in.dto.UpdateFirmProfileCommand;
import com.mandi.application.port.out.FirmMandiView;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.FirmSettingsRepositoryPort;
import com.mandi.application.port.out.PurchaseRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.DocumentSequence;
import com.mandi.domain.entity.firm.Firm;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.DocumentType;
import com.mandi.domain.enums.MembershipRole;
import com.mandi.domain.enums.StockReceiptMode;
import com.mandi.domain.policy.BusinessCalendar;
import com.mandi.domain.policy.DocumentNumbering;
import com.mandi.domain.policy.MobileNumber;
import com.mandi.infrastructure.config.properties.AppProperties;

/**
 * Firm profile and settings (PRD 4.2-4.3, 11.2, 18). Every member can read them; only an owner
 * can change them (PRD 4.6). The go-live date is fixed at creation, the financial year always
 * starts in April, and the lock date has its own screen (PRD 20.4).
 */
@Service
class FirmSettingsService implements GetFirmSettingsUseCase, UpdateFirmProfileUseCase, UpdateFirmPreferencesUseCase {

    private static final String ENTITY = "firm";

    private final FirmRepositoryPort firms;
    private final FirmSettingsRepositoryPort settings;
    private final PurchaseRepositoryPort purchases;
    private final AuditRecorder audit;
    private final AppProperties properties;
    private final Clock clock;

    FirmSettingsService(FirmRepositoryPort firms, FirmSettingsRepositoryPort settings, PurchaseRepositoryPort purchases,
                        AuditRecorder audit, AppProperties properties, Clock clock) {
        this.firms = firms;
        this.settings = settings;
        this.purchases = purchases;
        this.audit = audit;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public FirmSettingsResult get(FirmSettingsQuery query) {
        MembershipRole role = roleOf(query.firmId(), query.actorUserId());
        return read(query.firmId(), role);
    }

    @Override
    @Transactional
    public FirmSettingsResult update(UpdateFirmProfileCommand command) {
        requireOwner(command.firmId(), command.actorUserId());
        String mobile = validate(command);
        Firm firm = loadFirm(command.firmId());

        Map<String, Object> before = profileOf(firm);
        firm.setName(command.name().strip());
        firm.setOwnerName(blankToNull(command.ownerName()));
        firm.setMobile(mobile);
        firm.setEmail(blankToNull(command.email()));
        firm.setAddress(blankToNull(command.address()));
        firm.setCity(blankToNull(command.city()));
        firm.setDistrict(blankToNull(command.district()));
        firm.setState(blankToNull(command.state()));
        firm.setPincode(blankToNull(command.pincode()));
        firm.setBusinessInfo(blankToNull(command.businessInfo()));
        Map<String, Object> after = profileOf(firm);

        recordChanges(firm, command.actorUserId(), before, after);
        return read(command.firmId(), MembershipRole.OWNER);
    }

    @Override
    @Transactional
    public FirmSettingsResult update(UpdateFirmPreferencesCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        requireOwner(firmId, actor);
        Firm firm = loadFirm(firmId);
        Instant now = clock.instant();
        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();

        StockReceiptMode mode = Objects.requireNonNull(command.stockReceiptMode(), "stockReceiptMode");
        if (mode != firm.getStockReceiptMode()) {
            // Purchases confirmed in on-receipt mode wait for their stock; switching back would
            // leave them with no way to receive it (PRD 11.2).
            if (mode == StockReceiptMode.ON_CONFIRM && purchases.countAwaitingStock(firmId) > 0) {
                throw ApiException.of(MandiErrorCode.STOCK_RECEIPT_MODE_IN_USE);
            }
            before.put("stockReceiptMode", firm.getStockReceiptMode().name());
            after.put("stockReceiptMode", mode.name());
            firm.setStockReceiptMode(mode);
        }

        if (command.defaultBillLanguage() != firm.getDefaultBillLanguage()) {
            before.put("defaultBillLanguage", firm.getDefaultBillLanguage().name());
            after.put("defaultBillLanguage", command.defaultBillLanguage().name());
            firm.setDefaultBillLanguage(Objects.requireNonNull(command.defaultBillLanguage(), "defaultBillLanguage"));
        }

        List<Godown> godowns = firms.findActiveGodowns(firmId);
        Godown godown = godowns.stream().filter(g -> g.getPublicId().equals(command.defaultGodownId())).findFirst()
                .orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
        Godown currentGodown = godowns.stream().filter(Godown::isDefault).findFirst().orElse(null);

        List<FirmMandiView> mandis = settings.findActiveFirmMandis(firmId);
        FirmMandiView mandi = mandis.stream().filter(m -> m.mandiPublicId().equals(command.defaultMandiId())).findFirst()
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MANDI_NOT_FOUND));
        FirmMandiView currentMandi = mandis.stream().filter(FirmMandiView::isDefault).findFirst().orElse(null);
        boolean mandiChanges = !mandi.equals(currentMandi);

        if (godown != currentGodown) {
            before.put("defaultGodown", currentGodown == null ? null : currentGodown.getName());
            after.put("defaultGodown", godown.getName());
        }
        if (mandiChanges) {
            before.put("defaultMandi", currentMandi == null ? null : currentMandi.nameEn());
            after.put("defaultMandi", mandi.nameEn());
            // The offline calculator reloads its rules when this moves (sql/v1/02_firm.sql).
            firm.setSettingsChangedAt(now);
        }
        if (!after.isEmpty()) {
            firm.setUpdatedBy(actor);
        }

        // The bulk updates below flush the firm first and detach everything; read() loads afresh.
        if (godown != currentGodown) {
            firms.makeDefaultGodown(firmId, godown.getId(), actor, now);
        }
        if (mandiChanges) {
            settings.makeDefaultFirmMandi(firmId, mandi.firmMandiId(), actor, now);
        }
        if (!after.isEmpty()) {
            audit.record(firmId, actor, ENTITY, firmId, AuditAction.UPDATE, before, after, null);
        }
        return read(firmId, MembershipRole.OWNER);
    }

    private FirmSettingsResult read(Long firmId, MembershipRole role) {
        Firm firm = loadFirm(firmId);
        LocalDate today = BusinessCalendar.today(clock.instant(), properties.businessTimeZone());
        String financialYear = BusinessCalendar.financialYearOf(today);

        List<GodownOptionResult> godowns = firms.findActiveGodowns(firmId).stream()
                .map(g -> new GodownOptionResult(g.getPublicId(), g.getName(), g.isDefault()))
                .toList();
        List<FirmMandiOptionResult> mandis = settings.findActiveFirmMandis(firmId).stream()
                .map(m -> new FirmMandiOptionResult(m.mandiPublicId(), m.nameEn(), m.nameHi(), m.isDefault()))
                .toList();
        Map<DocumentType, DocumentSequence> sequences = firms.findDocumentSequences(firmId, financialYear).stream()
                .collect(Collectors.toMap(DocumentSequence::getDocType, Function.identity()));
        List<DocumentNumberResult> numbering = new ArrayList<>();
        for (DocumentType type : DocumentType.values()) {
            DocumentSequence sequence = sequences.get(type);
            String prefix = sequence == null ? DocumentNumbering.defaultPrefix(type) : sequence.getPrefix();
            int next = sequence == null ? 1 : sequence.getNextNumber();
            numbering.add(new DocumentNumberResult(type, prefix, next, DocumentNumbering.format(prefix, financialYear, next)));
        }

        return new FirmSettingsResult(firm.getPublicId(), firm.getName(), firm.getOwnerName(), firm.getMobile(),
                firm.getEmail(), firm.getAddress(), firm.getCity(), firm.getDistrict(), firm.getState(),
                firm.getPincode(), firm.getBusinessInfo(), firm.getStockReceiptMode(), firm.getDefaultBillLanguage(),
                firm.getGoLiveDate(), firm.getFyStartMonth(), firm.getLockDate(), role, godowns, mandis,
                financialYear, numbering);
    }

    /** The reader's role; a firm the user is not an active member of does not exist for them. */
    private MembershipRole roleOf(Long firmId, Long userId) {
        if (firmId == null) {
            throw ApiException.of(MandiErrorCode.NO_ACTIVE_FIRM);
        }
        return firms.findActiveRole(firmId, userId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
    }

    private void requireOwner(Long firmId, Long userId) {
        if (roleOf(firmId, userId) != MembershipRole.OWNER) {
            throw ApiException.of(MandiErrorCode.OWNER_ONLY);
        }
    }

    private Firm loadFirm(Long firmId) {
        return firms.findFirm(firmId).orElseThrow(() -> ApiException.of(MandiErrorCode.FIRM_NOT_FOUND));
    }

    private void recordChanges(Firm firm, Long actor, Map<String, Object> before, Map<String, Object> after) {
        Map<String, Object> changedBefore = new LinkedHashMap<>();
        Map<String, Object> changedAfter = new LinkedHashMap<>();
        after.forEach((field, value) -> {
            if (!Objects.equals(before.get(field), value)) {
                changedBefore.put(field, before.get(field));
                changedAfter.put(field, value);
            }
        });
        if (changedAfter.isEmpty()) {
            return;
        }
        firm.setUpdatedBy(actor);
        audit.record(firm.getId(), actor, ENTITY, firm.getId(), AuditAction.UPDATE, changedBefore, changedAfter, null);
    }

    private static Map<String, Object> profileOf(Firm firm) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("name", firm.getName());
        values.put("ownerName", firm.getOwnerName());
        values.put("mobile", firm.getMobile());
        values.put("email", firm.getEmail());
        values.put("address", firm.getAddress());
        values.put("city", firm.getCity());
        values.put("district", firm.getDistrict());
        values.put("state", firm.getState());
        values.put("pincode", firm.getPincode());
        values.put("businessInfo", firm.getBusinessInfo());
        return values;
    }

    /** Returns the normalised firm mobile; the request DTO already checked lengths and formats. */
    private static String validate(UpdateFirmProfileCommand command) {
        List<FieldViolation> violations = new ArrayList<>();
        if (command.name() == null || command.name().isBlank()) {
            violations.add(new FieldViolation("name", FieldErrorCode.REQUIRED, "Firm name is required."));
        }
        String mobile = MobileNumber.normalise(command.mobile()).orElse(null);
        if (mobile == null) {
            violations.add(new FieldViolation("mobile", FieldErrorCode.INVALID_FORMAT, "Enter a 10-digit Indian mobile number."));
        }
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        return mobile;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
