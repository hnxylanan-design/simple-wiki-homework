package com.simplewiki.common;

import org.springframework.http.HttpStatus;

public final class InputText {
    private InputText() {
    }

    public static String required(String raw, String label, int max) {
        String value = raw == null ? "" : raw.strip();
        if (value.isEmpty() || value.codePointCount(0, value.length()) > max) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, label + "须为 1 至 " + max + " 个字符");
        }
        return value;
    }

    public static String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    public static String optional(String raw, String label, int max) {
        return raw == null || raw.isBlank() ? "" : required(raw, label, max);
    }
}
