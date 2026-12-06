package com.mandi.infrastructure.security;

import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;

import com.mandi.application.port.out.PasswordHasherPort;

/**
 * Argon2id (PRD 23), with Spring Security's recommended settings. Used for passwords and
 * OTP codes. The hash carries its own salt and settings, so they can be raised later
 * without breaking existing hashes.
 */
@Component
class Argon2PasswordHasher implements PasswordHasherPort {

    private final Argon2PasswordEncoder encoder = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();

    @Override
    public String hash(String raw) {
        return encoder.encode(raw);
    }

    @Override
    public boolean matches(String raw, String hash) {
        return raw != null && hash != null && encoder.matches(raw, hash);
    }
}
