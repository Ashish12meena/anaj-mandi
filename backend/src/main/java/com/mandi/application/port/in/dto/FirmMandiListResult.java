package com.mandi.application.port.in.dto;

import java.util.List;

/**
 * The firm's mandis and the supported mandis it can still add (PRD 5.1).
 *
 * @param mandis    the default first, then by name
 * @param available active supported mandis the firm has not added, by name
 */
public record FirmMandiListResult(
        List<FirmMandiResult> mandis,
        List<SupportedMandiResult> available) {
}
