package com.simplewiki.service;

import com.simplewiki.auth.UserSession;
import com.simplewiki.dto.RejectArticleRequest;
import com.simplewiki.dto.SubmitArticleRequest;
import com.simplewiki.entity.Article;
import com.simplewiki.entity.ArticleSubmission;
import com.simplewiki.entity.ArticleSummary;

import java.util.List;
import java.util.Optional;

public interface ArticleService {

    List<ArticleSummary> searchPublished(String keyword);

    List<ArticleSummary> listPublished();

    Optional<Article> findPublishedById(long id);

    ArticleSubmission submit(SubmitArticleRequest request, UserSession author);

    List<ArticleSubmission> findByAuthor(UserSession author);

    List<ArticleSubmission> findPending();

    ArticleSubmission approve(long id, UserSession reviewer);

    ArticleSubmission reject(long id, RejectArticleRequest request, UserSession reviewer);
}
