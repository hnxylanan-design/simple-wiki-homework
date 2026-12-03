package com.simplewiki.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.CryptoUtil;
import com.simplewiki.common.InputText;
import com.simplewiki.common.SessionConstants;
import com.simplewiki.dto.LoginRequest;
import com.simplewiki.dto.RegisterRequest;
import com.simplewiki.entity.User;
import com.simplewiki.mapper.UserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * 校验数据库账号并维护登录会话。
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Pattern REGISTER_USERNAME = Pattern.compile("^[a-zA-Z0-9_]{3,32}$");

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+[.][^\\s@]+$");
    private static final String VERIFIED_USER = AuthService.class.getName() + ".user";
    private final UserMapper userMapper;

    public UserSession login(HttpServletRequest request, LoginRequest loginRequest) {
        String username = loginRequest == null || loginRequest.username() == null
                ? "" : loginRequest.username().strip();
        String password = loginRequest == null || loginRequest.password() == null
                ? "" : loginRequest.password();

        if (username.isEmpty() || password.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请输入账号和密码");
        }

        User account = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(username.indexOf('@') < 0, User::getUsername, username)
                .eq(username.indexOf('@') >= 0, User::getEmail, username));
        if (account == null || !CryptoUtil.matches(password, account.getPasswordHash())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "账号或密码错误");
        }

        return startSession(request, account);
    }

    public UserSession register(HttpServletRequest request, RegisterRequest req) {
        String username = req == null || req.username() == null ? "" : req.username().strip();
        String password = req == null ? null : req.password();
        String email = email(req == null ? null : req.email());
        if (!REGISTER_USERNAME.matcher(username).matches()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "账号须为 3 至 32 位字母、数字或下划线");
        }
        if ("admin01".equalsIgnoreCase(username)) {
            throw new BusinessException(HttpStatus.CONFLICT, "该账号名已保留");
        }
        validatePassword(password);
        User account = new User();
        account.setUsername(username);
        account.setEmail(email);
        account.setDisplayName(username);
        account.setRole(UserRole.USER);
        account.setPasswordHash(CryptoUtil.encode(password));
        try {
            userMapper.insert(account);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(HttpStatus.CONFLICT, "账号或邮箱已被注册");
        }
        return startSession(request, account);
    }

    private String email(String raw) {
        String value = InputText.required(raw, "邮箱", 254).toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(value).matches()) throw new BusinessException(HttpStatus.BAD_REQUEST, "邮箱格式有误");
        return value;
    }

    private void validatePassword(String password) {
        if (password == null || password.codePointCount(0, password.length()) < 8
                || password.length() > 128 || password.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "密码须为 8 至 128 个字符");
        }
    }

    public Profile profile(UserSession user) {
        User account = account(user.username());
        return new Profile(account.getUsername(), account.getDisplayName(), account.getEmail());
    }

    public Profile updateProfile(HttpServletRequest request, String name, String address) {
        UserSession user = currentUser(request);
        String displayName = InputText.required(name, "显示名称", 64);
        String email = address == null || address.isBlank() ? null : email(address);
        try {
            userMapper.update(null, Wrappers.<User>lambdaUpdate().eq(User::getUsername, user.username())
                    .set(User::getDisplayName, displayName).set(User::getEmail, email));
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(HttpStatus.CONFLICT, "该邮箱已被使用");
        }
        request.removeAttribute(VERIFIED_USER);
        syncSession(request);
        return new Profile(user.username(), displayName, email);
    }

    public void changePassword(HttpServletRequest request, String previous, String next) {
        User account = account(currentUser(request).username());
        validatePassword(next);
        if (previous == null || !CryptoUtil.matches(previous, account.getPasswordHash())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "当前密码不正确");
        }
        int changed = userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, account.getId()).eq(User::getPasswordHash, account.getPasswordHash())
                .set(User::getPasswordHash, CryptoUtil.encode(next)));
        if (changed == 0) throw new BusinessException(HttpStatus.CONFLICT, "密码已变更，请重新输入当前密码");
        request.changeSessionId();
    }

    private User account(String username) {
        User result = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
        if (result == null) throw new BusinessException(HttpStatus.UNAUTHORIZED, "请重新登录");
        return result;
    }

    public record Profile(String username, String displayName, String email) {
    }

    private UserSession startSession(HttpServletRequest request, User account) {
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
        if (request.getAttribute(VERIFIED_USER) instanceof UserSession verified) return verified;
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

    public UserSession syncSession(HttpServletRequest request) {
        if (request.getAttribute(VERIFIED_USER) instanceof UserSession verified) return verified;
        UserSession user = currentUser(request);
        if (!user.isAuthenticated()) {
            return user;
        }
        User account = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, user.username()));
        if (account == null) {
            logout(request);
            return UserSession.GUEST;
        }
        UserSession latest = new UserSession(account.getUsername(), account.getDisplayName(), account.getRole());
        if (!latest.equals(user)) {
            HttpSession session = request.getSession(false);
            if (session == null) {
                return UserSession.GUEST;
            }
            session.setAttribute(SessionConstants.LOGIN_USER_KEY, latest);
        }
        request.setAttribute(VERIFIED_USER, latest);
        return latest;
    }

    public UserSession requireAnyRole(HttpServletRequest request, UserRole... allowedRoles) {
        UserSession user = syncSession(request);
        if (!user.isAuthenticated()) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "请先登录后再操作");
        }
        if (allowedRoles.length > 0 && !Arrays.asList(allowedRoles).contains(user.role())) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    allowedRoles.length == 1 ? "权限不足，仅" + allowedRoles[0].label() + "可执行此操作"
                            : "权限不足，无法执行此操作"
            );
        }
        return user;
    }
}
