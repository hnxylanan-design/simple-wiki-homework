package com.simplewiki.aspect;

import com.simplewiki.auth.AuthService;
import com.simplewiki.auth.UserSession;
import com.simplewiki.common.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponse;

@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {
    private final AuthService auth;
    private final HttpServletRequest request;

    @Around("execution(* com.simplewiki.controller..*.*(..))")
    public Object logOperation(ProceedingJoinPoint point) throws Throwable {
        long start = System.nanoTime();
        UserSession user = auth.currentUser(request);
        int status = 500;
        try {
            Object result = point.proceed();
            status = result instanceof ResponseEntity<?> response ? response.getStatusCode().value() : 200;
            if (!user.isAuthenticated()) {
                user = auth.currentUser(request);
            }
            return result;
        } catch (BusinessException ex) {
            status = ex.getCode();
            throw ex;
        } catch (Exception ex) {
            if (ex instanceof ErrorResponse error) {
                status = error.getStatusCode().value();
            }
            throw ex;
        } finally {
            log.info("方法={} 用户={} 耗时={}ms 状态={}", point.getSignature().toShortString(),
                    user.username(), TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start), status);
        }
    }
}
