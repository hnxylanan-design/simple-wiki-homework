package com.simplewiki.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.simplewiki.auth.UserRole;
import com.simplewiki.auth.UserSession;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.InputText;
import com.simplewiki.common.PageResult;
import com.simplewiki.entity.ArticleComment;
import com.simplewiki.entity.CommentReport;
import com.simplewiki.entity.User;
import com.simplewiki.mapper.ActivityMapper;
import com.simplewiki.mapper.ArticleCommentMapper;
import com.simplewiki.mapper.CommentReportMapper;
import com.simplewiki.mapper.CommentReportMapper.GroupKey;
import com.simplewiki.mapper.CommentReportMapper.GroupRow;
import com.simplewiki.mapper.GovernanceMapper;
import com.simplewiki.mapper.GovernanceMapper.Kind;
import com.simplewiki.mapper.GovernanceMapper.Status;
import com.simplewiki.mapper.UserMapper;
import com.simplewiki.vo.CommentReportGroupVO;
import com.simplewiki.vo.CommentReportGroupVO.CommentReportItem;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GovernanceService {
    private final ArticleService articles;
    private final ArticleCommentMapper comments;
    private final GovernanceMapper governance;
    private final ActivityMapper activity;
    private final CommentReportMapper commentReportMapper;
    private final UserMapper users;

    @Transactional(readOnly = true)
    public PageResult<GovernanceMapper.Comment> discussion(long id, UserSession user, long current, long size) {
        return PageResult.from(governance.comments(ActivityService.page(current, size), articles.detail(id).id(),
                user.isAuthenticated() ? user.username() : null));
    }

    @Transactional
    public void comment(long id, UserSession user, String content) {
        User account = lockAccount(user);
        ArticleComment row = new ArticleComment();
        row.setArticleId(articles.detail(id).id());
        row.setUsername(account.getUsername());
        row.setDisplayName(account.getDisplayName());
        row.setContent(InputText.required(content, "评论", 500));
        comments.insert(row);
    }

    @Transactional
    public void delete(long id, UserSession user) {
        lockAccount(user);
        ArticleComment row = commentReportMapper.lockComment(id);
        if (row == null || row.getIsDeleted() != 0) throw commentNotFound();
        if (!user.username().equals(row.getUsername())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "只能删除自己的评论");
        }
        comments.delete(Wrappers.<ArticleComment>lambdaQuery().eq(ArticleComment::getId, id));
    }

    @Transactional
    public void like(long id, UserSession user, boolean liked) {
        lockAccount(user);
        ArticleComment row = commentReportMapper.lockComment(id);
        if (row == null || row.getIsDeleted() != 0) throw commentNotFound();
        articles.detail(row.getArticleId());
        if (liked) governance.like(id, user.username());
        else governance.unlike(id, user.username());
    }

    @Transactional
    public void reportComment(long id, UserSession user, CommentReport.Kind kind, String description) {
        if (kind == null) throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择举报类型");
        String note = InputText.required(description, "问题描述", 500);
        // 举报、处理和删除都以评论行作为锁，保证同一评论的待处理批次一致。
        lockAccount(user);
        ArticleComment comment = commentReportMapper.lockComment(id);
        if (comment == null || comment.getIsDeleted() != 0) throw commentNotFound();
        articles.detail(comment.getArticleId());
        if (user.username().equals(comment.getUsername())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "不能举报自己的评论");
        }
        if (commentReportMapper.pendingReport(id, user.username()) != null) {
            throw new BusinessException(HttpStatus.CONFLICT, "您已举报过该评论，请等待审核员处理");
        }
        commentReportMapper.file(id, user.username(), kind, note);
    }

    @Transactional(readOnly = true)
    public PageResult<CommentReportGroupVO> commentReports(Status status, long current, long size) {
        Page<GroupRow> groups = commentReportMapper.groups(ActivityService.page(current, size), status);
        if (groups.getRecords().isEmpty()) {
            return new PageResult<>(List.of(), groups.getTotal(), groups.getSize(), groups.getCurrent(), groups.getPages());
        }
        Map<GroupKey, List<CommentReportItem>> reports = commentReportMapper.reportsForGroups(groups.getRecords())
                .stream().collect(Collectors.groupingBy(row -> new GroupKey(row.commentId(), row.status(), row.handleBatchId()),
                        Collectors.mapping(CommentReportItem::from, Collectors.toList())));
        return PageResult.from(groups.convert(group -> group.toVO(reports.getOrDefault(group.key(), List.of()))));
    }

    public PageResult<CommentReportItem> commentReportDetails(long reportId, Status status, long current, long size) {
        return PageResult.from(commentReportMapper.groupDetails(ActivityService.page(current, size), reportId, status)
                .convert(CommentReportItem::from));
    }

    public long pendingCommentReportCount() {
        return commentReportMapper.pendingCount();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void handleCommentReports(long id, UserSession reviewer, Status status, String feedback, Long lastReportId) {
        if (status != Status.RESOLVED && status != Status.DISMISSED) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择处理结果");
        }
        String note = InputText.required(feedback, "处理反馈", 500);
        if (lastReportId == null || lastReportId < 1) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请提供要处理的举报批次");
        }
        if (lockAccount(reviewer).getRole() != UserRole.REVIEWER) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "权限不足，仅审核员可处理举报");
        }
        ArticleComment comment = commentReportMapper.lockComment(id);
        if (comment == null) throw commentNotFound();
        var pending = commentReportMapper.pendingBatch(id);
        if (pending == null || pending.lastId() != lastReportId) {
            throw new BusinessException(HttpStatus.CONFLICT, "待处理举报已变化，请刷新后重新核对");
        }
        commentReportMapper.handle(id, pending.firstId(), status, note, reviewer.username());
        if (status == Status.RESOLVED) comments.deleteById(id);
        String result = status == Status.RESOLVED ? "评论举报已处理，违规评论已删除：" : "评论举报已驳回：";
        commentReportMapper.notifyReporters(id, pending.firstId(), comment.getArticleId(), result + note);
        if (status == Status.RESOLVED
                && activeUser(comment.getUsername())) {
            activity.notifyUser(comment.getUsername(), "您的评论因违规已删除：" + note, "ARTICLE", comment.getArticleId());
        }
    }

    private User lockAccount(UserSession user) {
        User account = users.lockActiveAccount(user.username());
        if (account == null) throw new BusinessException(HttpStatus.UNAUTHORIZED, "请重新登录");
        return account;
    }

    private boolean activeUser(String username) {
        return users.exists(Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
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
