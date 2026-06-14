package ru.hbb.authmax.util;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * URL-safe random token generator used for email verification and password reset links.
 */
public final class TokenGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();

    private TokenGenerator() {
    }

    public static String urlSafe(int byteLength) {
        byte[] buf = new byte[byteLength];
        RANDOM.nextBytes(buf);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
    }

    public static String numericCode(int digits) {
        StringBuilder sb = new StringBuilder(digits);
        for (int i = 0; i < digits; i++) {
            sb.append(RANDOM.nextInt(10));
        }
        return sb.toString();
    }
}
