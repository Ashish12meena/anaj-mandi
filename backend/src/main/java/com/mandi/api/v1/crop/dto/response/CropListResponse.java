package com.mandi.api.v1.crop.dto.response;

import java.util.List;

/** @param crops active first, then by English name */
public record CropListResponse(List<CropResponse> crops) {
}
