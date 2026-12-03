package com.simplewiki.vo;

import java.time.LocalDateTime;
import java.util.Map;

public record VersionDetailVO(int version, String title, String summary, String body, Long categoryId,
                              String sourceUrl, String aliases, Map<String, String> basicInfo,
                              String authorName, LocalDateTime reviewedAt, String changeNote) {
}
