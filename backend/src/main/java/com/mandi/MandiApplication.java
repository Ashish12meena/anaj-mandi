package com.mandi;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Grain Trading &amp; Mandi Firm Management System - backend.
 *
 * <p>One application (modular monolith). Each direct sub-package of
 * {@code com.mandi} is a module (identity, firm, purchase, ...); module
 * boundaries are checked by {@code ModularityTests}.
 */
@SpringBootApplication
public class MandiApplication {

    public static void main(String[] args) {
        // System timestamps are handled in UTC; business dates use Asia/Kolkata
        // explicitly (see app.business-time-zone).
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(MandiApplication.class, args);
    }
}
