package com.mandi.api.v1.role.dto.response;

import java.util.List;

import com.mandi.domain.enums.Permission;

/** @param catalogue every permission there is, in the order the screens show them */
public record FirmRoleListResponse(List<FirmRoleResponse> roles, List<Item> catalogue) {

    /** @param requires the permission this one needs ("see" of its area), or null */
    public record Item(String key, Permission.Area area, String requires) {
    }
}
