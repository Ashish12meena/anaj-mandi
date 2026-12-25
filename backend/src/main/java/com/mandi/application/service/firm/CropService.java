package com.mandi.application.service.firm;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CreateCropUseCase;
import com.mandi.application.port.in.DeactivateCropUseCase;
import com.mandi.application.port.in.ListCropsUseCase;
import com.mandi.application.port.in.ReactivateCropUseCase;
import com.mandi.application.port.in.SetCropBagWeightUseCase;
import com.mandi.application.port.in.UpdateCropUseCase;
import com.mandi.application.port.in.dto.CreateCropCommand;
import com.mandi.application.port.in.dto.CropCommand;
import com.mandi.application.port.in.dto.CropListResult;
import com.mandi.application.port.in.dto.CropResult;
import com.mandi.application.port.in.dto.CropsQuery;
import com.mandi.application.port.in.dto.SetCropBagWeightCommand;
import com.mandi.application.port.in.dto.UpdateCropCommand;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.port.out.CropView;
import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.entity.settings.FirmCropDefault;
import com.mandi.domain.enums.AuditAction;
import com.mandi.domain.enums.Permission;

/**
 * Crops as a firm uses them (PRD 6, 5.7). System crops belong to the platform: a firm sees the
 * active ones, cannot rename or deactivate them, but sets its own bag weight for them. A firm's
 * own crops are visible only to it; the owner adds, renames, deactivates and reactivates them.
 *
 * <p>English names are unique across the active system crops and the firm's own crops, ignoring
 * case, so a picker never shows two "Wheat". The firm bag weight is a calculation setting:
 * changing it bumps {@code firms.settings_changed_at} (db/migration/V1_06__settings.sql).
 */
