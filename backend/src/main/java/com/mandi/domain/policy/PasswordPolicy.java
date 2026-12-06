package com.mandi.domain.policy;

/** Passwords: at least 8 characters (PRD 4.1). The upper limit only stops absurd inputs. */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 128;

    private PasswordPolicy() {
    }

    public static boolean isTooShort(String password) {
        return password == null || password.codePointCount(0, password.length()) < MIN_LENGTH;
    }

    public static boolean isTooLong(String password) {
        return password != null && password.codePointCount(0, password.length()) > MAX_LENGTH;
    }
}
