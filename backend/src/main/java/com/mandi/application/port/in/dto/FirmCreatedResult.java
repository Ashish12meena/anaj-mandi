package com.mandi.application.port.in.dto;

import java.util.UUID;

/**
 * @param firmId internal id, for the session only
 * @param id     public id
 */
public record FirmCreatedResult(Long firmId, UUID id, String name, String mandiNameEn, String mandiNameHi) {
}
