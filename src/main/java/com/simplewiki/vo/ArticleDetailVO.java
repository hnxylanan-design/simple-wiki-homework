package com.simplewiki.vo;

import java.time.LocalDateTime;
import java.util.Map;

public record ArticleDetailVO(
        Long id,
        String title,
        String summary,
        String body,
        Long categoryId,
        String categoryName,
        String sourceUrl,
        String authorName,
        LocalDateTime reviewedAt,
        String aliases, Map<String, String> basicInfo, int version) {
}
