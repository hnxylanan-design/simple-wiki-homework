package com.simplewiki.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.simplewiki.auth.UserSession;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.PageResult;
import com.simplewiki.dto.SubmitArticleRequest;
import com.simplewiki.entity.ArticleEntity;
import com.simplewiki.entity.ArticleStatus;
import com.simplewiki.entity.Category;
import com.simplewiki.mapper.ArticleMapper;
import com.simplewiki.mapper.CategoryMapper;
import com.simplewiki.service.ArticleService;
import com.simplewiki.vo.ArticleDetailVO;
import com.simplewiki.vo.ArticlePublicVO;
import com.simplewiki.vo.ArticleSubmissionVO;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ArticleServiceImpl implements ArticleService {
    private final ArticleMapper articles;
    private final CategoryMapper categories;

    private LambdaQueryWrapper<ArticleEntity> published(String keyword, Long categoryId) {
        LambdaQueryWrapper<ArticleEntity> query = Wrappers.<ArticleEntity>lambdaQuery()
                .eq(ArticleEntity::getStatus, ArticleStatus.PUBLISHED)
                .eq(categoryId != null, ArticleEntity::getCategoryId, categoryId);
        if (keyword != null && !keyword.isBlank()) {
            String term = keyword.strip();
            query.and(match -> match.like(ArticleEntity::getTitle, term).or().like(ArticleEntity::getSummary, term));
        }
        return query;
    }

    private LambdaQueryWrapper<ArticleEntity> summaries(String keyword, Long categoryId) {
        return published(keyword, categoryId).select(ArticleEntity::getId, ArticleEntity::getTitle,
                ArticleEntity::getSummary, ArticleEntity::getCategoryId, ArticleEntity::getSourceUrl);
    }

    @Override
    public List<ArticlePublicVO> searchPublished(String keyword) {
        String term = requireText(keyword, "搜索关键词", 100);
        return publicList(articles.selectList(summaries(term, null)
                .orderByAsc(ArticleEntity::getTitle, ArticleEntity::getId).last("LIMIT 50")));
    }

    @Override
    public List<ArticlePublicVO> listPublished() {
        return publicList(articles.selectList(summaries(null, null)
                .orderByDesc(ArticleEntity::getId).last("LIMIT 100")));
    }

    private List<ArticlePublicVO> publicList(List<ArticleEntity> rows) {
        Map<Long, String> names = categoryNames(rows);
        return rows.stream().map(row -> publicView(row, names.get(row.getCategoryId()))).toList();
    }

    @Override
    public PageResult<ArticlePublicVO> publishedPage(long current, long size, String keyword, Long categoryId) {
        Page<ArticleEntity> page = articles.selectPage(pageRequest(current, size),
                summaries(keyword, categoryId).orderByDesc(ArticleEntity::getId));
        Map<Long, String> names = categoryNames(page.getRecords());
        return PageResult.from(page.convert(row -> publicView(row, names.get(row.getCategoryId()))));
    }

    @Override
    public ArticleDetailVO detail(long id) {
        ArticleEntity row = articles.selectOne(published(null, null).eq(ArticleEntity::getId, id));
        if (row == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "词条不存在");
        }
        return new ArticleDetailVO(id, row.getTitle(), row.getSummary(), row.getBody(), row.getCategoryId(),
                categoryName(row), row.getSourceUrl(), row.getAuthorName(), row.getReviewedAt());
    }

    @Override
    @Transactional
    public ArticleSubmissionVO submit(SubmitArticleRequest request, UserSession author) {
        if (request == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请填写词条标题、摘要与正文");
        }
        ArticleEntity row = new ArticleEntity();
        row.setTitle(requireText(request.title(), "词条标题", 180));
        row.setSummary(requireText(request.summary(), "词条摘要", 500));
        row.setBody(requireText(request.body(), "词条正文", 20000));
        long categoryId = request.categoryId() == null ? 5L : request.categoryId();
        Category category = categories.selectOne(Wrappers.<Category>lambdaQuery()
                .eq(Category::getId, categoryId).last("FOR SHARE"));
        if (category == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "所选分类不存在");
        }
        row.setCategoryId(categoryId);
        row.setSlug("art-" + UUID.randomUUID());
        row.setStatus(ArticleStatus.PENDING);
        row.setAuthorUsername(author.username());
        row.setAuthorName(author.displayName());
        articles.insert(row);
        return submission(articles.selectById(row.getId()), category.getName());
    }

    @Override
    public PageResult<ArticleSubmissionVO> mine(long current, long size, UserSession author, ArticleStatus status,
                                                String keyword, Long categoryId) {
        LambdaQueryWrapper<ArticleEntity> query = Wrappers.<ArticleEntity>lambdaQuery()
                .eq(ArticleEntity::getAuthorUsername, author.username())
                .eq(status != null, ArticleEntity::getStatus, status)
                .eq(categoryId != null, ArticleEntity::getCategoryId, categoryId);
        if (keyword != null && !keyword.isBlank()) {
            String term = requireText(keyword, "搜索关键词", 100);
            query.and(match -> match.like(ArticleEntity::getTitle, term).or().like(ArticleEntity::getSummary, term));
        }
        return submissionPage(current, size, query.orderByDesc(ArticleEntity::getCreatedAt, ArticleEntity::getId));
    }

    @Override
    public PageResult<ArticleSubmissionVO> pending(long current, long size) {
        return submissionPage(current, size, Wrappers.<ArticleEntity>lambdaQuery()
                .eq(ArticleEntity::getStatus, ArticleStatus.PENDING)
                .orderByAsc(ArticleEntity::getCreatedAt, ArticleEntity::getId));
    }

    @Override
    public PageResult<ArticleSubmissionVO> reviewPage(long current, long size, String status, String keyword,
                                                      Long categoryId) {
        if (!Set.of("", "PENDING", "PUBLISHED", "REJECTED", "OFFLINE").contains(status)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "未知的审核状态");
        }
        String term = keyword.isBlank() ? "" : requireText(keyword, "搜索关键词", 100);
        return submissionPage(articles.selectReviewPage(pageRequest(current, size), status, term, categoryId));
    }

    private PageResult<ArticleSubmissionVO> submissionPage(long current, long size,
                                                          LambdaQueryWrapper<ArticleEntity> query) {
        return submissionPage(articles.selectPage(pageRequest(current, size), query));
    }

    private PageResult<ArticleSubmissionVO> submissionPage(Page<ArticleEntity> page) {
        Map<Long, String> names = categoryNames(page.getRecords());
        return PageResult.from(page.convert(row -> submission(row, names.get(row.getCategoryId()))));
    }

    private Page<ArticleEntity> pageRequest(long current, long size) {
        if (current < 1 || size < 1 || current - 1 > Long.MAX_VALUE / size) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "分页参数超出有效范围");
        }
        return new Page<>(current, size);
    }

    @Override
    @Transactional
    public ArticleSubmissionVO approve(long id, UserSession reviewer) {
        return review(id, reviewer, ArticleStatus.PUBLISHED, null);
    }

    @Override
    @Transactional
    public ArticleSubmissionVO reject(long id, String reason, UserSession reviewer) {
        return review(id, reviewer, ArticleStatus.REJECTED, requireText(reason, "驳回原因", 500));
    }

    private ArticleSubmissionVO review(long id, UserSession reviewer, ArticleStatus status, String reason) {
        LambdaUpdateWrapper<ArticleEntity> update = Wrappers.<ArticleEntity>lambdaUpdate()
                .eq(ArticleEntity::getId, id).eq(ArticleEntity::getStatus, ArticleStatus.PENDING)
                .set(ArticleEntity::getStatus, status).set(ArticleEntity::getRejectReason, reason)
                .set(ArticleEntity::getReviewerUsername, reviewer.username())
                .set(ArticleEntity::getReviewerName, reviewer.displayName())
                .set(ArticleEntity::getReviewedAt, LocalDateTime.now());
        if (articles.update(null, update) == 0) {
            throw stateError(id, "仅待审核词条可以审核");
        }
        ArticleEntity row = articles.selectById(id);
        return submission(row, categoryName(row));
    }

    @Override
    @Transactional
    public void offline(long id) {
        int changed = articles.delete(Wrappers.<ArticleEntity>lambdaQuery().eq(ArticleEntity::getId, id)
                .in(ArticleEntity::getStatus, ArticleStatus.PUBLISHED, ArticleStatus.PENDING));
        if (changed == 0) {
            throw stateError(id, "仅已发布或待审词条可以下架");
        }
    }

    @Override
    @Transactional
    public void withdraw(long id, UserSession author) {
        if (articles.withdraw(id, author.username()) != 0) {
            return;
        }
        ArticleEntity row = articles.selectById(id);
        if (row == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "词条不存在");
        }
        if (!author.username().equals(row.getAuthorUsername())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "仅投稿人可以撤回词条");
        }
        throw new BusinessException(HttpStatus.CONFLICT, "仅待审核词条可以撤回");
    }

    @Override
    @Transactional
    public ArticleSubmissionVO restore(long id) {
        ArticleEntity row = articles.selectRawById(id);
        if (row == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "词条不存在");
        }
        if (articles.restore(id) == 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "仅已下架词条可以恢复");
        }
        ArticleEntity restored = articles.selectById(id);
        return submission(restored, categoryName(restored));
    }

    private BusinessException stateError(long id, String message) {
        if (articles.selectById(id) == null) {
            return new BusinessException(HttpStatus.NOT_FOUND, "词条不存在");
        }
        return new BusinessException(HttpStatus.CONFLICT, message);
    }

    private String categoryName(ArticleEntity row) {
        Category category = categories.selectById(row.getCategoryId());
        return category == null ? null : category.getName();
    }

    private Map<Long, String> categoryNames(List<ArticleEntity> rows) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        Set<Long> ids = rows.stream().map(ArticleEntity::getCategoryId).collect(Collectors.toSet());
        return categories.selectByIds(ids).stream().collect(Collectors.toMap(Category::getId, Category::getName));
    }

    private ArticlePublicVO publicView(ArticleEntity row, String categoryName) {
        return new ArticlePublicVO(row.getId(), row.getTitle(), row.getSummary(), row.getCategoryId(),
                categoryName, row.getSourceUrl());
    }

    private ArticleSubmissionVO submission(ArticleEntity row, String categoryName) {
        return new ArticleSubmissionVO(row.getId(), row.getSlug(), row.getTitle(), row.getSummary(),
                row.getBody(), row.getStatus(), row.getCategoryId(), categoryName, row.getSourceUrl(),
                row.getAuthorUsername(), row.getAuthorName(), row.getReviewerUsername(), row.getReviewerName(),
                row.getRejectReason(), row.getCreatedAt(), row.getUpdatedAt(), row.getReviewedAt(),
                Integer.valueOf(1).equals(row.getIsDeleted()));
    }

    private static String requireText(String raw, String label, int maxLength) {
        String value = raw == null ? "" : raw.strip();
        if (value.isEmpty() || value.codePointCount(0, value.length()) > maxLength) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, label + "须为 1 至 " + maxLength + " 个字符");
        }
        return value;
    }
}
