package com.simplewiki.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("editor_applications")
public class EditorApplication {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String displayName;
    private String reason;
    private EditorApplicationStatus status;
    private String reviewerUsername;
    private String reviewerName;
    private String reviewNote;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime reviewedAt;
    private Long quizAttemptId;
    private Integer quizScore;
    private LocalDateTime quizPassedAt;
    @TableLogic
    private Integer isDeleted;
}
