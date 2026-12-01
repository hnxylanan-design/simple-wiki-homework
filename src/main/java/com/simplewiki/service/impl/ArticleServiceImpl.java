package com.simplewiki.service.impl;

import com.simplewiki.auth.UserSession;
import com.simplewiki.dto.RejectArticleRequest;
import com.simplewiki.dto.SubmitArticleRequest;
import com.simplewiki.entity.Article;
import com.simplewiki.entity.ArticleStatus;
import com.simplewiki.entity.ArticleSubmission;
import com.simplewiki.entity.ArticleSummary;
import com.simplewiki.mapper.ArticleMapper;
import com.simplewiki.service.ArticleService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ArticleServiceImpl implements ArticleService {

    private static final int MAX_TITLE_LENGTH = 180;
    private static final int MAX_SUMMARY_LENGTH = 500;
    private static final int MAX_BODY_LENGTH = 20000;
    private static final int MAX_REJECT_REASON_LENGTH = 500;

    private final ArticleMapper articleMapper;

    public ArticleServiceImpl(ArticleMapper articleMapper) {
        this.articleMapper = articleMapper;
    }

    @Override
    public List<ArticleSummary> searchPublished(String keyword) {
        return articleMapper.searchPublished(keyword);
    }

    @Override
    public List<ArticleSummary> listPublished() {
        return articleMapper.listPublished();
    }

    @Override
    public Optional<Article> findPublishedById(long id) {
        return articleMapper.findPublishedById(id);
    }

    @Override
    @Transactional
    public ArticleSubmission submit(SubmitArticleRequest request, UserSession author) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请填写词条标题、摘要与正文");
        }
        String title = requireText(request.title(), "词条标题", MAX_TITLE_LENGTH);
        String summary = requireText(request.summary(), "词条摘要", MAX_SUMMARY_LENGTH);
        String body = requireText(request.body(), "词条正文", MAX_BODY_LENGTH);

        ArticleSubmission entity = new ArticleSubmission();
        entity.setSlug("art-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        entity.setTitle(title);
        entity.setSummary(summary);
        entity.setBody(body);
        entity.setStatus(ArticleStatus.PENDING);
        entity.setAuthorUsername(author.username());
        entity.setAuthorName(author.displayName());

        articleMapper.insertPending(entity);
        return articleMapper.findById(entity.getId()).orElse(entity);
    }

    @Override
    public List<ArticleSubmission> findByAuthor(UserSession author) {
        return articleMapper.findByAuthor(author.username());
    }

    @Override
    public List<ArticleSubmission> findPending() {
        return articleMapper.findPending();
    }

    @Override
    @Transactional
    public ArticleSubmission approve(long id, UserSession reviewer) {
        int updated = articleMapper.approvePending(id, reviewer.username(), reviewer.displayName());
        return loadAfterReviewOrThrow(id, updated);
    }

    @Override
    @Transactional
    public ArticleSubmission reject(long id, RejectArticleRequest request, UserSession reviewer) {
        String reason = requireText(request == null ? null : request.reason(), "驳回原因", MAX_REJECT_REASON_LENGTH);
        int updated = articleMapper.rejectPending(id, reviewer.username(), reviewer.displayName(), reason);
        return loadAfterReviewOrThrow(id, updated);
    }

    private ArticleSubmission loadAfterReviewOrThrow(long id, int updatedRows) {
        ArticleSubmission current = articleMapper.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "词条不存在"));
        if (updatedRows == 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "该词条已处理（当前状态：" + current.getStatus().label() + "），不能重复审核"
            );
        }
        return current;
    }

    private static String requireText(String raw, String fieldLabel, int maxLength) {
        String value = raw == null ? "" : raw.strip();
        if (value.isEmpty() || value.length() > maxLength) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldLabel + "不能为空且长度不能超过 " + maxLength + " 个字符"
            );
        }
        return value;
    }
}
