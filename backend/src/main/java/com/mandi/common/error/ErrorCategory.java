package com.mandi.common.error;

/** Who caused a failure. Drives logging level and whether the detail may reach the client. */
public enum ErrorCategory {
    /** The request was wrong (bad body, invalid field). 4xx. */
    CLIENT,
    /** A business rule refused the request (locked period, confirmed record). 4xx. */
    BUSINESS,
    /** A service this backend calls failed (SMS provider). 5xx, fixed message. */
    EXTERNAL_SERVICE,
    /** A bug or infrastructure failure here. 5xx, fixed message, detail to the log only. */
    SYSTEM
}
