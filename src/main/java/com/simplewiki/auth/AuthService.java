package com.simplewiki.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * 基于本地演示账号与服务端 HttpSession 的最小认证与权限校验服务。
 */
@Service
public class AuthService {

    public static final String SESSION_USER_KEY = "SIMPLE_WIKI_USER";

    private record DemoAccount(String username, String password, String displayName, UserRole role) {
    }

    private static final Map<String, DemoAccount> DEMO_ACCOUNTS = Map.of(
            "editor01", new DemoAccount("editor01", "123456", "词条编辑01", UserRole.EDITOR),
            "editor02", new DemoAccount("editor02", "123456", "词条编辑02", UserRole.EDITOR),
            "reviewer01", new DemoAccount("reviewer01", "123456", "内容审核01", UserRole.REVIEWER)
    );

    public UserSession login(HttpServletRequest request, LoginRequest loginRequest) {
        String username = loginRequest == null || loginRequest.username() == null
                ? "" : loginRequest.username().strip();
        String password = loginRequest == null || loginRequest.password() == null
                ? "" : loginRequest.password();

        if (username.isEmpty() || password.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请输入账号和密码");
        }

        DemoAccount account = DEMO_ACCOUNTS.get(username);
        if (account == null || !account.password().equals(password)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "账号或密码错误");
        }

        HttpSession session = request.getSession(false);
        if (session == null) {
            session = request.getSession(true);
        } else {
            // 切换身份或重复登录时轮换 Session ID，避免固定会话风险
            request.changeSessionId();
        }
        UserSession userSession = new UserSession(account.username(), account.displayName(), account.role());
        session.setAttribute(SESSION_USER_KEY, userSession);
        return userSession;
    }

    public void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    public UserSession currentUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return UserSession.GUEST;
        }
        Object attr = session.getAttribute(SESSION_USER_KEY);
        if (attr instanceof UserSession userSession && userSession.isAuthenticated()) {
            return userSession;
        }
        return UserSession.GUEST;
    }

    public UserSession requireRole(HttpServletRequest request, UserRole requiredRole) {
        UserSession user = currentUser(request);
        if (!user.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录后再操作");
        }
        if (user.role() != requiredRole) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "权限不足，仅" + requiredRole.label() + "可执行此操作"
            );
        }
        return user;
    }
}
