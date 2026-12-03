package com.simplewiki.entity;

/**
 * 词条审核流转状态，对应数据库 articles.status 枚举。
 */
public enum ArticleStatus {
    PENDING("待审核"),
    PUBLISHED("已发布"),
    REJECTED("已驳回"),
    DRAFT("草稿");

    private final String label;

    ArticleStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
