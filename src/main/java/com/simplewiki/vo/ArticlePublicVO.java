package com.simplewiki.vo;

public record ArticlePublicVO(
        Long id,
        String title,
        String summary,
        Long categoryId,
        String categoryName,
        String sourceUrl, String aliases, int version,
        String matchField, String matchSnippet) {
}
