package com.mandi.api.v1.admin.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * A supported mandi in the admin area.
 *
 * @param publishedVersion      last published version of its standard settings (0 = never)
 * @param publishedAt           null = never published
 * @param hasUnpublishedChanges standard settings edited since the last publish
 */
public record AdminMandiResponse(UUID id, String nameEn, String nameHi, String district, String state, boolean isActive,
                                 boolean isAppDefault, int publishedVersion, Instant publishedAt,
                                 boolean hasUnpublishedChanges, long purchaseCharges, long saleCharges, long firmsUsing) {
}
