package com.simplewiki.vo;

import java.time.LocalDateTime;

public record ArticleDetailVO(
        Long id,
        String title,
        String summary,
        String body,
        Long categoryId,
        String categoryName,
        String sourceUrl,
        String authorName,
        LocalDateTime reviewedAt) {
}
