package com.mandi.application.port.out;

import java.util.UUID;

/**
 * One mandi a firm works in (firm_mandis joined to mandis). firm_mandis has no public id of its
 * own: on the wire the firm's mandi is the mandi's public id (one row per firm and mandi).
 */
public record FirmMandiView(Long firmMandiId, UUID mandiPublicId, String nameEn, String nameHi, boolean isDefault) {
}
