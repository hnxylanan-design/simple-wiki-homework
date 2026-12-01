package com.simplewiki.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.simplewiki.common.CryptoUtil;
import com.simplewiki.entity.User;
import com.simplewiki.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DemoUserInitializer implements ApplicationRunner {
    private final UserMapper users;

    @Override
    public void run(ApplicationArguments args) {
        ensureUser("editor01", "词条编辑01", UserRole.EDITOR);
        ensureUser("editor02", "词条编辑02", UserRole.EDITOR);
        ensureUser("reviewer01", "内容审核01", UserRole.REVIEWER);
    }

    private void ensureUser(String username, String displayName, UserRole role) {
        if (users.selectCount(Wrappers.<User>lambdaQuery().eq(User::getUsername, username)) > 0) {
            return;
        }
        User user = new User();
        user.setUsername(username);
        user.setDisplayName(displayName);
        user.setRole(role);
        user.setPasswordHash(CryptoUtil.encode("123456"));
        try {
            users.insert(user);
        } catch (DuplicateKeyException ignored) {
            // 用户名由并发启动的实例创建，或仍由已逻辑删除的账号占用。
        }
    }
}
