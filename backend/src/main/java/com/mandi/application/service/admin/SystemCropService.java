package com.mandi.application.service.admin;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mandi.application.port.in.CreateSystemCropUseCase;
import com.mandi.application.port.in.ListSystemCropsUseCase;
import com.mandi.application.port.in.SetSystemCropActiveUseCase;
import com.mandi.application.port.in.UpdateSystemCropUseCase;
import com.mandi.application.port.in.dto.AdminQuery;
import com.mandi.application.port.in.dto.SaveSystemCropCommand;
import com.mandi.application.port.in.dto.SetSystemCropActiveCommand;
import com.mandi.application.port.in.dto.SystemCropResult;
import com.mandi.application.port.out.CropRepositoryPort;
import com.mandi.application.service.audit.AuditRecorder;
import com.mandi.common.error.ApiException;
import com.mandi.common.error.FieldErrorCode;
import com.mandi.common.error.FieldViolation;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.domain.entity.masters.Crop;
import com.mandi.domain.enums.AuditAction;

/**
 * System crops (PRD 6, 4.8): the crops every firm sees, kept by the platform administrator.
 *
 * <p>Both names are required (bills are printed in Hindi too; crops_system_hindi_ck). English
 * names are unique among system crops, active or not, ignoring case (crops_system_name_uq).
 * Deactivating hides the crop from firms' new entries; nothing already recorded changes. Every
 * change is in the platform audit log (firm_id null, action admin_change).
 */
@Service
class SystemCropService implements ListSystemCropsUseCase, CreateSystemCropUseCase, UpdateSystemCropUseCase,
        SetSystemCropActiveUseCase {

    private static final String ENTITY = "crop";

    private final CropRepositoryPort crops;
    private final AdminAccess access;
    private final AuditRecorder audit;

    SystemCropService(CropRepositoryPort crops, AdminAccess access, AuditRecorder audit) {
        this.crops = crops;
        this.access = access;
        this.audit = audit;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SystemCropResult> list(AdminQuery query) {
        access.requireAdmin(query.adminUserId());
        return crops.findSystemCrops().stream().map(SystemCropService::toResult).toList();
    }

    @Override
    @Transactional
    public SystemCropResult create(SaveSystemCropCommand command) {
        Long actor = command.adminUserId();
        access.requireAdmin(actor);
        String nameEn = validName("nameEn", command.nameEn(), "Enter the crop name in English.");
        String nameHi = validName("nameHi", command.nameHi(), "Enter the crop name in Hindi.");
        requireFreeName(nameEn, null);

        Crop crop = new Crop();
        crop.setNameEn(nameEn);
        crop.setNameHi(nameHi);
        crop.setCreatedBy(actor);
        crop = crops.saveSystem(crop);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("nameEn", nameEn);
        after.put("nameHi", nameHi);
        audit.record(null, actor, ENTITY, crop.getId(), AuditAction.ADMIN_CHANGE, null, after, null);
        return toResult(crop);
    }

    @Override
    @Transactional
    public SystemCropResult update(SaveSystemCropCommand command) {
        Long actor = command.adminUserId();
        access.requireAdmin(actor);
        Crop crop = find(command);
        String nameEn = validName("nameEn", command.nameEn(), "Enter the crop name in English.");
        String nameHi = validName("nameHi", command.nameHi(), "Enter the crop name in Hindi.");

        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        if (!nameEn.equals(crop.getNameEn())) {
            requireFreeName(nameEn, crop.getId());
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
            crop = crops.saveSystem(crop);
            audit.record(null, actor, ENTITY, crop.getId(), AuditAction.ADMIN_CHANGE, before, after, null);
        }
        return toResult(crop);
    }

    @Override
    @Transactional
    public SystemCropResult setActive(SetSystemCropActiveCommand command) {
        Long actor = command.adminUserId();
        access.requireAdmin(actor);
        Crop crop = crops.findSystem(command.cropId()).orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
        if (crop.isActive() == command.active()) {
            return toResult(crop);
        }
        crop.setActive(command.active());
        crop.setUpdatedBy(actor);
        crop = crops.saveSystem(crop);
        audit.record(null, actor, ENTITY, crop.getId(), AuditAction.ADMIN_CHANGE,
                Map.of("isActive", !command.active()), Map.of("isActive", command.active()), null);
        return toResult(crop);
    }

    private Crop find(SaveSystemCropCommand command) {
        if (command.cropId() == null) {
            throw ApiException.of(MandiErrorCode.CROP_NOT_FOUND);
        }
        return crops.findSystem(command.cropId()).orElseThrow(() -> ApiException.of(MandiErrorCode.CROP_NOT_FOUND));
    }

    private void requireFreeName(String nameEn, Long exceptId) {
        if (crops.systemNameTaken(nameEn, exceptId)) {
            throw ApiException.of(MandiErrorCode.CROP_NAME_TAKEN);
        }
    }

    private static SystemCropResult toResult(Crop c) {
        return new SystemCropResult(c.getPublicId(), c.getNameEn(), c.getNameHi(), c.isActive());
    }

    /** Trimmed, inner spaces collapsed; 422 REQUIRED when empty. */
    private static String validName(String field, String name, String message) {
        if (name == null || name.isBlank()) {
            throw ApiException.invalid(List.of(new FieldViolation(field, FieldErrorCode.REQUIRED, message)));
        }
        return name.strip().replaceAll("\\s+", " ");
    }
}
