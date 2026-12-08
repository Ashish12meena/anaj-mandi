package com.mandi.api.v1.purchase.dto.request;

import com.mandi.domain.enums.Language;
import com.mandi.domain.enums.PrintFormat;

/** @param language leave out = the firm's bill language; @param format leave out = A4 */
public record PrintPurchaseRequest(Language language, PrintFormat format) {
}
