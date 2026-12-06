package com.mandi.domain.policy;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Indian mobile numbers of users and firms (PRD 4.1; sql/v1 README section 7 decision 3).
 *
 * <p>Stored with the country code, {@code +919876543210}: one format for SMS and for the
 * unique check. People type numbers in many ways, so every input goes through
 * {@link #normalise(String)} before it is compared or saved.
 */
public final class MobileNumber {

    private static final Pattern ALLOWED_CHARACTERS = Pattern.compile("^[0-9+()\\-\\s]+$");
    private static final Pattern INDIAN_MOBILE = Pattern.compile("^[6-9][0-9]{9}$");

    private MobileNumber() {
    }

    /**
     * {@code "98765 43210"}, {@code "+91 98765-43210"}, {@code "098765 43210"} -> {@code "+919876543210"}.
     * Empty when the input is not an Indian mobile number (10 digits starting 6-9).
     */
    public static Optional<String> normalise(String input) {
        if (input == null || input.isBlank() || !ALLOWED_CHARACTERS.matcher(input.strip()).matches()) {
            return Optional.empty();
        }
        String digits = input.replaceAll("[^0-9]", "");
        if (digits.length() == 12 && digits.startsWith("91")) {
            digits = digits.substring(2);
        } else if (digits.length() == 11 && digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        return INDIAN_MOBILE.matcher(digits).matches() ? Optional.of("+91" + digits) : Optional.empty();
    }

    /** {@code "+919876543210" -> "+91 ******3210"}: enough to recognise, for "code sent to ...". */
    public static String masked(String normalised) {
        if (normalised == null || normalised.length() < 4) {
            return "";
        }
        return "+91 ******" + normalised.substring(normalised.length() - 4);
    }
}
