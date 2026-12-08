package com.mandi.api.v1.purchase.dto.request;

import jakarta.validation.constraints.Size;

/** The record-only details of a confirmed purchase; leave one out or blank to clear it. */
public record PurchaseDetailsRequest(@Size(max = 500) String variety, @Size(max = 500) String qualityNote,
                                     @Size(max = 500) String lotRef, @Size(max = 500) String vehicleNo,
                                     @Size(max = 500) String weighmentRef, @Size(max = 2000) String notes) {
}
