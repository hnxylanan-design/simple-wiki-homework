package com.simplewiki.auth;

import java.io.Serial;
import java.io.Serializable;

/**
 * 保存在服务端 HttpSession 中的登录用户快照。
 */
public record UserSession(String username, String displayName, UserRole role) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final UserSession GUEST = new UserSession("guest", "游客", UserRole.GUEST);

    public boolean isAuthenticated() {
        return role != null && role != UserRole.GUEST;
    }
}
