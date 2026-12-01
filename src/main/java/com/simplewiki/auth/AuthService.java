package com.simplewiki.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.CryptoUtil;
import com.simplewiki.common.SessionConstants;
import com.simplewiki.dto.LoginRequest;
import com.simplewiki.entity.User;
import com.simplewiki.mapper.UserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * 校验数据库账号并维护登录会话。
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;

    public UserSession login(HttpServletRequest request, LoginRequest loginRequest) {
        String username = loginRequest == null || loginRequest.username() == null
                ? "" : loginRequest.username().strip();
        String password = loginRequest == null || loginRequest.password() == null
                ? "" : loginRequest.password();

        if (username.isEmpty() || password.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请输入账号和密码");
        }

        User account = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
        if (account == null || !CryptoUtil.matches(password, account.getPasswordHash())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "账号或密码错误");
        }

        HttpSession session = request.getSession(true);
        request.changeSessionId();
        UserSession userSession = new UserSession(account.getUsername(), account.getDisplayName(), account.getRole());
        session.setAttribute(SessionConstants.LOGIN_USER_KEY, userSession);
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
        Object attr = session.getAttribute(SessionConstants.LOGIN_USER_KEY);
        if (attr instanceof UserSession userSession && userSession.isAuthenticated()) {
            return userSession;
        }
        return UserSession.GUEST;
    }

    public UserSession requireRole(HttpServletRequest request, UserRole requiredRole) {
        UserSession user = currentUser(request);
        if (!user.isAuthenticated()) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "请先登录后再操作");
        }
        if (user.role() != requiredRole) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    "权限不足，仅" + requiredRole.label() + "可执行此操作"
            );
        }
        return user;
    }
}
