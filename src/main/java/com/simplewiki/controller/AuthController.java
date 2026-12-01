package com.simplewiki.controller;

import com.simplewiki.auth.AuthResponse;
import com.simplewiki.auth.AuthService;
import com.simplewiki.auth.LoginRequest;
import com.simplewiki.auth.UserSession;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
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
    public AuthResponse me(HttpServletRequest request) {
        return AuthResponse.from(authService.currentUser(request));
    }

    @PostMapping("/login")
    public AuthResponse login(@RequestBody(required = false) LoginRequest loginRequest,
                              HttpServletRequest request) {
        UserSession user = authService.login(request, loginRequest);
        return AuthResponse.from(user);
    }

    @PostMapping("/logout")
    public AuthResponse logout(HttpServletRequest request) {
        authService.logout(request);
        return AuthResponse.from(UserSession.GUEST);
    }
}
