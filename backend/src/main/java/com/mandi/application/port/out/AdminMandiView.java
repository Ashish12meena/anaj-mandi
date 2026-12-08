package com.mandi.application.port.out;

import java.time.Instant;
import java.util.UUID;

/**
 * A supported mandi as the platform administrator lists it (PRD 4.8, 5.1).
 *
 * @param publishedVersion last published version of the standard settings (0 = never)
 * @param editedAt         last edit to any standard setting; later than publishedAt = unpublished changes
 * @param purchaseCharges  active standard purchase charges
 * @param saleCharges      active standard sale charges
 * @param firmsUsing       firms that have the mandi (active in the firm)
 */
public record AdminMandiView(Long id, UUID publicId, String nameEn, String nameHi, String district, String state,
                             boolean isActive, boolean isAppDefault, int publishedVersion, Instant publishedAt,
                             Instant editedAt, long purchaseCharges, long saleCharges, long firmsUsing) {
}
