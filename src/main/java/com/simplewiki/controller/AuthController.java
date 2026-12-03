package com.simplewiki.controller;

import com.simplewiki.auth.AuthResponse;
import com.simplewiki.auth.AuthService;
import com.simplewiki.auth.RequireRole;
import com.simplewiki.auth.UserSession;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.Result;
import com.simplewiki.dto.DeactivateRequest;
import com.simplewiki.dto.LoginRequest;
import com.simplewiki.dto.RegisterRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 最小登录与会话状态接口。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/me")
    public Result<AuthResponse> me(HttpServletRequest request) {
        return Result.success(AuthResponse.from(authService.syncSession(request), authService.isDemoEmailCodeEnabled(request)));
    }

    @PostMapping("/login")
    public Result<AuthResponse> login(@RequestBody(required = false) LoginRequest loginRequest,
                              HttpServletRequest request) {
        UserSession user = authService.login(request, loginRequest);
        return Result.success(AuthResponse.from(user, authService.isDemoEmailCodeEnabled(request)));
    }

    @PostMapping("/logout")
    public Result<AuthResponse> logout(HttpServletRequest request) {
        authService.logout(request);
        return Result.success(AuthResponse.from(UserSession.GUEST, authService.isDemoEmailCodeEnabled(request)));
    }

    @PostMapping("/deactivate")
    @RequireRole
    public Result<Void> deactivate(@RequestBody(required = false) DeactivateRequest body, HttpServletRequest request) {
        authService.deactivate(authService.currentUser(request).username(), body == null ? null : body.password());
        authService.logout(request);
        return Result.success("账号已注销", null);
    }

    @PostMapping("/register")
    public ResponseEntity<Result<AuthResponse>> register(@RequestBody(required = false) RegisterRequest body,
                                                         HttpServletRequest request) {
        UserSession user = authService.register(request, body);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new Result<>(201, "注册成功", AuthResponse.from(user, authService.isDemoEmailCodeEnabled(request))));
    }

    @GetMapping("/profile")
    @RequireRole
    public Result<AuthService.Profile> profile(HttpServletRequest request) {
        return Result.success(authService.profile(authService.currentUser(request)));
    }

    @PutMapping("/profile")
    @RequireRole
    public Result<AuthService.Profile> updateProfile(@RequestBody(required = false) ProfileRequest body,
                                                     HttpServletRequest request) {
        if (body == null) throw new BusinessException(HttpStatus.BAD_REQUEST, "请输入显示名称");
        return Result.success(authService.updateProfile(request, body.displayName()));
    }

    @PutMapping("/password")
    @RequireRole
    public Result<Void> password(@RequestBody PasswordRequest body, HttpServletRequest request) {
        authService.changePassword(request, body.currentPassword(), body.newPassword());
        return Result.success("密码已更新", null);
    }

    @PostMapping("/email/code")
    @RequireRole
    public Result<AuthService.EmailCodeResponse> sendEmailCode(@RequestBody(required = false) EmailRequest body,
                                                              HttpServletRequest request) {
        return Result.success(authService.sendEmailCode(request, body == null ? null : body.email()));
    }

    @PutMapping("/email")
    @RequireRole
    public Result<AuthService.Profile> changeEmail(@RequestBody(required = false) EmailVerificationRequest body,
                                                   HttpServletRequest request) {
        return Result.success(authService.changeEmail(request, body == null ? null : body.email(),
                body == null ? null : body.code()));
    }

    @PostMapping("/email/login/code")
    public Result<AuthService.EmailCodeResponse> sendLoginCode(@RequestBody(required = false) EmailRequest body,
                                                              HttpServletRequest request) {
        return Result.success(authService.sendLoginCode(request, body == null ? null : body.email()));
    }

    @PostMapping("/email/login")
    public Result<AuthResponse> loginByEmail(@RequestBody(required = false) EmailVerificationRequest body,
                                            HttpServletRequest request) {
        UserSession user = authService.loginByEmail(request, body == null ? null : body.email(),
                body == null ? null : body.code());
        return Result.success(AuthResponse.from(user, authService.isDemoEmailCodeEnabled(request)));
    }

    public record EmailRequest(String email) {
    }

    public record EmailVerificationRequest(String email, String code) {
    }

    public record ProfileRequest(String displayName) {
    }

    public record PasswordRequest(String currentPassword, String newPassword) {
    }
}