@Service
class CropService implements ListCropsUseCase, CreateCropUseCase, UpdateCropUseCase, SetCropBagWeightUseCase,
        DeactivateCropUseCase, ReactivateCropUseCase {

    private static final String ENTITY = "crop";
    private static final BigDecimal MAX_BAG_KG = new BigDecimal("1000");

    private final CropRepositoryPort crops;
    private final FirmRepositoryPort firms;
    private final FirmAccess access;
    private final AuditRecorder audit;
    private final Clock clock;

    CropService(CropRepositoryPort crops, FirmRepositoryPort firms, FirmAccess access, AuditRecorder audit, Clock clock) {
        this.crops = crops;
        this.firms = firms;
        this.access = access;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public CropListResult list(CropsQuery query) {
        access.roleOf(query.firmId(), query.actorUserId());
        return new CropListResult(crops.findForFirm(query.firmId()).stream().map(CropService::toResult).toList());
    }

    @Override
    @Transactional
    public CropResult create(CreateCropCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        access.require(firmId, actor, Permission.SETTINGS_CROPS);
        String nameEn = validName(command.nameEn());
        BigDecimal bagWeight = validBagWeight(command.bagWeightKg());
        requireFreeName(firmId, nameEn, null);

        Crop crop = new Crop();
        crop.setFirmId(firmId);
        crop.setNameEn(nameEn);
        crop.setNameHi(blankToNull(command.nameHi()));
        crop.setCreatedBy(actor);
        crop = crops.save(crop);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("nameEn", crop.getNameEn());
        after.put("nameHi", crop.getNameHi());
        if (bagWeight != null) {
            FirmCropDefault row = new FirmCropDefault();
            row.setFirmId(firmId);
            row.setCropId(crop.getId());
            row.setBagWeightKg(bagWeight);
            row.setCreatedBy(actor);
            crops.saveBagWeight(row);
            after.put("bagWeightKg", bagWeight.toPlainString());
            settingsChanged(firmId);
        }
        audit.record(firmId, actor, ENTITY, crop.getId(), AuditAction.CREATE, null, after, null);
        return reload(firmId, crop.getPublicId());
    }

    @Override
    @Transactional
    public CropResult update(UpdateCropCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        access.require(firmId, actor, Permission.SETTINGS_CROPS);
        Crop crop = own(firmId, command.cropId());
        String nameEn = validName(command.nameEn());
        String nameHi = blankToNull(command.nameHi());

        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        if (!nameEn.equals(crop.getNameEn())) {
            requireFreeName(firmId, nameEn, crop.getId());
            before.put("nameEn", crop.getNameEn());
            after.put("nameEn", nameEn);
            crop.setNameEn(nameEn);
        }
        if (!Objects.equals(nameHi, crop.getNameHi())) {
            before.put("nameHi", crop.getNameHi());
            after.put("nameHi", nameHi);
            crop.setNameHi(nameHi);
        }
        if (!after.isEmpty()) {
            crop.setUpdatedBy(actor);
            crops.save(crop);
            audit.record(firmId, actor, ENTITY, crop.getId(), AuditAction.UPDATE, before, after, null);
        }
        return reload(firmId, command.cropId());
    }

    @Override
    @Transactional
    public CropResult setBagWeight(SetCropBagWeightCommand command) {
        Long firmId = command.firmId();
        Long actor = command.actorUserId();
        access.require(firmId, actor, Permission.SETTINGS_CROPS);
        CropView crop = visible(firmId, command.cropId());
        BigDecimal weight = validBagWeight(command.bagWeightKg());
        BigDecimal current = crop.bagWeightKg();
        if (weight == null ? current == null : current != null && weight.compareTo(current) == 0) {
            return toResult(crop);
        }

        FirmCropDefault row = crops.findBagWeight(firmId, crop.cropId()).orElse(null);
        if (weight == null) {
            crops.deleteBagWeight(row);
        } else if (row == null) {
            row = new FirmCropDefault();
            row.setFirmId(firmId);
            row.setCropId(crop.cropId());
            row.setBagWeightKg(weight);
            row.setCreatedBy(actor);
            crops.saveBagWeight(row);
        } else {
            row.setBagWeightKg(weight);
            row.setUpdatedBy(actor);
            crops.saveBagWeight(row);
        }
        settingsChanged(firmId);
        Map<String, Object> before = new LinkedHashMap<>();
        before.put("bagWeightKg", current == null ? null : current.toPlainString());
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("bagWeightKg", weight == null ? null : weight.toPlainString());
        audit.record(firmId, actor, ENTITY, crop.cropId(), AuditAction.UPDATE, before, after, null);
        return reload(firmId, command.cropId());
    }

    @Override
    @Transactional
    public CropResult deactivate(CropCommand command) {
        Long firmId = command.firmId();
        access.require(firmId, command.actorUserId(), Permission.SETTINGS_CROPS);
        Crop crop = own(firmId, command.cropId());
        if (!crop.isActive()) {
            return reload(firmId, command.cropId());
        }
        if (crops.inStock(firmId, crop.getId())) {
            throw ApiException.of(MandiErrorCode.CROP_HAS_STOCK);
        }
        return setActive(crop, false, command.actorUserId());
    }

    @Override
    @Transactional
    public CropResult reactivate(CropCommand command) {
        Long firmId = command.firmId();
        access.require(firmId, command.actorUserId(), Permission.SETTINGS_CROPS);
        Crop crop = own(firmId, command.cropId());
        if (crop.isActive()) {
            return reload(firmId, command.cropId());
        }
        // A system crop may have taken the name meanwhile.
        requireFreeName(firmId, crop.getNameEn(), crop.getId());
        return setActive(crop, true, command.actorUserId());
    }

    private CropResult setActive(Crop crop, boolean active, Long actor) {
        crop.setActive(active);
        crop.setUpdatedBy(actor);
        crops.save(crop);
        audit.record(crop.getFirmId(), actor, ENTITY, crop.getId(), AuditAction.UPDATE,
                Map.of("isActive", !active), Map.of("isActive", active), null);
        return reload(crop.getFirmId(), crop.getPublicId());
    }

    /** One of the firm's own crops; a system crop gets CROP_IS_SYSTEM, anything else CROP_NOT_FOUND. */
    private Crop own(Long firmId, UUID cropId) {
        CropView view = visible(firmId, cropId);
        if (view.isSystem()) {
            throw ApiException.of(MandiErrorCode.CROP_IS_SYSTEM);
        }
        return crops.findOwn(firmId, view.cropId()).orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
    }

    private CropView visible(Long firmId, UUID cropId) {
        return crops.findForFirm(firmId, cropId).orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
    }

    private CropResult reload(Long firmId, UUID cropId) {
        return toResult(visible(firmId, cropId));
    }

    private void requireFreeName(Long firmId, String nameEn, Long exceptId) {
        if (crops.nameTaken(firmId, nameEn, exceptId)) {
            throw ApiException.of(MandiErrorCode.CROP_NAME_TAKEN);
        }
    }

    private void settingsChanged(Long firmId) {
        firms.findFirm(firmId).ifPresent(f -> f.setSettingsChangedAt(clock.instant()));
    }

    private static CropResult toResult(CropView c) {
        return new CropResult(c.publicId(), c.nameEn(), c.nameHi(), c.isSystem(), c.isActive(), c.bagWeightKg());
    }

    private static String validName(String name) {
        if (name == null || name.isBlank()) {
            throw ApiException.invalid(List.of(new FieldViolation("nameEn", FieldErrorCode.REQUIRED, "Enter the crop name.")));
        }
        return name.strip().replaceAll("\\s+", " ");
    }

    /** null stays null (no default); otherwise above 0, at most 1000 kg, at most 3 decimals. */
    private static BigDecimal validBagWeight(BigDecimal kg) {
        if (kg == null) {
            return null;
        }
        if (kg.signum() <= 0 || kg.compareTo(MAX_BAG_KG) > 0 || kg.stripTrailingZeros().scale() > 3) {
            throw ApiException.invalid(List.of(new FieldViolation("bagWeightKg", FieldErrorCode.INVALID_FORMAT,
                    "Bag weight is more than 0 and at most 1000 kg, with up to 3 decimals.")));
        }
        return kg.stripTrailingZeros().scale() < 0 ? kg.setScale(0) : kg.stripTrailingZeros();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
