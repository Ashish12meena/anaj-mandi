package com.mandi.application.service.admin;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CreateMandiUseCase;
import com.mandi.application.port.in.GetAdminMandiUseCase;
import com.mandi.application.port.in.ListAdminMandisUseCase;
import com.mandi.application.port.in.SetAppDefaultMandiUseCase;
import com.mandi.application.port.in.SetMandiActiveUseCase;
import com.mandi.application.port.in.UpdateMandiUseCase;
import com.mandi.application.port.in.dto.AdminMandiDetailResult;
import com.mandi.application.port.in.dto.AdminMandiDetailResult.BagWeight;
import com.mandi.application.port.in.dto.AdminMandiDetailResult.Charge;
import com.mandi.application.port.in.dto.AdminMandiDetailResult.CropRef;
import com.mandi.application.port.in.dto.AdminMandiDetailResult.Rounding;
import com.mandi.application.port.in.dto.AdminMandiDetailResult.WeightRule;
import com.mandi.application.port.in.dto.AdminMandiQuery;
import com.mandi.application.port.in.dto.AdminMandiResult;
import com.mandi.application.port.in.dto.AdminQuery;
import com.mandi.application.port.in.dto.SaveMandiCommand;
import com.mandi.application.port.in.dto.SetAppDefaultMandiCommand;
import com.mandi.application.port.in.dto.SetMandiActiveCommand;
import com.mandi.application.port.out.AdminMandiRepositoryPort;
import com.mandi.application.port.out.AdminMandiView;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.MandiRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.masters.Mandi;
import com.mandi.domain.entity.masters.StandardChargeRule;
import com.mandi.domain.entity.masters.StandardCropDefault;
import com.mandi.domain.entity.masters.StandardRoundingRule;
import com.mandi.domain.entity.masters.StandardWeightDeductionRule;
import com.mandi.domain.enums.AuditAction;

/**
 * Supported mandis kept by the platform administrator (PRD 4.8, 5.1): the one list every firm
 * chooses from, and the app default mandi a new firm gets when it skips choosing.
 *
 * <p>A mandi's English name, district and state together are unique (mandis_name_uq, ignoring
 * case). A new mandi is active at once with no standard settings ("not set up"). Deactivating
 * stops new firms choosing it; firms that have it keep it. Exactly one app default, always active
 * and set up. Every change is in the platform audit log (firm_id null, admin_change).
 *
 * <p>Editing standard settings and publishing them come next (docs/plan.md, Platform admin area).
 */
