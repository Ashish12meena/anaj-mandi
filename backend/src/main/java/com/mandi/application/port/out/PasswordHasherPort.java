package com.mandi.application.port.out;

/** One-way hashes for passwords and OTP codes (Argon2, PRD 23). */
public interface PasswordHasherPort {

    String hash(String raw);

    boolean matches(String raw, String hash);
}
