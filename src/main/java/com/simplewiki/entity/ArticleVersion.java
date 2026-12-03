package com.simplewiki.entity;

import java.time.LocalDateTime;

public record ArticleVersion(Long articleId, int version, String title, String summary, String body,
                             Long categoryId, String sourceUrl, String aliases, String basicInfo,
                             String authorName, String authorUsername, LocalDateTime reviewedAt, String changeNote) {
    public record Archive(long id, String title) {}

    public record Summary(int version, String title, String authorName, LocalDateTime reviewedAt, String changeNote) {
    }
}
