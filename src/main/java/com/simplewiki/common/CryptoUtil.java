package com.simplewiki.common;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public final class CryptoUtil {
    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    private CryptoUtil() {}

    public static String encode(String raw) {
        return ENCODER.encode(raw);
    }

    public static boolean matches(String raw, String encoded) {
        return ENCODER.matches(raw, encoded);
    }
}
