package com.simplewiki.controller;

import com.simplewiki.auth.AuthResponse;
import com.simplewiki.auth.AuthService;
import com.simplewiki.auth.RequireRole;
import com.simplewiki.auth.UserSession;
import com.simplewiki.common.Result;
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
        return Result.success(AuthResponse.from(authService.syncSession(request)));
    }

    @PostMapping("/login")
    public Result<AuthResponse> login(@RequestBody(required = false) LoginRequest loginRequest,
                              HttpServletRequest request) {
        UserSession user = authService.login(request, loginRequest);
        return Result.success(AuthResponse.from(user));
    }

    @PostMapping("/logout")
    public Result<AuthResponse> logout(HttpServletRequest request) {
        authService.logout(request);
        return Result.success(AuthResponse.from(UserSession.GUEST));
    }

    @PostMapping("/register")
    public ResponseEntity<Result<AuthResponse>> register(@RequestBody(required = false) RegisterRequest body,
                                                         HttpServletRequest request) {
        UserSession user = authService.register(request, body);
        return ResponseEntity.status(HttpStatus.CREATED).body(new Result<>(201, "注册成功", AuthResponse.from(user)));
    }

    @GetMapping("/profile")
    @RequireRole
    public Result<AuthService.Profile> profile(HttpServletRequest request) {
        return Result.success(authService.profile(authService.currentUser(request)));
    }

    @PutMapping("/profile")
    @RequireRole
    public Result<AuthService.Profile> updateProfile(@RequestBody ProfileRequest body, HttpServletRequest request) {
        return Result.success(authService.updateProfile(request, body.displayName(), body.email()));
    }

    @PutMapping("/password")
    @RequireRole
    public Result<Void> password(@RequestBody PasswordRequest body, HttpServletRequest request) {
        authService.changePassword(request, body.currentPassword(), body.newPassword());
        return Result.success("密码已更新", null);
    }

    public record ProfileRequest(String displayName, String email) {
    }

    public record PasswordRequest(String currentPassword, String newPassword) {
    }
}
