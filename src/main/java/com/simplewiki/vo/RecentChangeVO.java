package com.simplewiki.vo;

import java.time.LocalDateTime;

public record RecentChangeVO(long articleId, String title, long categoryId, String categoryName, int version,
                             String authorName, LocalDateTime reviewedAt, String changeNote) {
}
