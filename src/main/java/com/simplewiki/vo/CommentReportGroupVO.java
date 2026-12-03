package com.simplewiki.vo;

import com.simplewiki.entity.CommentReport;
import com.simplewiki.mapper.GovernanceMapper.Status;
import java.time.LocalDateTime;
import java.util.List;

public record CommentReportGroupVO(long commentId, long articleId, String articleTitle, String commentAuthorUsername,
                                   String commentAuthorName, String commentContent, LocalDateTime commentCreatedAt,
                                   boolean commentDeleted, Status status, long reportCount, LocalDateTime latestReportedAt,
                                   String reviewer, String feedback, LocalDateTime handledAt, long lastReportId,
                                   List<CommentReportItem> reports) {
    public record CommentReportItem(long id, String username, CommentReport.Kind kind, String description,
                                    LocalDateTime createdAt) {
        public static CommentReportItem from(CommentReport row) {
            return new CommentReportItem(row.id(), row.username(), row.kind(), row.description(), row.createdAt());
        }
    }
}
