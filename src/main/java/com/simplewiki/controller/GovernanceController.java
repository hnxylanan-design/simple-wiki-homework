package com.simplewiki.controller;

import com.simplewiki.auth.AuthService;
import com.simplewiki.auth.RequireRole;
import com.simplewiki.auth.UserRole;
import com.simplewiki.common.PageResult;
import com.simplewiki.common.Result;
import com.simplewiki.entity.CommentReport;
import com.simplewiki.mapper.GovernanceMapper;
import com.simplewiki.mapper.GovernanceMapper.Kind;
import com.simplewiki.mapper.GovernanceMapper.Status;
import com.simplewiki.service.GovernanceService;
import com.simplewiki.vo.CommentReportGroupVO;
import com.simplewiki.vo.CommentReportGroupVO.CommentReportItem;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class GovernanceController {
    private final AuthService auth;
    private final GovernanceService governance;

    @GetMapping("/articles/{id}/comments")
    public Result<PageResult<GovernanceMapper.Comment>> discussion(@PathVariable long id,
            @RequestParam(defaultValue = "1") long current, @RequestParam(defaultValue = "10") long size,
            HttpServletRequest request) {
        return Result.success(governance.discussion(id, auth.syncSession(request), current, size));
    }

    @PostMapping("/articles/{id}/comments")
    @RequireRole
    public Result<Void> comment(@PathVariable long id, @RequestBody CommentRequest body, HttpServletRequest request) {
        governance.comment(id, auth.currentUser(request), body.content());
        return Result.success("已发表评论", null);
    }

    @DeleteMapping("/comments/{id}")
    @RequireRole
    public Result<Void> delete(@PathVariable long id, HttpServletRequest request) {
        governance.delete(id, auth.currentUser(request));
        return Result.success("已删除评论", null);
    }

    @PutMapping("/comments/{id}/like")
    @RequireRole
    public Result<Void> like(@PathVariable long id, @RequestBody LikeRequest body, HttpServletRequest request) {
        governance.like(id, auth.currentUser(request), body.liked());
        return Result.success(null);
    }

    @PostMapping("/comments/{id}/reports")
    @RequireRole
    public Result<Void> reportComment(@PathVariable long id, @RequestBody CommentReportRequest body,
                                       HttpServletRequest request) {
        governance.reportComment(id, auth.currentUser(request), body.kind(), body.description());
        return Result.success("已举报评论", null);
    }

    @GetMapping("/comment-reports")
    @RequireRole(UserRole.REVIEWER)
    public Result<PageResult<CommentReportGroupVO>> commentReports(@RequestParam(required = false) Status status,
            @RequestParam(defaultValue = "1") long current, @RequestParam(defaultValue = "10") long size) {
        return Result.success(governance.commentReports(status, current, size));
    }

    @GetMapping("/comment-reports/{reportId}/details")
    @RequireRole(UserRole.REVIEWER)
    public Result<PageResult<CommentReportItem>> commentReportDetails(@PathVariable long reportId,
            @RequestParam Status status, @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "5") long size) {
        return Result.success(governance.commentReportDetails(reportId, status, current, size));
    }

    @GetMapping("/comment-reports/pending-count")
    @RequireRole(UserRole.REVIEWER)
    public Result<Long> pendingCommentReportCount() {
        return Result.success(governance.pendingCommentReportCount());
    }

    @PostMapping("/comment-reports/comments/{commentId}/handle")
    @RequireRole(UserRole.REVIEWER)
    public Result<Void> handleCommentReports(@PathVariable long commentId, @RequestBody HandleRequest body,
                                             HttpServletRequest request) {
        governance.handleCommentReports(commentId, auth.currentUser(request), body.status(), body.feedback(), body.lastReportId());
        return Result.success("已处理评论举报", null);
    }

    @PostMapping("/articles/{id}/reports")
    @RequireRole
    public Result<Void> report(@PathVariable long id, @RequestBody ReportRequest body, HttpServletRequest request) {
        governance.report(id, auth.currentUser(request), body.kind(), body.description());
        return Result.success("已提交反馈", null);
    }

    @GetMapping("/me/reports")
    @RequireRole
    public Result<PageResult<GovernanceMapper.Report>> mine(@RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size, HttpServletRequest request) {
        return Result.success(governance.reports(auth.currentUser(request).username(), null, current, size));
    }

    @GetMapping("/reports")
    @RequireRole(UserRole.REVIEWER)
    public Result<PageResult<GovernanceMapper.Report>> review(@RequestParam(required = false) Status status,
            @RequestParam(defaultValue = "1") long current, @RequestParam(defaultValue = "10") long size) {
        return Result.success(governance.reports(null, status, current, size));
    }

    @PostMapping("/reports/{id}/handle")
    @RequireRole(UserRole.REVIEWER)
    public Result<Void> handle(@PathVariable long id, @RequestBody HandleRequest body, HttpServletRequest request) {
        governance.handle(id, auth.currentUser(request), body.status(), body.feedback());
        return Result.success("已记录处理结果并通知提交人", null);
    }

    public record CommentRequest(String content) {}
    public record LikeRequest(boolean liked) {}
    public record ReportRequest(Kind kind, String description) {}
    public record CommentReportRequest(CommentReport.Kind kind, String description) {}
    public record HandleRequest(Status status, String feedback, Long lastReportId) {}
}
