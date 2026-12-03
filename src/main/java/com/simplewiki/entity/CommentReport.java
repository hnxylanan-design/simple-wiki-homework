package com.simplewiki.entity;

import com.simplewiki.mapper.GovernanceMapper.Status;
import java.time.LocalDateTime;

public record CommentReport(long id, long commentId, String username, Kind kind, String description,
                            Status status, LocalDateTime createdAt, Long handleBatchId) {
    public enum Kind { SPAM, ABUSE, MISINFO, RIGHTS, OTHER }
}
