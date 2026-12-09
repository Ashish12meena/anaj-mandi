package com.mandi.api.v1.stock.dto.request;

import jakarta.validation.constraints.Size;

/** Cancelling a stock transfer or adjustment: the reason is required. */
public record CancelStockRecordRequest(@Size(max = 500) String reason) {
}
