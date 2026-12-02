package com.simplewiki.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public final class CryptoUtil {
    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();
    private static final int BCRYPT_MAX_BYTES = 72;
    private static final String PREHASH_PREFIX = "{bcrypt-sha384}";

    private CryptoUtil() {}

    public static String encode(String raw) {
        byte[] utf8 = raw.getBytes(StandardCharsets.UTF_8);
        if (utf8.length <= BCRYPT_MAX_BYTES) {
            return ENCODER.encode(raw);
        }
        // BCrypt 输入上限为 72 字节。SHA-384 的 Base64 表示固定为 64 个 ASCII 字符。
        return PREHASH_PREFIX + ENCODER.encode(prehash(utf8));
    }

    public static boolean matches(String raw, String encoded) {
        if (encoded != null && encoded.startsWith(PREHASH_PREFIX)) {
            return ENCODER.matches(prehash(raw.getBytes(StandardCharsets.UTF_8)),
                    encoded.substring(PREHASH_PREFIX.length()));
        }
        return raw.getBytes(StandardCharsets.UTF_8).length <= BCRYPT_MAX_BYTES && ENCODER.matches(raw, encoded);
    }

    private static String prehash(byte[] utf8) {
        try {
            return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-384").digest(utf8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-384 is unavailable", ex);
        }
    }
}
