package com.simplewiki.config;

import com.simplewiki.auth.AuthService;
import com.simplewiki.auth.RequireRole;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {
    private final AuthService authService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod method) {
            RequireRole role = method.getMethodAnnotation(RequireRole.class);
            if (role == null) {
                role = AnnotatedElementUtils.findMergedAnnotation(method.getBeanType(), RequireRole.class);
            }
            if (role != null) {
                authService.requireAnyRole(request, role.value());
            }
        }
        return true;
    }
}
