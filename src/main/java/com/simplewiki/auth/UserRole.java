package com.simplewiki.auth;

/**
 * 系统支持的访问角色。
 */
public enum UserRole {
    GUEST("游客"),
    USER("普通用户"),
    EDITOR("编辑者"),
    REVIEWER("审核员"),
    ADMIN("管理员");

    private final String label;

    UserRole(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
