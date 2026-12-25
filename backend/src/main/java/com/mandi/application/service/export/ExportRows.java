package com.mandi.application.service.export;

import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;

/** How many rows one exported file may hold: over it the user chooses shorter dates; nothing is cut off silently. */
public final class ExportRows {

    public static final int MAX = 10_000;

    private ExportRows() {
    }

    /** @param matching every row the filters match, not only those read */
    public static void check(long matching) {
        if (matching > MAX) {
            throw ApiException.of(MandiErrorCode.EXPORT_TOO_LARGE);
        }
    }
}
