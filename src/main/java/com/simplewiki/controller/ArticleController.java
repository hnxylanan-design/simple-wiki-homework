package com.simplewiki.controller;

import com.simplewiki.auth.AuthService;
import com.simplewiki.auth.RequireRole;
import com.simplewiki.auth.UserRole;
import com.simplewiki.common.PageResult;
import com.simplewiki.common.Result;
import com.simplewiki.dto.RejectArticleRequest;
import com.simplewiki.dto.SubmitArticleRequest;
import com.simplewiki.dto.RevisionRequest;
import com.simplewiki.entity.ArticleVersion;
import com.simplewiki.vo.RecentChangeVO;
import com.simplewiki.vo.VersionDetailVO;
import org.springframework.web.bind.annotation.DeleteMapping;
import com.simplewiki.entity.ArticleStatus;
import com.simplewiki.service.ArticleService;
import com.simplewiki.vo.ArticleDetailVO;
import com.simplewiki.vo.ArticlePublicVO;
import com.simplewiki.vo.ArticleSubmissionVO;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/articles")
@RequiredArgsConstructor
public class ArticleController {
    private final ArticleService articles;
    private final AuthService auth;

    @GetMapping
    public Result<List<ArticlePublicVO>> search(@RequestParam(name = "q", defaultValue = "") String keyword,
            @RequestParam(required = false) Long categoryId) {
        return Result.success(articles.searchPublished(keyword, categoryId));
    }

    @GetMapping("/published")
    public Result<List<ArticlePublicVO>> published() {
        return Result.success(articles.listPublished());
    }

    @GetMapping("/page")
    public Result<PageResult<ArticlePublicVO>> publishedPage(
            @RequestParam(defaultValue = "1") long current, @RequestParam(defaultValue = "10") long size,
            @RequestParam(defaultValue = "") String q, @RequestParam(required = false) Long categoryId) {
        return Result.success(articles.publishedPage(current, size, q, categoryId));
    }

    @GetMapping("/recent-changes")
    public Result<PageResult<RecentChangeVO>> recentChanges(
            @RequestParam(defaultValue = "1") long current, @RequestParam(defaultValue = "20") long size,
            @RequestParam(defaultValue = "") String range, @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String author) {
        return Result.success(articles.recentChanges(current, size, range, categoryId, author));
    }

    @GetMapping("/{id}")
    public Result<ArticleDetailVO> detail(@PathVariable long id) {
        return Result.success(articles.detail(id));
    }

    @GetMapping("/{id}/archives")
    public Result<List<ArticleVersion.Archive>> archives(@PathVariable long id) {
        return Result.success(articles.archives(id));
    }

    @GetMapping("/{id}/versions")
    public Result<List<ArticleVersion.Summary>> history(@PathVariable long id) {
        return Result.success(articles.history(id));
    }

    @GetMapping("/{id}/versions/{version}")
    public Result<VersionDetailVO> version(@PathVariable long id, @PathVariable int version) {
        return Result.success(articles.version(id, version));
    }

    @PostMapping("/{id}/revisions")
    @RequireRole(UserRole.EDITOR)
    public Result<ArticleSubmissionVO> revise(@PathVariable long id, @RequestBody RevisionRequest body,
                                              HttpServletRequest request) {
        return Result.success(articles.revise(id, body, auth.currentUser(request)));
    }

    @GetMapping("/drafts/{id}")
    @RequireRole(UserRole.EDITOR)
    public Result<ArticleSubmissionVO> draft(@PathVariable long id, HttpServletRequest request) {
        return Result.success(articles.draft(id, auth.currentUser(request)));
    }

    @DeleteMapping("/drafts/{id}")
    @RequireRole(UserRole.EDITOR)
    public Result<Void> deleteDraft(@PathVariable long id, HttpServletRequest request) {
        articles.deleteDraft(id, auth.currentUser(request));
        return Result.success("已删除草稿", null);
    }

    @GetMapping("/review/{id}/base")
    @RequireRole(UserRole.REVIEWER)
    public Result<VersionDetailVO> reviewBase(@PathVariable long id) {
        return Result.success(articles.reviewBase(id));
    }

    @PostMapping
    @RequireRole(UserRole.EDITOR)
    public ResponseEntity<Result<ArticleSubmissionVO>> submit(@RequestBody SubmitArticleRequest body,
                                                              HttpServletRequest request) {
        ArticleSubmissionVO created = articles.submit(body, auth.currentUser(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(new Result<>(201, "已提交审核", created));
    }

    @GetMapping("/mine")
    @RequireRole(UserRole.EDITOR)
    public Result<PageResult<ArticleSubmissionVO>> mine(@RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size, @RequestParam(required = false) ArticleStatus status,
            @RequestParam(defaultValue = "") String q, @RequestParam(required = false) Long categoryId,
            HttpServletRequest request) {
        return Result.success(articles.mine(current, size, auth.currentUser(request), status, q, categoryId));
    }

    @GetMapping("/pending")
    @RequireRole(UserRole.REVIEWER)
    public Result<PageResult<ArticleSubmissionVO>> pending(@RequestParam(defaultValue = "1") long current,
                                                           @RequestParam(defaultValue = "10") long size) {
        return Result.success(articles.pending(current, size));
    }

    @GetMapping("/review")
    @RequireRole(UserRole.REVIEWER)
    public Result<PageResult<ArticleSubmissionVO>> reviewPage(
            @RequestParam(defaultValue = "1") long current, @RequestParam(defaultValue = "10") long size,
            @RequestParam(defaultValue = "") String status, @RequestParam(defaultValue = "") String q,
            @RequestParam(required = false) Long categoryId) {
        return Result.success(articles.reviewPage(current, size, status, q, categoryId));
    }

    @PostMapping("/{id}/approve")
    @RequireRole(UserRole.REVIEWER)
    public Result<ArticleSubmissionVO> approve(@PathVariable long id, HttpServletRequest request) {
        return Result.success(articles.approve(id, auth.currentUser(request)));
    }

    @PostMapping("/{id}/reject")
    @RequireRole(UserRole.REVIEWER)
    public Result<ArticleSubmissionVO> reject(@PathVariable long id, @RequestBody RejectArticleRequest body,
                                              HttpServletRequest request) {
        return Result.success(articles.reject(id, body == null ? null : body.reason(), auth.currentUser(request)));
    }

    @PostMapping("/{id}/offline")
    @RequireRole(UserRole.REVIEWER)
    public Result<Void> offline(@PathVariable long id) {
        articles.offline(id);
        return Result.success("已下架词条", null);
    }

    @PostMapping("/{id}/withdraw")
    @RequireRole(UserRole.EDITOR)
    public Result<Void> withdraw(@PathVariable long id, HttpServletRequest request) {
        articles.withdraw(id, auth.currentUser(request));
        return Result.success("已撤回投稿", null);
    }

    @PostMapping("/{id}/restore")
    @RequireRole(UserRole.REVIEWER)
    public Result<ArticleSubmissionVO> restore(@PathVariable long id) {
        return Result.success(articles.restore(id));
    }
}
