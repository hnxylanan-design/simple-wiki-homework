package com.simplewiki.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.simplewiki.common.CryptoUtil;
import com.simplewiki.entity.User;
import com.simplewiki.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DemoUserInitializer implements ApplicationRunner {
    private final UserMapper users;

    @Value("${WIKI_ADMIN_PASSWORD:}")
    private String adminPassword;

    @Override
    public void run(ApplicationArguments args) {
        ensureUser("editor01", "词条编辑01", UserRole.EDITOR, "123456");
        ensureUser("editor02", "词条编辑02", UserRole.EDITOR, "123456");
        ensureUser("reviewer01", "内容审核01", UserRole.REVIEWER, "123456");
        if (!adminPassword.isBlank()) {
            User admin = users.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, "admin01"));
            if (admin != null && admin.getRole() != UserRole.ADMIN) {
                throw new IllegalStateException("admin01 已由其他角色使用，请检查数据库账号");
            }
            if (admin == null) {
                if (adminPassword.length() < 8 || adminPassword.length() > 128) {
                    throw new IllegalStateException("WIKI_ADMIN_PASSWORD 须为 8 至 128 个字符");
                }
                ensureUser("admin01", "后台管理员", UserRole.ADMIN, adminPassword);
            }
        }
    }

    private void ensureUser(String username, String displayName, UserRole role, String password) {
        if (users.selectCount(Wrappers.<User>lambdaQuery().eq(User::getUsername, username)) > 0) {
            return;
        }
        User user = new User();
        user.setUsername(username);
        user.setDisplayName(displayName);
        user.setRole(role);
        user.setPasswordHash(CryptoUtil.encode(password));
        try {
            users.insert(user);
        } catch (DuplicateKeyException ignored) {
            // 用户名由并发启动的实例创建，或仍由已逻辑删除的账号占用。
        }
    }
}
