package com.simplewiki.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.simplewiki.auth.UserSession;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.InputText;
import com.simplewiki.common.PageResult;
import com.simplewiki.entity.ArticleComment;
import com.simplewiki.mapper.ActivityMapper;
import com.simplewiki.mapper.ArticleCommentMapper;
import com.simplewiki.mapper.GovernanceMapper;
import com.simplewiki.mapper.GovernanceMapper.Kind;
import com.simplewiki.mapper.GovernanceMapper.Status;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GovernanceService {
    private final ArticleService articles;
    private final ArticleCommentMapper comments;
    private final GovernanceMapper governance;
    private final ActivityMapper activity;

    public PageResult<GovernanceMapper.Comment> discussion(long id, UserSession user, long current, long size) {
        return PageResult.from(governance.comments(ActivityService.page(current, size), articles.detail(id).id(),
                user.isAuthenticated() ? user.username() : null));
    }

    @Transactional
    public void comment(long id, UserSession user, String content) {
        ArticleComment row = new ArticleComment();
        row.setArticleId(articles.detail(id).id());
        row.setUsername(user.username());
        row.setDisplayName(user.displayName());
        row.setContent(InputText.required(content, "评论", 500));
        comments.insert(row);
    }

    @Transactional
    public void delete(long id, UserSession user) {
        if (governance.lockComment(id) == null) throw commentNotFound();
        ArticleComment row = comments.selectById(id);
        if (!user.username().equals(row.getUsername())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "只能删除自己的评论");
        }
        comments.delete(Wrappers.<ArticleComment>lambdaQuery().eq(ArticleComment::getId, id));
    }

    @Transactional
    public void like(long id, UserSession user, boolean liked) {
        if (governance.lockComment(id) == null) throw commentNotFound();
        ArticleComment row = comments.selectById(id);
        articles.detail(row.getArticleId());
        if (liked) governance.like(id, user.username());
        else governance.unlike(id, user.username());
    }

    private BusinessException commentNotFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "评论不存在");
    }

    public void report(long id, UserSession user, Kind kind, String description) {
        if (kind == null) throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择纠错或举报");
        governance.fileReport(articles.detail(id).id(), user.username(), kind,
                InputText.required(description, "问题描述", 500));
    }

    public PageResult<GovernanceMapper.Report> reports(String user, Status status, long current, long size) {
        return PageResult.from(governance.reports(ActivityService.page(current, size), user, status));
    }

    @Transactional
    public void handle(long id, UserSession user, Status status, String feedback) {
        if (status != Status.RESOLVED && status != Status.DISMISSED) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择处理结果");
        }
        String note = InputText.required(feedback, "处理反馈", 500);
        int changed = governance.handle(id, status, note, user.username());
        GovernanceMapper.Report report = governance.report(id);
        if (report == null) throw new BusinessException(HttpStatus.NOT_FOUND, "反馈单不存在");
        if (changed == 0) throw new BusinessException(HttpStatus.CONFLICT, "此反馈单已处理");
        activity.notifyUser(report.username(), "《" + report.title() + "》的反馈已处理：" + note, "REPORTS", report.articleId());
    }
}
