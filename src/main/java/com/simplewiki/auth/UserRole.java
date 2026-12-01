package com.simplewiki.auth;

/**
 * 系统首版支持的三类角色。
 */
public enum UserRole {
    GUEST("游客"),
    EDITOR("编辑者"),
    REVIEWER("审核员");

    private final String label;

    UserRole(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
