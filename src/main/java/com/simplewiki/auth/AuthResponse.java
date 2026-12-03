package com.simplewiki.auth;

/**
 * 返回给前端的当前登录身份信息。
 */
public record AuthResponse(boolean authenticated, String username, String displayName, UserRole role,
                           boolean demoEmailCodeEnabled) {

    public static AuthResponse from(UserSession session) {
        return from(session, false);
    }

    public static AuthResponse from(UserSession session, boolean demoEmailCodeEnabled) {
        return new AuthResponse(
                session.isAuthenticated(),
                session.username(),
                session.displayName(),
                session.role(),
                demoEmailCodeEnabled
        );
    }
}
