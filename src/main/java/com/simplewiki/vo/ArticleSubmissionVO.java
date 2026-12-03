package com.simplewiki.vo;

import com.simplewiki.entity.ArticleStatus;
import java.time.LocalDateTime;
import java.util.Map;

public record ArticleSubmissionVO(
        Long id,
        String slug,
        String title,
        String summary,
        String body,
        ArticleStatus status,
        Long categoryId,
        String categoryName,
        String sourceUrl,
        String authorUsername,
        String authorName,
        String reviewerUsername,
        String reviewerName,
        String rejectReason,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime reviewedAt,
        boolean offline, String aliases, Map<String, String> basicInfo,
        Long revisionOf, Integer baseVersion, String changeNote) {
}
