package com.mandi.application.port.in.dto;

import java.util.List;

/** @param crops active first, then by English name */
public record CropListResult(List<CropResult> crops) {
}
