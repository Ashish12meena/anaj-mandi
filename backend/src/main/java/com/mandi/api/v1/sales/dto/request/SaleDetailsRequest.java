package com.mandi.api.v1.sales.dto.request;

import jakarta.validation.constraints.Size;

/** The record-only details of a confirmed sale; leave one out or blank to clear it. */
public record SaleDetailsRequest(@Size(max = 500) String vehicleNo, @Size(max = 500) String clientRef,
                                 @Size(max = 2000) String notes) {
}
