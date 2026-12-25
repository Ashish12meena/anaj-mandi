package com.mandi.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.mandi.domain.entity.masters.Mandi;

/**
 * Supported mandis as the platform administrator keeps them (db/migration/V1_03__masters.sql; PRD 4.8, 5.1).
 * Firms read mandis through {@link MandiRepositoryPort}; only administrators write them.
 */
public interface AdminMandiRepositoryPort {

    /** Every mandi, active first, then by English name. */
    List<AdminMandiView> findAll();

    Optional<AdminMandiView> findView(UUID publicId);

    /** Any mandi, active or not. */
    Optional<Mandi> find(UUID publicId);

    /** The app default mandi, if one is set (it is always active: mandis_default_active_ck). */
    Optional<Mandi> findAppDefault();

    /**
     * Saves and flushes: MANDI_NAME_TAKEN (index mandis_name_uq) if another request took the same
     * name, district and state first.
     */
    Mandi save(Mandi mandi);

    /** Another mandi (active or not) has this English name, district and state, ignoring case. */
    boolean nameTaken(String nameEn, String district, String state, Long exceptMandiId);
}
