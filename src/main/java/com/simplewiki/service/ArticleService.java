package com.simplewiki.service;

import com.simplewiki.entity.Article;
import com.simplewiki.entity.ArticleSummary;

import java.util.List;
import java.util.Optional;

public interface ArticleService {

    List<ArticleSummary> searchPublished(String keyword);

    Optional<Article> findPublishedById(long id);
}
