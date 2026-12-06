package com.mandi.api.v1.firm.dto.response;

import java.util.UUID;

/** The new firm; it is now the active firm. */
public record FirmResponse(UUID id, String name, String mandiNameEn, String mandiNameHi) {
}
