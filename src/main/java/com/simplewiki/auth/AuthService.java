package com.simplewiki.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.CryptoUtil;
import com.simplewiki.common.InputText;
import com.simplewiki.common.SessionConstants;
import com.simplewiki.dto.LoginRequest;
import com.simplewiki.dto.RegisterRequest;
import com.simplewiki.entity.User;
import com.simplewiki.mapper.ArticleVersionMapper;
import com.simplewiki.mapper.UserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.io.Serial;
import java.io.Serializable;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.WebUtils;

/**
 * 校验数据库账号并维护登录会话。
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Pattern REGISTER_USERNAME = Pattern.compile("^[a-zA-Z0-9_]{3,32}$");

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+[.][^\\s@]+$");
    private static final String VERIFIED_USER = AuthService.class.getName() + ".user";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int EMAIL_CODE_TTL_SECONDS = 300;
    private static final int EMAIL_CODE_RESEND_SECONDS = 60;
    private static final int EMAIL_CODE_MAX_ATTEMPTS = 5;
    private static final Set<String> LOOPBACK_HOSTS = Set.of(
            "localhost", "127.0.0.1", "::1", "[::1]", "0:0:0:0:0:0:0:1");
    private static final EmailCodeKeys EMAIL_CHANGE = new EmailCodeKeys(
            SessionConstants.EMAIL_CHANGE_CHALLENGE, SessionConstants.EMAIL_CHANGE_SENT_AT);
    private static final EmailCodeKeys EMAIL_LOGIN = new EmailCodeKeys(
            SessionConstants.EMAIL_LOGIN_CHALLENGE, SessionConstants.EMAIL_LOGIN_SENT_AT);
    private final UserMapper userMapper;
    private final ArticleVersionMapper versions;

    @Value("${wiki.auth.demo-email-code-enabled:false}")
    private boolean demoEmailCodeEnabled;

    public boolean isDemoEmailCodeEnabled(HttpServletRequest request) {
        // The simulated endpoint returns the code directly and belongs only on a local demo.
        return demoEmailCodeEnabled && LOOPBACK_HOSTS.contains(request.getRemoteAddr())
                && LOOPBACK_HOSTS.contains(request.getServerName().toLowerCase(Locale.ROOT))
                && request.getHeader("Forwarded") == null
                && request.getHeader("X-Forwarded-For") == null
                && request.getHeader("X-Forwarded-Host") == null;
    }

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

    public Profile updateProfile(HttpServletRequest request, String name) {
        UserSession user = currentUser(request);
        String displayName = InputText.required(name, "显示名称", 64);
        userMapper.update(null, Wrappers.<User>lambdaUpdate().eq(User::getUsername, user.username())
                .set(User::getDisplayName, displayName));
        Profile profile = profile(user);
        request.removeAttribute(VERIFIED_USER);
        syncSession(request);
        return profile;
    }

    public EmailCodeResponse sendEmailCode(HttpServletRequest request, String rawAddress) {
        requireDemoEmailCode(request);
        User account = account(requireAnyRole(request).username());
        String address = email(rawAddress);
        if (address.equalsIgnoreCase(account.getEmail())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "新邮箱不能与当前邮箱相同");
        }
        if (userMapper.exists(Wrappers.<User>lambdaQuery().eq(User::getEmail, address)
                .ne(User::getId, account.getId()))) {
            throw new BusinessException(HttpStatus.CONFLICT, "该邮箱已被使用");
        }
        return issueEmailCode(request, EMAIL_CHANGE, account.getId(), address, account.getEmail());
    }

    public Profile changeEmail(HttpServletRequest request, String rawAddress, String code) {
        requireDemoEmailCode(request);
        UserSession user = requireAnyRole(request);
        User account = account(user.username());
        String address = email(rawAddress);
        EmailChallenge challenge = consumeEmailCode(request, EMAIL_CHANGE, address, code);
        if (!account.getId().equals(challenge.accountId())
                || !Objects.equals(account.getEmail(), challenge.originalAddress())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请为当前账号重新获取验证码");
        }
        try {
            int changed = userMapper.update(null, Wrappers.<User>lambdaUpdate()
                    .eq(User::getId, challenge.accountId())
                    .eq(challenge.originalAddress() != null, User::getEmail, challenge.originalAddress())
                    .isNull(challenge.originalAddress() == null, User::getEmail)
                    .set(User::getEmail, address));
            if (changed == 0) throw new BusinessException(HttpStatus.CONFLICT, "邮箱状态已变化，请重新获取验证码");
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(HttpStatus.CONFLICT, "该邮箱已被使用");
        }
        return profile(user);
    }

    public EmailCodeResponse sendLoginCode(HttpServletRequest request, String rawAddress) {
        requireDemoEmailCode(request);
        String address = email(rawAddress);
        return issueEmailCode(request, EMAIL_LOGIN, emailAccount(address).getId(), address, null);
    }

    public UserSession loginByEmail(HttpServletRequest request, String rawAddress, String code) {
        requireDemoEmailCode(request);
        String address = email(rawAddress);
        Long accountId = consumeEmailCode(request, EMAIL_LOGIN, address, code).accountId();
        User account = emailAccount(address);
        if (!account.getId().equals(accountId)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请为当前邮箱重新获取验证码");
        }
        return startSession(request, account);
    }

    private void requireDemoEmailCode(HttpServletRequest request) {
        if (!isDemoEmailCodeEnabled(request)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "当前环境未开启模拟邮箱验证码服务");
        }
    }

    private User emailAccount(String address) {
        // MyBatis-Plus 的 @TableLogic 自动排除已注销的账号。
        User account = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getEmail, address));
        if (account == null) throw new BusinessException(HttpStatus.NOT_FOUND, "该邮箱尚未注册");
        return account;
    }

    private EmailCodeResponse issueEmailCode(HttpServletRequest request, EmailCodeKeys keys,
                                             Long accountId, String address, String originalAddress) {
        HttpSession session = request.getSession(true);
        synchronized (WebUtils.getSessionMutex(session)) {
            long now = Instant.now().getEpochSecond();
            if (session.getAttribute(keys.sentAt()) instanceof Long last && now - last < EMAIL_CODE_RESEND_SECONDS) {
                long wait = EMAIL_CODE_RESEND_SECONDS - (now - last);
                throw new BusinessException(HttpStatus.TOO_MANY_REQUESTS, "请 " + wait + " 秒后重试");
            }
            String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
            session.setAttribute(keys.challenge(),
                    new EmailChallenge(accountId, address, originalAddress, code, now + EMAIL_CODE_TTL_SECONDS, 0));
            session.setAttribute(keys.sentAt(), now);
            return new EmailCodeResponse(address, EMAIL_CODE_TTL_SECONDS, EMAIL_CODE_RESEND_SECONDS, code);
        }
    }

    private EmailChallenge consumeEmailCode(HttpServletRequest request, EmailCodeKeys keys, String address, String code) {
        HttpSession session = request.getSession(false);
        if (session == null) throw new BusinessException(HttpStatus.BAD_REQUEST, "请先获取验证码");
        synchronized (WebUtils.getSessionMutex(session)) {
            if (!(session.getAttribute(keys.challenge()) instanceof EmailChallenge challenge)) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "请先获取验证码");
            }
            if (Instant.now().getEpochSecond() >= challenge.expiresAt()) {
                session.removeAttribute(keys.challenge());
                throw new BusinessException(HttpStatus.BAD_REQUEST, "验证码已过期，请重新获取");
            }
            if (!challenge.address().equals(address) || !challenge.code().equals(code)) {
                int attempts = challenge.attempts() + 1;
                if (attempts >= EMAIL_CODE_MAX_ATTEMPTS) {
                    session.removeAttribute(keys.challenge());
                    throw new BusinessException(HttpStatus.BAD_REQUEST, "验证码错误次数已达上限，请重新获取");
                }
                session.setAttribute(keys.challenge(), new EmailChallenge(challenge.accountId(),
                        challenge.address(), challenge.originalAddress(), challenge.code(), challenge.expiresAt(), attempts));
                throw new BusinessException(HttpStatus.BAD_REQUEST, "邮箱或验证码不正确");
            }
            session.removeAttribute(keys.challenge());
            return challenge;
        }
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

    @Transactional
    public void deactivate(String username, String password) {
        User existing = account(username);
        // 审核员按同一顺序锁定同一组账号，避免两次并发注销同时通过人数检查。
        List<Long> activeReviewers = existing.getRole() == UserRole.REVIEWER
                ? userMapper.lockActiveReviewers() : List.of();
        User account = userMapper.lockActiveAccount(username);
        if (account == null) throw new BusinessException(HttpStatus.UNAUTHORIZED, "请重新登录");
        if (password == null || password.isBlank() || !CryptoUtil.matches(password, account.getPasswordHash())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "当前密码不正确");
        }
        if (account.getRole() == UserRole.ADMIN) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "管理员账号不可直接注销，请先完成管理权限交接");
        }
        if (account.getRole() == UserRole.REVIEWER && activeReviewers.size() <= 1) {
            throw new BusinessException(HttpStatus.CONFLICT, "当前仅剩最后一位审核员，请先交接审核权限后再注销账号");
        }
        String name = account.getUsername();
        userMapper.deactivate(account.getId());
        userMapper.closeAndAnonymizeArticles(name);
        userMapper.anonymizeArticleReviewer(name);
        versions.anonymizeAuthor(name, account.getDisplayName());
        userMapper.anonymizeComments(name);
        userMapper.withdrawAndAnonymizeApplications(name);
        userMapper.deleteFavorites(name);
        userMapper.deleteFavoriteGroups(name);
        userMapper.deleteViews(name);
        userMapper.deleteNotifications(name);
    }

    private User account(String username) {
        User result = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
        if (result == null) throw new BusinessException(HttpStatus.UNAUTHORIZED, "请重新登录");
        return result;
    }

    public record Profile(String username, String displayName, String email) {
    }

    public record EmailCodeResponse(String email, int expiresIn, int resendCooldown, String code) {
    }

    private record EmailCodeKeys(String challenge, String sentAt) {
    }

    private record EmailChallenge(Long accountId, String address, String originalAddress, String code,
                                  long expiresAt, int attempts)
            implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
    }

    private UserSession startSession(HttpServletRequest request, User account) {
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        UserSession userSession = new UserSession(account.getUsername(), account.getDisplayName(), account.getRole());
        synchronized (WebUtils.getSessionMutex(session)) {
            session.removeAttribute(EMAIL_CHANGE.challenge());
            session.removeAttribute(EMAIL_LOGIN.challenge());
            session.setAttribute(SessionConstants.LOGIN_USER_KEY, userSession);
        }
        return userSession;
    }

    public void logout(HttpServletRequest request) {
        request.removeAttribute(VERIFIED_USER);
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
