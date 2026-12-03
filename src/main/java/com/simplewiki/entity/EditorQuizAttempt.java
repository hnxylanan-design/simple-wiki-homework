package com.simplewiki.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("editor_quiz_attempts")
public class EditorQuizAttempt {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String questionIds;
    private Integer score;
    private Boolean passed;
    private LocalDateTime submittedAt;
    private LocalDateTime createdAt;
}
