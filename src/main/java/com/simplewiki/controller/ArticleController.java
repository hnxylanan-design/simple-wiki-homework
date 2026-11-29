package com.simplewiki.controller;

import com.simplewiki.entity.Article;
import com.simplewiki.entity.ArticleSummary;
import com.simplewiki.service.ArticleService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/articles")
public class ArticleController {

    private final ArticleService articleService;

    public ArticleController(ArticleService articleService) {
        this.articleService = articleService;
    }

    @GetMapping
    public List<ArticleSummary> search(@RequestParam("q") String query) {
        String keyword = query.strip();
        if (keyword.isEmpty() || keyword.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "搜索关键词长度须为 1 至 100");
        }
        return articleService.searchPublished(keyword);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Article> detail(@PathVariable("id") long id) {
        return ResponseEntity.of(articleService.findPublishedById(id));
    }
}
