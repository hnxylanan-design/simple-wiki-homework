package com.simplewiki.controller;

import com.simplewiki.auth.AuthService;
import com.simplewiki.auth.UserRole;
import com.simplewiki.auth.UserSession;
import com.simplewiki.dto.RejectArticleRequest;
import com.simplewiki.dto.SubmitArticleRequest;
import com.simplewiki.entity.Article;
import com.simplewiki.entity.ArticleSubmission;
import com.simplewiki.entity.ArticleSummary;
import com.simplewiki.service.ArticleService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/articles")
public class ArticleController {

    private final ArticleService articleService;
    private final AuthService authService;

    public ArticleController(ArticleService articleService, AuthService authService) {
        this.articleService = articleService;
        this.authService = authService;
    }

    @GetMapping
    public List<ArticleSummary> search(@RequestParam("q") String query) {
        String keyword = query.strip();
        if (keyword.isEmpty() || keyword.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "搜索关键词长度须为 1 至 100");
        }
        return articleService.searchPublished(keyword);
    }

    @GetMapping("/published")
    public List<ArticleSummary> listPublished() {
        return articleService.listPublished();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Article> detail(@PathVariable("id") long id) {
        return ResponseEntity.of(articleService.findPublishedById(id));
    }

    @PostMapping
    public ResponseEntity<ArticleSubmission> submit(@RequestBody(required = false) SubmitArticleRequest body,
                                                    HttpServletRequest request) {
        UserSession author = authService.requireRole(request, UserRole.EDITOR);
        ArticleSubmission created = articleService.submit(body, author);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/mine")
    public List<ArticleSubmission> mine(HttpServletRequest request) {
        UserSession author = authService.requireRole(request, UserRole.EDITOR);
        return articleService.findByAuthor(author);
    }

    @GetMapping("/pending")
    public List<ArticleSubmission> pending(HttpServletRequest request) {
        authService.requireRole(request, UserRole.REVIEWER);
        return articleService.findPending();
    }

    @PostMapping("/{id}/approve")
    public ArticleSubmission approve(@PathVariable("id") long id, HttpServletRequest request) {
        UserSession reviewer = authService.requireRole(request, UserRole.REVIEWER);
        return articleService.approve(id, reviewer);
    }

    @PostMapping("/{id}/reject")
    public ArticleSubmission reject(@PathVariable("id") long id,
                                    @RequestBody(required = false) RejectArticleRequest body,
                                    HttpServletRequest request) {
        UserSession reviewer = authService.requireRole(request, UserRole.REVIEWER);
        return articleService.reject(id, body, reviewer);
    }
}
