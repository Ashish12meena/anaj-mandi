package com.mandi.application.port.in.dto;

import java.util.List;

/**
 * @param godowns  active first (the default first), then deactivated ones
 */
public record GodownListResult(List<GodownResult> godowns) {
}
