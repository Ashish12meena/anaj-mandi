package com.mandi.api.v1.masters.dto.response;

import java.util.UUID;

/** A supported mandi in the "Create firm" picker; {@code appDefault} marks the one used when none is chosen. */
public record MandiResponse(UUID id, String nameEn, String nameHi, String district, String state, boolean appDefault) {
}
