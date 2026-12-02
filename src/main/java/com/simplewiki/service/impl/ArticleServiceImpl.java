package com.simplewiki.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.simplewiki.auth.UserSession;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.PageResult;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simplewiki.dto.RevisionRequest;
import com.simplewiki.dto.SubmitArticleRequest;
import com.simplewiki.entity.ArticleVersion;
import com.simplewiki.mapper.ArticleVersionMapper;
import com.simplewiki.mapper.ActivityMapper;
import com.simplewiki.vo.VersionDetailVO;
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
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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
    private final ArticleVersionMapper versions;
    private final ActivityMapper activity;
    private final ObjectMapper json;

    private LambdaQueryWrapper<ArticleEntity> published(String keyword, Long categoryId) {
        LambdaQueryWrapper<ArticleEntity> query = Wrappers.<ArticleEntity>lambdaQuery()
                .eq(ArticleEntity::getStatus, ArticleStatus.PUBLISHED)
                .isNull(ArticleEntity::getRevisionOf).isNull(ArticleEntity::getMergedInto);
        if (categoryId != null) query.in(ArticleEntity::getCategoryId, categoryBranch(categoryId));
        if (keyword != null && !keyword.isBlank()) {
            String term = requireText(keyword, "搜索关键词", 100).replace("!", "!!").replace("%", "!%").replace("_", "!_");
            query.apply("(title LIKE CONCAT('%', {0}, '%') ESCAPE '!' OR summary LIKE CONCAT('%', {0}, '%') ESCAPE '!')", term);
        }
        return query;
    }

    private Set<Long> categoryBranch(long root) {
        List<Category> rows = categories.selectList(Wrappers.<Category>lambdaQuery()
                .select(Category::getId, Category::getParentId).isNotNull(Category::getParentId));
        Map<Long, List<Category>> children = rows.stream().collect(Collectors.groupingBy(Category::getParentId));
        Set<Long> result = new LinkedHashSet<>();
        var queue = new ArrayDeque<Long>();
        queue.add(root);
        while (!queue.isEmpty()) {
            Long parent = queue.removeFirst();
            if (result.add(parent)) children.getOrDefault(parent, List.of()).forEach(child -> queue.add(child.getId()));
        }
        return result;
    }

    private LambdaQueryWrapper<ArticleEntity> summaries(String keyword, Long categoryId) {
        return published(keyword, categoryId).select(ArticleEntity::getId, ArticleEntity::getTitle,
                ArticleEntity::getSummary, ArticleEntity::getCategoryId, ArticleEntity::getSourceUrl, ArticleEntity::getAliases, ArticleEntity::getVersion);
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
    @Transactional(readOnly = true)
    public ArticleDetailVO detail(long id) {
        ArticleEntity row = publicArticle(id);
        return new ArticleDetailVO(row.getId(), row.getTitle(), row.getSummary(), row.getBody(), row.getCategoryId(),
                categoryName(row), row.getSourceUrl(), row.getAuthorName(), row.getReviewedAt(),
                row.getAliases(), readInfo(row.getBasicInfo()), row.getVersion());
    }

    private ArticleEntity publicArticle(long id) {
        ArticleEntity row = publishedRow(id);
        return row.getMergedInto() == null ? row : publishedRow(row.getMergedInto());
    }

    private ArticleEntity publishedRow(long id) {
        ArticleEntity row = articles.selectById(id);
        if (row == null || row.getStatus() != ArticleStatus.PUBLISHED || row.getRevisionOf() != null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "词条不存在");
        }
        return row;
    }

    private ArticleEntity historicalArticle(long id) {
        ArticleEntity row = publishedRow(id);
        if (row.getMergedInto() != null) publishedRow(row.getMergedInto());
        return row;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ArticleVersion.Archive> archives(long id) {
        ArticleEntity row = publicArticle(id);
        return articles.selectList(Wrappers.<ArticleEntity>lambdaQuery()
                .select(ArticleEntity::getId, ArticleEntity::getTitle)
                .eq(ArticleEntity::getMergedInto, row.getId()).orderByAsc(ArticleEntity::getId))
                .stream().map(old -> new ArticleVersion.Archive(old.getId(), old.getTitle())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ArticleVersion.Summary> history(long id) {
        ArticleEntity row = historicalArticle(id);
        List<ArticleVersion.Summary> history = versions.history(id);
        return history.isEmpty() ? List.of(new ArticleVersion.Summary(row.getVersion(), row.getTitle(),
                row.getAuthorName(), publishedAt(row), "已有公开版本")) : history;
    }

    @Override
    @Transactional(readOnly = true)
    public VersionDetailVO version(long id, int number) {
        return versionOf(historicalArticle(id), number);
    }

    @Override
    @Transactional(readOnly = true)
    public VersionDetailVO reviewBase(long id) {
        ArticleEntity row = articles.selectById(id);
        if (row == null || row.getRevisionOf() == null || row.getStatus() == ArticleStatus.DRAFT) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "修订不存在");
        }
        ArticleEntity target = articles.selectById(row.getRevisionOf());
        if (target == null) throw new BusinessException(HttpStatus.NOT_FOUND, "原词条不可用");
        return versionOf(target, row.getBaseVersion());
    }

    private VersionDetailVO versionOf(ArticleEntity row, int number) {
        ArticleVersion version = versions.find(row.getId(), number);
        if (version != null) {
            return new VersionDetailVO(number, version.title(), version.summary(), version.body(),
                    version.categoryId(), version.sourceUrl(), version.aliases(), readInfo(version.basicInfo()),
                    version.authorName(), version.reviewedAt(), version.changeNote());
        }
        if (number != row.getVersion()) throw new BusinessException(HttpStatus.NOT_FOUND, "版本不存在");
        return new VersionDetailVO(number, row.getTitle(), row.getSummary(), row.getBody(), row.getCategoryId(),
                row.getSourceUrl(), row.getAliases(), readInfo(row.getBasicInfo()), row.getAuthorName(),
                publishedAt(row), "已有公开版本");
    }

    private LocalDateTime publishedAt(ArticleEntity row) {
        return row.getReviewedAt() == null ? row.getCreatedAt() : row.getReviewedAt();
    }

    @Override
    @Transactional
    public ArticleSubmissionVO submit(SubmitArticleRequest request, UserSession author) {
        ArticleEntity row = content(request, false);
        createSubmission(row, author);
        return submission(articles.selectById(row.getId()), categoryName(row));
    }

    @Override
    @Transactional
    public ArticleSubmissionVO revise(long id, RevisionRequest request, UserSession author) {
        ArticleEntity target = publicArticle(id);
        if (request == null || request.baseVersion() == null || request.baseVersion() < 1) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择修订基准版本");
        }
        if (!request.draft() && !request.baseVersion().equals(target.getVersion())) {
            throw new BusinessException(HttpStatus.CONFLICT, "公开版本已更新，请基于当前版本发起修订");
        }
        versionOf(target, request.baseVersion());
        ArticleEntity row = content(request.content(), request.draft());
        row.setRevisionOf(target.getId());
        row.setBaseVersion(request.baseVersion());
        row.setChangeNote(request.draft() ? optionalText(request.changeNote(), "修改说明", 500)
                : requireText(request.changeNote(), "修改说明", 500));
        if (request.draft()) row.setStatus(ArticleStatus.DRAFT);
        if (request.draftId() == null) {
            createSubmission(row, author);
        } else {
            ArticleEntity stored = ownDraft(articles.lock(request.draftId()), author);
            if (!target.getId().equals(stored.getRevisionOf())) {
                throw new BusinessException(HttpStatus.CONFLICT, "草稿对应其他词条");
            }
            row.setId(stored.getId());
            articles.saveDraft(row.getId(), row);
        }
        return submission(articles.selectById(row.getId()), categoryName(row));
    }

    @Override
    public ArticleSubmissionVO draft(long id, UserSession author) {
        ArticleEntity row = ownDraft(articles.selectById(id), author);
        return submission(row, categoryName(row));
    }

    @Override
    @Transactional
    public void deleteDraft(long id, UserSession author) {
        ownDraft(articles.lock(id), author);
        articles.deleteById(id);
    }

    private ArticleEntity ownDraft(ArticleEntity row, UserSession author) {
        if (row == null || row.getStatus() != ArticleStatus.DRAFT
                || !author.username().equals(row.getAuthorUsername())) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "草稿不存在");
        }
        return row;
    }

    private ArticleEntity content(SubmitArticleRequest request, boolean draft) {
        if (request == null) throw new BusinessException(HttpStatus.BAD_REQUEST, "请填写词条内容");
        ArticleEntity row = new ArticleEntity();
        row.setTitle(draft ? optionalText(request.title(), "词条标题", 180) : requireText(request.title(), "词条标题", 180));
        row.setSummary(draft ? optionalText(request.summary(), "词条摘要", 500) : requireText(request.summary(), "词条摘要", 500));
        row.setBody(draft ? optionalText(request.body(), "词条正文", 20000) : requireText(request.body(), "词条正文", 20000));
        long categoryId = request.categoryId() == null ? 5L : request.categoryId();
        if (categories.selectOne(Wrappers.<Category>lambdaQuery()
                .eq(Category::getId, categoryId).last("FOR SHARE")) == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "所选分类不存在");
        }
        row.setCategoryId(categoryId);
        row.setAliases(optionalText(request.aliases(), "别名", 500));
        row.setBasicInfo(writeInfo(request.basicInfo()));
        row.setStatus(ArticleStatus.PENDING);
        return row;
    }

    private void createSubmission(ArticleEntity row, UserSession author) {
        row.setSlug("art-" + UUID.randomUUID());
        row.setAuthorUsername(author.username());
        row.setAuthorName(author.displayName());
        articles.insert(row);
    }

    private Map<String, String> readInfo(String value) {
        if (value == null) return Map.of();
        try {
            return json.readValue(value, new TypeReference<LinkedHashMap<String, String>>() {});
        } catch (JsonProcessingException unexpected) {
            throw new IllegalStateException("基础信息读取失败", unexpected);
        }
    }

    private String writeInfo(Map<String, String> value) {
        if (value == null || value.isEmpty()) return null;
        if (value.size() > 12) throw new BusinessException(HttpStatus.BAD_REQUEST, "基础信息最多 12 项");
        Map<String, String> clean = new LinkedHashMap<>();
        value.forEach((key, text) -> clean.put(requireText(key, "信息名称", 40), requireText(text, "信息内容", 200)));
        try {
            return json.writeValueAsString(clean);
        } catch (JsonProcessingException unexpected) {
            throw new IllegalStateException("基础信息保存失败", unexpected);
        }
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
        ArticleEntity change = articles.lock(id);
        if (change == null || change.getStatus() != ArticleStatus.PENDING) {
            throw stateError(id, "仅待审核词条可以审核");
        }
        if (change.getRevisionOf() == null) {
            ArticleSubmissionVO published = review(id, reviewer, ArticleStatus.PUBLISHED, null);
            versions.snapshot(id, change.getAuthorName(), "首次发布");
            return published;
        }
        ArticleEntity target = articles.lock(change.getRevisionOf());
        if (target == null || target.getStatus() != ArticleStatus.PUBLISHED || target.getMergedInto() != null
                || !target.getVersion().equals(change.getBaseVersion())) {
            throw new BusinessException(HttpStatus.CONFLICT, "公开版本已变更，请驳回并请编辑者重新发起修订");
        }
        if (versions.find(target.getId(), target.getVersion()) == null) {
            versions.snapshot(target.getId(), target.getAuthorName(), "已有公开版本");
        }
        ArticleSubmissionVO published = review(id, reviewer, ArticleStatus.PUBLISHED, null);
        articles.update(null, Wrappers.<ArticleEntity>lambdaUpdate().eq(ArticleEntity::getId, target.getId())
                .set(ArticleEntity::getTitle, change.getTitle()).set(ArticleEntity::getSummary, change.getSummary())
                .set(ArticleEntity::getBody, change.getBody()).set(ArticleEntity::getCategoryId, change.getCategoryId())
                .set(ArticleEntity::getAliases, change.getAliases()).set(ArticleEntity::getBasicInfo, change.getBasicInfo())
                .set(ArticleEntity::getVersion, target.getVersion() + 1)
                .set(ArticleEntity::getReviewedAt, published.reviewedAt()));
        versions.snapshot(target.getId(), change.getAuthorName(), change.getChangeNote());
        return published;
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
        if (row.getAuthorUsername() != null) {
            boolean approved = status == ArticleStatus.PUBLISHED;
            activity.notifyUser(row.getAuthorUsername(), "《" + row.getTitle() + "》的"
                    + (row.getRevisionOf() == null ? "投稿" : "修订")
                    + (approved ? "已通过并发布。" : "被驳回：" + reason),
                    approved ? "ARTICLE" : "SUBMISSIONS",
                    approved ? (row.getRevisionOf() == null ? row.getId() : row.getRevisionOf()) : null);
        }
        return submission(row, categoryName(row));
    }

    @Override
    @Transactional
    public void offline(long id) {
        int changed = articles.delete(Wrappers.<ArticleEntity>lambdaQuery().eq(ArticleEntity::getId, id)
                .isNull(ArticleEntity::getMergedInto).and(query -> query.eq(ArticleEntity::getStatus, ArticleStatus.PENDING)
                        .or(canonical -> canonical.eq(ArticleEntity::getStatus, ArticleStatus.PUBLISHED)
                                .isNull(ArticleEntity::getRevisionOf))));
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
                categoryName, row.getSourceUrl(), row.getAliases(), row.getVersion());
    }

    private ArticleSubmissionVO submission(ArticleEntity row, String categoryName) {
        return new ArticleSubmissionVO(row.getId(), row.getSlug(), row.getTitle(), row.getSummary(),
                row.getBody(), row.getStatus(), row.getCategoryId(), categoryName, row.getSourceUrl(),
                row.getAuthorUsername(), row.getAuthorName(), row.getReviewerUsername(), row.getReviewerName(),
                row.getRejectReason(), row.getCreatedAt(), row.getUpdatedAt(), row.getReviewedAt(),
                Integer.valueOf(1).equals(row.getIsDeleted()), row.getAliases(), readInfo(row.getBasicInfo()),
                row.getRevisionOf(), row.getBaseVersion(), row.getChangeNote());
    }

    private static String optionalText(String raw, String label, int maxLength) {
        return raw == null || raw.isBlank() ? "" : requireText(raw, label, maxLength);
    }

    private static String requireText(String raw, String label, int maxLength) {
        String value = raw == null ? "" : raw.strip();
        if (value.isEmpty() || value.codePointCount(0, value.length()) > maxLength) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, label + "须为 1 至 " + maxLength + " 个字符");
        }
        return value;
    }
}
