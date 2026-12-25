package com.mandi.application.service.firm;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CreateGodownUseCase;
import com.mandi.application.port.in.DeactivateGodownUseCase;
import com.mandi.application.port.in.ListGodownsUseCase;
import com.mandi.application.port.in.ReactivateGodownUseCase;
import com.mandi.application.port.in.SetDefaultGodownUseCase;
import com.mandi.application.port.in.UpdateGodownUseCase;
import com.mandi.application.port.in.dto.CreateGodownCommand;
import com.mandi.application.port.in.dto.GodownCommand;
import com.mandi.application.port.in.dto.GodownListResult;
import com.mandi.application.port.in.dto.GodownResult;
import com.mandi.application.port.in.dto.GodownStockResult;
import com.mandi.application.port.in.dto.GodownsQuery;
import com.mandi.application.port.in.dto.UpdateGodownCommand;
import com.mandi.application.port.out.GodownRepositoryPort;
import com.mandi.application.port.out.GodownStockView;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.application.service.firm.FirmAccess.Member;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.firm.Godown;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.Permission;

/**
 * Godowns (PRD 11.1, guideline 8.11). Every member reads the godowns, for the entry screens;
 * what they hold needs STOCK_VIEW or REPORT_STOCK, and changing them SETTINGS_GODOWNS.
 *
 * <p>Rules: a firm always has exactly one default godown and it is active; a godown that holds
 * stock or is the default cannot be deactivated; names are unique in the firm ignoring case,
 * deactivated godowns included (reactivate one to use its name again). Nothing is deleted:
 * past purchases, sales and stock movements keep pointing at their godown.
 */
