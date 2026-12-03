package com.simplewiki.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("articles")
public class ArticleEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String slug;
    private String title;
    private String summary;
    private String body;
    private ArticleStatus status;
    private Long categoryId;
    private String sourceUrl;
    private String aliases;
    private String basicInfo;
    private Long revisionOf;
    private Long mergedInto;
    private Integer baseVersion;
    private Integer version;
    private String changeNote;
    private String authorUsername;
    private String authorName;
    private String reviewerUsername;
    private String reviewerName;
    private String rejectReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime reviewedAt;
    @TableLogic
    private Integer isDeleted;
}
