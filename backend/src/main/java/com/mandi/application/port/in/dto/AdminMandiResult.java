package com.mandi.application.port.in.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * A supported mandi in the admin area.
 *
 * @param publishedVersion      last published version of its standard settings (0 = never)
 * @param publishedAt           when it was published; null = never
 * @param hasUnpublishedChanges standard settings edited since the last publish
 * @param firmsUsing            firms that have the mandi
 */
public record AdminMandiResult(UUID id, String nameEn, String nameHi, String district, String state, boolean isActive,
                               boolean isAppDefault, int publishedVersion, Instant publishedAt,
                               boolean hasUnpublishedChanges, long purchaseCharges, long saleCharges, long firmsUsing) {
}