@Service
class GodownService implements ListGodownsUseCase, CreateGodownUseCase, UpdateGodownUseCase, SetDefaultGodownUseCase,
        DeactivateGodownUseCase, ReactivateGodownUseCase {

    private static final String ENTITY = "godown";

    private final GodownRepositoryPort godowns;
    private final FirmAccess access;
    private final AuditRecorder audit;
    private final Clock clock;

    GodownService(GodownRepositoryPort godowns, FirmAccess access, AuditRecorder audit, Clock clock) {
        this.godowns = godowns;
        this.access = access;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public GodownListResult list(GodownsQuery query) {
        Member member = access.member(query.firmId(), query.actorUserId());
        boolean seesStock = seesStock(member);
        Map<Long, List<GodownStockView>> stock = seesStock ? stockByGodown(query.firmId()) : Map.of();
        List<GodownResult> all = godowns.findAll(query.firmId()).stream()
                .map(g -> toResult(g, stock.getOrDefault(g.getId(), List.of()), seesStock))
                .toList();
        return new GodownListResult(all);
    }

    @Override
    @Transactional
    public GodownResult create(CreateGodownCommand command) {
        Long firmId = command.firmId();
        Member member = access.require(firmId, command.actorUserId(), Permission.SETTINGS_GODOWNS);
        String name = validName(command.name());
        requireFreeName(firmId, name, null);

        Godown godown = new Godown();
        godown.setFirmId(firmId);
        godown.setName(name);
        godown.setAddress(blankToNull(command.address()));
        godown.setCreatedBy(command.actorUserId());
        godown = godowns.save(godown);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("name", godown.getName());
        after.put("address", godown.getAddress());
        audit.record(firmId, command.actorUserId(), ENTITY, godown.getId(), AuditAction.CREATE, null, after, null);
        return toResult(godown, List.of(), seesStock(member));
    }

    @Override
    @Transactional
    public GodownResult update(UpdateGodownCommand command) {
        Long firmId = command.firmId();
        Member member = access.require(firmId, command.actorUserId(), Permission.SETTINGS_GODOWNS);
        Godown godown = load(firmId, command.godownId());
        String name = validName(command.name());
        String address = blankToNull(command.address());

        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        if (!name.equals(godown.getName())) {
            requireFreeName(firmId, name, godown.getId());
            before.put("name", godown.getName());
            after.put("name", name);
            godown.setName(name);
        }
        if (!Objects.equals(address, godown.getAddress())) {
            before.put("address", godown.getAddress());
            after.put("address", address);
            godown.setAddress(address);
        }
        if (!after.isEmpty()) {
            godown.setUpdatedBy(command.actorUserId());
            godown = godowns.save(godown);
            audit.record(firmId, command.actorUserId(), ENTITY, godown.getId(), AuditAction.UPDATE, before, after, null);
        }
        return withStock(godown, member);
    }

    @Override
    @Transactional
    public GodownResult setDefault(GodownCommand command) {
        Long firmId = command.firmId();
        Member member = access.require(firmId, command.actorUserId(), Permission.SETTINGS_GODOWNS);
        Godown godown = load(firmId, command.godownId());
        if (!godown.isActive()) {
            throw ApiException.of(MandiErrorCode.GODOWN_INACTIVE);
        }
        if (godown.isDefault()) {
            return withStock(godown, member);
        }
        Long id = godown.getId();
        godowns.makeDefault(firmId, id, command.actorUserId(), clock.instant());
        audit.record(firmId, command.actorUserId(), ENTITY, id, AuditAction.UPDATE,
                Map.of("isDefault", false), Map.of("isDefault", true), null);
        return withStock(load(firmId, command.godownId()), member);
    }

    @Override
    @Transactional
    public GodownResult deactivate(GodownCommand command) {
        Long firmId = command.firmId();
        Member member = access.require(firmId, command.actorUserId(), Permission.SETTINGS_GODOWNS);
        // Locked: a stock movement into this godown waits, then sees it inactive.
        Godown godown = godowns.findForUpdate(firmId, command.godownId())
                .orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
        if (!godown.isActive()) {
            return withStock(godown, member);
        }
        if (godown.isDefault()) {
            throw ApiException.of(MandiErrorCode.GODOWN_IS_DEFAULT);
        }
        if (godowns.holdsStock(firmId, godown.getId())) {
            throw ApiException.of(MandiErrorCode.GODOWN_HAS_STOCK);
        }
        return setActive(godown, false, command.actorUserId(), member);
    }

    @Override
    @Transactional
    public GodownResult reactivate(GodownCommand command) {
        Long firmId = command.firmId();
        Member member = access.require(firmId, command.actorUserId(), Permission.SETTINGS_GODOWNS);
        Godown godown = load(firmId, command.godownId());
        if (godown.isActive()) {
            return withStock(godown, member);
        }
        return setActive(godown, true, command.actorUserId(), member);
    }

    private GodownResult setActive(Godown godown, boolean active, Long actor, Member member) {
        godown.setActive(active);
        godown.setUpdatedBy(actor);
        Godown saved = godowns.save(godown);
        audit.record(saved.getFirmId(), actor, ENTITY, saved.getId(), AuditAction.UPDATE,
                Map.of("isActive", !active), Map.of("isActive", active), null);
        return withStock(saved, member);
    }

    private Godown load(Long firmId, UUID godownId) {
        return godowns.find(firmId, godownId).orElseThrow(() -> ApiException.of(MandiErrorCode.GODOWN_NOT_FOUND));
    }

    private void requireFreeName(Long firmId, String name, Long exceptId) {
        if (godowns.nameTaken(firmId, name, exceptId)) {
            throw ApiException.of(MandiErrorCode.GODOWN_NAME_TAKEN);
        }
    }

    private static boolean seesStock(Member member) {
        return member.canAny(Permission.STOCK_VIEW, Permission.REPORT_STOCK);
    }

    private GodownResult withStock(Godown godown, Member member) {
        if (!seesStock(member)) {
            return toResult(godown, List.of(), false);
        }
        return toResult(godown, stockByGodown(godown.getFirmId()).getOrDefault(godown.getId(), List.of()), true);
    }

    private Map<Long, List<GodownStockView>> stockByGodown(Long firmId) {
        return godowns.findStock(firmId).stream().collect(Collectors.groupingBy(GodownStockView::godownId));
    }

    private static GodownResult toResult(Godown g, List<GodownStockView> stock, boolean seesStock) {
        List<GodownStockResult> lines = stock.stream()
                .map(s -> new GodownStockResult(s.cropPublicId(), s.cropNameEn(), s.cropNameHi(), s.quantityKg(),
                        s.bagCount(), s.value()))
                .toList();
        BigDecimal value = !seesStock ? null : lines.stream().map(GodownStockResult::value).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new GodownResult(g.getPublicId(), g.getName(), g.getAddress(), g.isDefault(), g.isActive(), lines, value);
    }

    /** The request DTO checks lengths; a name of only spaces is caught here. */
    private static String validName(String name) {
        if (name == null || name.isBlank()) {
            throw ApiException.invalid(List.of(new FieldViolation("name", FieldErrorCode.REQUIRED, "Enter the godown name.")));
        }
        return name.strip().replaceAll("\\s+", " ");
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
