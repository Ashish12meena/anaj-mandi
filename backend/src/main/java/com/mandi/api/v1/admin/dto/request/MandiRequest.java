package com.mandi.api.v1.admin.dto.request;

import jakarta.validation.constraints.Size;

/** A supported mandi's details. English name, district and state are required (checked by the use case). */
public record MandiRequest(
        @Size(max = 100) String nameEn,
        @Size(max = 100) String nameHi,
        @Size(max = 100) String district,
        @Size(max = 100) String state) {
}
