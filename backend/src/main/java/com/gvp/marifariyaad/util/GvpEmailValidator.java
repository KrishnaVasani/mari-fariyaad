package com.gvp.marifariyaad.util;

import java.util.regex.Pattern;

/**
 * Reusable validator that enforces the Gujarat Vidyapith official email domain.
 * <p>
 * Valid  : anything@gujaratvidyapith.org  (case-insensitive username, fixed domain)
 * Invalid: gmail, yahoo, outlook, .com, .co.in, other .org domains, etc.
 * <p>
 * No restriction is placed on the username part (before @).
 */
public final class GvpEmailValidator {

    public static final String DOMAIN = "gujaratvidyapith.org";

    /** Compiled pattern – reused across calls for efficiency. */
    private static final Pattern PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+\\-]+@gujaratvidyapith\\.org$",
                    Pattern.CASE_INSENSITIVE);

    public static final String ERROR_MESSAGE =
            "Please use your official Gujarat Vidyapith email address ending with @gujaratvidyapith.org.";

    private GvpEmailValidator() { /* utility class */ }

    /** Returns {@code true} when the email belongs to @gujaratvidyapith.org. */
    public static boolean isValid(String email) {
        if (email == null || email.isBlank()) return false;
        return PATTERN.matcher(email.trim()).matches();
    }

    /**
     * Throws {@link com.gvp.marifariyaad.exception.BadRequestException} when the
     * email does NOT belong to @gujaratvidyapith.org.
     * Import the exception lazily to avoid a compile-time circular dependency.
     */
    public static void assertValid(String email) {
        if (!isValid(email)) {
            throw new com.gvp.marifariyaad.exception.BadRequestException(ERROR_MESSAGE);
        }
    }
}
