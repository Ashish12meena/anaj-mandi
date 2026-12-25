package com.mandi.api.v1.role.dto.request;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** @param permissions every ticked permission, e.g. {@code purchase.cancel} */
public record FirmRoleRequest(@NotBlank @Size(max = 60) String name, @NotNull @Size(max = 200) List<String> permissions) {
}
