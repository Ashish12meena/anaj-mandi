package com.mandi.application.port.in.dto;

/** What the start-up bootstrap did, for the log. */
public record BootstrapAdminResult(Outcome outcome) {

    public enum Outcome {
        /** No mobile configured. */
        OFF,
        /** An administrator exists already: nothing to do. */
        ADMIN_EXISTS,
        /** The mobile number is not a valid Indian mobile number. */
        INVALID_MOBILE,
        /** Nobody has registered with this number yet (register, then restart). */
        USER_NOT_REGISTERED,
        /** The user is now the first administrator. */
        CREATED
    }
}