@Service
class AdminMandiService implements ListAdminMandisUseCase, GetAdminMandiUseCase, CreateMandiUseCase, UpdateMandiUseCase,
        SetMandiActiveUseCase, SetAppDefaultMandiUseCase {

    private static final String ENTITY = "mandi";

    private final AdminMandiRepositoryPort mandis;
    private final MandiRepositoryPort standard;
    private final CropRepositoryPort crops;
    private final AdminAccess access;
    private final AuditRecorder audit;

    AdminMandiService(AdminMandiRepositoryPort mandis, MandiRepositoryPort standard, CropRepositoryPort crops,
                      AdminAccess access, AuditRecorder audit) {
        this.mandis = mandis;
        this.standard = standard;
        this.crops = crops;
        this.access = access;
        this.audit = audit;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminMandiResult> list(AdminQuery query) {
        access.requireAdmin(query.adminUserId());
        return mandis.findAll().stream().map(AdminMandiService::toResult).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AdminMandiDetailResult get(AdminMandiQuery query) {
        access.requireAdmin(query.adminUserId());
        Mandi mandi = find(query.mandiId());
        long id = mandi.getId();

        List<StandardChargeRule> charges = standard.findActiveChargeRules(id).stream()
                .sorted(Comparator.comparing((StandardChargeRule c) -> c.getAppliesTo().ordinal())
                        .thenComparing(c -> c.getSortOrder() == null ? 0 : c.getSortOrder())
                        .thenComparing(StandardChargeRule::getId))
                .toList();
        List<StandardWeightDeductionRule> weights = standard.findActiveWeightDeductionRules(id);
        List<StandardRoundingRule> roundings = standard.findActiveRoundingRules(id);
        List<StandardCropDefault> bags = standard.findActiveCropDefaults(id);

        Set<Long> cropIds = new HashSet<>();
        charges.forEach(c -> cropIds.add(c.getCropId()));
        weights.forEach(w -> cropIds.add(w.getCropId()));
        bags.forEach(b -> cropIds.add(b.getCropId()));
        cropIds.remove(null);
        Map<Long, CropRef> cropRefs = crops.findAllById(cropIds).stream()
                .collect(Collectors.toMap(Crop::getId, c -> new CropRef(c.getPublicId(), c.getNameEn(), c.getNameHi())));
        Function<Long, CropRef> crop = cropId -> cropId == null ? null : cropRefs.get(cropId);

        return new AdminMandiDetailResult(view(mandi), mandi.getAmountWeightBasis(), mandi.getPartBagMode(), mandi.getPartBagMinKg(),
                charges.stream().map(c -> new Charge(c.getPublicId(), c.getAppliesTo(), crop.apply(c.getCropId()), c.getNameEn(),
                        c.getNameHi(), c.getDescription(), c.getBasis(), c.getRate(), c.getTreatment(), c.getExpenseCategoryKey(),
                        c.isAutoApply(), c.getSortOrder() == null ? 0 : c.getSortOrder())).toList(),
                weights.stream().map(w -> new WeightRule(w.getPublicId(), crop.apply(w.getCropId()), w.getBasis(), w.getValue())).toList(),
                roundings.stream().map(r -> new Rounding(r.getPublicId(), r.getTarget(), r.getPrecision(), r.getMode())).toList(),
                bags.stream().map(b -> new BagWeight(b.getPublicId(), crop.apply(b.getCropId()), b.getBagWeightKg())).toList());
    }

    @Override
    @Transactional
    public AdminMandiResult create(SaveMandiCommand command) {
        Long actor = command.adminUserId();
        access.requireAdmin(actor);
        Details d = validDetails(command);
        if (mandis.nameTaken(d.nameEn(), d.district(), d.state(), null)) {
            throw ApiException.of(MandiErrorCode.MANDI_NAME_TAKEN);
        }
        Mandi mandi = new Mandi();
        mandi.setNameEn(d.nameEn());
        mandi.setNameHi(d.nameHi());
        mandi.setDistrict(d.district());
        mandi.setState(d.state());
        mandi.setCreatedBy(actor);
        mandi = mandis.save(mandi);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("nameEn", d.nameEn());
        after.put("nameHi", d.nameHi());
        after.put("district", d.district());
        after.put("state", d.state());
        audit.record(null, actor, ENTITY, mandi.getId(), AuditAction.ADMIN_CHANGE, null, after, null);
        return view(mandi);
    }

    @Override
    @Transactional
    public AdminMandiResult update(SaveMandiCommand command) {
        Long actor = command.adminUserId();
        access.requireAdmin(actor);
        Mandi mandi = find(command.mandiId());
        Details d = validDetails(command);

        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        change("nameEn", mandi.getNameEn(), d.nameEn(), before, after);
        change("nameHi", mandi.getNameHi(), d.nameHi(), before, after);
        change("district", mandi.getDistrict(), d.district(), before, after);
        change("state", mandi.getState(), d.state(), before, after);
        if (after.isEmpty()) {
            return view(mandi);
        }
        if (mandis.nameTaken(d.nameEn(), d.district(), d.state(), mandi.getId())) {
            throw ApiException.of(MandiErrorCode.MANDI_NAME_TAKEN);
        }
        mandi.setNameEn(d.nameEn());
        mandi.setNameHi(d.nameHi());
        mandi.setDistrict(d.district());
        mandi.setState(d.state());
        mandi.setUpdatedBy(actor);
        mandi = mandis.save(mandi);
        audit.record(null, actor, ENTITY, mandi.getId(), AuditAction.ADMIN_CHANGE, before, after, null);
        return view(mandi);
    }

    @Override
    @Transactional
    public AdminMandiResult setActive(SetMandiActiveCommand command) {
        Long actor = command.adminUserId();
        access.requireAdmin(actor);
        Mandi mandi = find(command.mandiId());
        if (mandi.isActive() == command.active()) {
            return view(mandi);
        }
        if (!command.active() && mandi.isAppDefault()) {
            throw ApiException.of(MandiErrorCode.MANDI_IS_APP_DEFAULT);
        }
        mandi.setActive(command.active());
        mandi.setUpdatedBy(actor);
        mandi = mandis.save(mandi);
        audit.record(null, actor, ENTITY, mandi.getId(), AuditAction.ADMIN_CHANGE,
                Map.of("isActive", !command.active()), Map.of("isActive", command.active()), null);
        return view(mandi);
    }

    @Override
    @Transactional
    public AdminMandiResult setAppDefault(SetAppDefaultMandiCommand command) {
        Long actor = command.adminUserId();
        access.requireAdmin(actor);
        Mandi mandi = find(command.mandiId());
        if (mandi.isAppDefault()) {
            return view(mandi);
        }
        if (!mandi.isActive()) {
            throw ApiException.of(MandiErrorCode.MANDI_INACTIVE);
        }
        if (standard.findActiveChargeRules(mandi.getId()).isEmpty()) {
            throw ApiException.of(MandiErrorCode.MANDI_NOT_SET_UP);
        }
        // One default at a time (mandis_one_app_default_uq): the old one is cleared and flushed first.
        mandis.findAppDefault().ifPresent(old -> {
            old.setAppDefault(false);
            old.setUpdatedBy(actor);
            mandis.save(old);
            audit.record(null, actor, ENTITY, old.getId(), AuditAction.ADMIN_CHANGE,
                    Map.of("isAppDefault", true), Map.of("isAppDefault", false), null);
        });
        mandi.setAppDefault(true);
        mandi.setUpdatedBy(actor);
        mandi = mandis.save(mandi);
        audit.record(null, actor, ENTITY, mandi.getId(), AuditAction.ADMIN_CHANGE,
                Map.of("isAppDefault", false), Map.of("isAppDefault", true), null);
        return view(mandi);
    }

    // ------------------------------------------------------------------ helpers

    private record Details(String nameEn, String nameHi, String district, String state) {
    }

    private static Details validDetails(SaveMandiCommand c) {
        List<FieldViolation> violations = new ArrayList<>();
        String nameEn = required("nameEn", c.nameEn(), "Enter the mandi name in English.", violations);
        String district = required("district", c.district(), "Enter the district.", violations);
        String state = required("state", c.state(), "Enter the state.", violations);
        if (!violations.isEmpty()) {
            throw ApiException.invalid(violations);
        }
        return new Details(nameEn, clean(c.nameHi()), district, state);
    }

    private static String required(String field, String value, String message, List<FieldViolation> violations) {
        String v = clean(value);
        if (v == null) {
            violations.add(new FieldViolation(field, FieldErrorCode.REQUIRED, message));
        }
        return v;
    }

    /** Trimmed, inner spaces collapsed; blank = null. */
    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip().replaceAll("\\s+", " ");
    }

    private static void change(String field, Object old, Object now, Map<String, Object> before, Map<String, Object> after) {
        if (!Objects.equals(old, now)) {
            before.put(field, old);
            after.put(field, now);
        }
    }

    private Mandi find(UUID mandiId) {
        if (mandiId == null) {
            throw ApiException.of(MandiErrorCode.MANDI_NOT_FOUND);
        }
        return mandis.find(mandiId).orElseThrow(() -> ApiException.of(MandiErrorCode.MANDI_NOT_FOUND));
    }

    private AdminMandiResult view(Mandi mandi) {
        return mandis.findView(mandi.getPublicId()).map(AdminMandiService::toResult)
                .orElseThrow(() -> ApiException.of(MandiErrorCode.MANDI_NOT_FOUND));
    }

    static AdminMandiResult toResult(AdminMandiView v) {
        Instant edited = v.editedAt();
        boolean unpublished = edited != null && (v.publishedAt() == null || edited.isAfter(v.publishedAt()));
        return new AdminMandiResult(v.publicId(), v.nameEn(), v.nameHi(), v.district(), v.state(), v.isActive(),
                v.isAppDefault(), v.publishedVersion(), v.publishedAt(), unpublished, v.purchaseCharges(), v.saleCharges(),
                v.firmsUsing());
    }
}
