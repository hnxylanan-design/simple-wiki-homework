package com.simplewiki.vo;

import com.simplewiki.entity.EditorApplication;
import com.simplewiki.entity.EditorApplicationStatus;
import java.time.LocalDateTime;

public record EditorApplicationVO(Long id, String username, String displayName, String reason,
                                  EditorApplicationStatus status, String reviewerUsername, String reviewerName,
                                  String reviewNote, LocalDateTime createdAt, LocalDateTime reviewedAt,
                                  Integer quizScore, LocalDateTime quizPassedAt) {
    public static EditorApplicationVO from(EditorApplication row) {
        return new EditorApplicationVO(row.getId(), row.getUsername(), row.getDisplayName(), row.getReason(),
                row.getStatus(), row.getReviewerUsername(), row.getReviewerName(), row.getReviewNote(),
                row.getCreatedAt(), row.getReviewedAt(), row.getQuizScore(), row.getQuizPassedAt());
    }
}
