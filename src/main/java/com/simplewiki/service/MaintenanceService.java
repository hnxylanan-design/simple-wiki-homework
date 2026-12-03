package com.simplewiki.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.InputText;
import com.simplewiki.common.PageResult;
import com.simplewiki.entity.ArticleEntity;
import com.simplewiki.entity.ArticleStatus;
import com.simplewiki.entity.ArticleVersion;
import com.simplewiki.entity.Category;
import com.simplewiki.mapper.ArticleMapper;
import com.simplewiki.mapper.ArticleVersionMapper;
import com.simplewiki.mapper.CategoryMapper;
import com.simplewiki.mapper.MaintenanceMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MaintenanceService {
    private final ArticleMapper articles;
    private final ArticleVersionMapper versions;
    private final CategoryMapper categories;
    private final MaintenanceMapper maintenance;

    public PageResult<MaintenanceMapper.Operation> history(long current, long size) {
        return PageResult.from(maintenance.history(ActivityService.page(current, size)));
    }

    @Transactional
    public void categorize(List<Long> ids, long categoryId, String actor) {
        if (ids == null || ids.isEmpty() || ids.size() > 100
                || ids.stream().anyMatch(id -> id == null || id < 1)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择 1 至 100 篇已发布词条");
        }
        Category category = categories.selectOne(Wrappers.<Category>lambdaQuery()
                .eq(Category::getId, categoryId).last("FOR SHARE"));
        if (category == null) throw notFound("目标分类不存在");
        List<String> changes = new ArrayList<>();
        for (long id : ids.stream().distinct().sorted().toList()) {
            ArticleEntity row = canonical(articles.lock(id));
            if (row.getCategoryId().equals(categoryId)) continue;
            ensureSnapshot(row);
            articles.update(null, Wrappers.<ArticleEntity>lambdaUpdate().eq(ArticleEntity::getId, id)
                    .set(ArticleEntity::getCategoryId, categoryId)
                    .set(ArticleEntity::getVersion, row.getVersion() + 1)
                    .set(ArticleEntity::getReviewedAt, LocalDateTime.now()));
            versions.snapshot(id, row.getAuthorName(), row.getAuthorUsername(), "重新归类至「" + category.getName() + "」");
            changes.add(label(row));
        }
        if (!changes.isEmpty()) {
            maintenance.log("ARTICLE_CATEGORIZE", actor, "将 " + String.join("、", changes)
                    + " 归入「" + category.getName() + "」（#" + categoryId + "）");
        }
    }

    @Transactional(readOnly = true)
    public MergePreview previewMerge(long sourceId, long targetId) {
        requireDifferent(sourceId, targetId);
        ArticleEntity source = canonical(articles.selectById(sourceId));
        ArticleEntity target = canonical(articles.selectById(targetId));
        return new MergePreview(object(source), object(target), mergeAliases(target, source),
                maintenance.referencingArticles(sourceId), maintenance.oldLinks(sourceId) + 1,
                maintenance.favoriteUsers(sourceId), maintenance.comments(sourceId));
    }

    @Transactional
    public void merge(long sourceId, long targetId, int sourceVersion, int targetVersion, String actor) {
        requireDifferent(sourceId, targetId);
        ArticleEntity first = canonical(articles.lock(Math.min(sourceId, targetId)));
        ArticleEntity second = canonical(articles.lock(Math.max(sourceId, targetId)));
        ArticleEntity source = first.getId() == sourceId ? first : second;
        ArticleEntity target = first.getId() == targetId ? first : second;
        requireVersion(source, sourceVersion);
        requireVersion(target, targetVersion);
        String aliases = mergeAliases(target, source);
        ensureSnapshot(source);
        ensureSnapshot(target);
        maintenance.redirect(sourceId, targetId);
        articles.update(null, Wrappers.<ArticleEntity>lambdaUpdate().eq(ArticleEntity::getId, targetId)
                .set(ArticleEntity::getAliases, aliases)
                .set(ArticleEntity::getVersion, target.getVersion() + 1)
                .set(ArticleEntity::getReviewedAt, LocalDateTime.now()));
        versions.snapshot(targetId, target.getAuthorName(), target.getAuthorUsername(), "合并重复词条 " + label(source));
        maintenance.log("ARTICLE_MERGE", actor, "将 " + label(source) + " 合并到 " + label(target)
                + "，旧地址指向保留词条");
    }

    @Transactional(readOnly = true)
    public RollbackPreview previewRollback(long id, int version) {
        ArticleEntity article = canonical(articles.selectById(id));
        ArticleVersion snapshot = olderVersion(article, version);
        return new RollbackPreview(object(article), snapshot.version(), snapshot.title(),
                maintenance.referencingArticles(id), maintenance.favoriteUsers(id), article.getVersion() + 1);
    }

    @Transactional
    public void rollback(long id, int version, int currentVersion, String actor) {
        ArticleEntity article = canonical(articles.lock(id));
        requireVersion(article, currentVersion);
        ArticleVersion snapshot = olderVersion(article, version);
        var aliases = new LinkedHashSet<String>();
        addAliases(aliases, snapshot.aliases());
        for (ArticleEntity archive : archives(id)) {
            aliases.add(archive.getTitle());
            addAliases(aliases, archive.getAliases());
        }
        aliases.remove(snapshot.title());
        String restoredAliases = InputText.optional(String.join("、", aliases), "回退后的别名", 500);

        ensureSnapshot(article);
        articles.update(null, Wrappers.<ArticleEntity>lambdaUpdate().eq(ArticleEntity::getId, id)
                .set(ArticleEntity::getTitle, snapshot.title()).set(ArticleEntity::getSummary, snapshot.summary())
                .set(ArticleEntity::getBody, snapshot.body()).set(ArticleEntity::getAliases, restoredAliases)
                .set(ArticleEntity::getBasicInfo, snapshot.basicInfo()).set(ArticleEntity::getSourceUrl, snapshot.sourceUrl())
                .set(ArticleEntity::getVersion, article.getVersion() + 1)
                .set(ArticleEntity::getReviewedAt, LocalDateTime.now()));
        String authorUsername = snapshot.authorUsername();
        if (authorUsername == null && Objects.equals(snapshot.authorName(), article.getAuthorName())) {
            authorUsername = article.getAuthorUsername();
        }
        versions.snapshot(id, snapshot.authorName(), authorUsername, "回退至 v" + version);
        maintenance.log("ARTICLE_ROLLBACK", actor, label(article) + " 将 v" + version + " 的内容发布为 v"
                + (article.getVersion() + 1) + "，保留原 v" + currentVersion);
    }

    private List<ArticleEntity> archives(long target) {
        return articles.selectList(Wrappers.<ArticleEntity>lambdaQuery()
                .select(ArticleEntity::getId, ArticleEntity::getTitle, ArticleEntity::getAliases)
                .eq(ArticleEntity::getMergedInto, target).orderByAsc(ArticleEntity::getId));
    }

    private String mergeAliases(ArticleEntity target, ArticleEntity source) {
        var aliases = new LinkedHashSet<String>();
        addAliases(aliases, target.getAliases());
        aliases.add(source.getTitle());
        addAliases(aliases, source.getAliases());
        for (ArticleEntity archive : archives(source.getId())) {
            aliases.add(archive.getTitle());
            addAliases(aliases, archive.getAliases());
        }
        aliases.remove(target.getTitle());
        return InputText.optional(String.join("、", aliases), "合并后的别名", 500);
    }

    private static void addAliases(LinkedHashSet<String> values, String text) {
        if (text == null) return;
        for (String part : text.split("[、,，;；\\n]")) {
            if (!part.isBlank()) values.add(part.strip());
        }
    }

    private ArticleEntity canonical(ArticleEntity article) {
        if (article == null || article.getStatus() != ArticleStatus.PUBLISHED || article.getRevisionOf() != null) {
            throw notFound("已发布词条不存在");
        }
        if (article.getMergedInto() != null) {
            throw new BusinessException(HttpStatus.CONFLICT, "该词条已合并，请选择当前保留词条");
        }
        return article;
    }

    private ArticleVersion olderVersion(ArticleEntity row, int version) {
        if (version < 1 || version >= row.getVersion()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择早于当前版本的历史版本");
        }
        ArticleVersion snapshot = versions.find(row.getId(), version);
        if (snapshot == null) throw notFound("历史版本不存在");
        return snapshot;
    }

    private void ensureSnapshot(ArticleEntity row) {
        if (versions.find(row.getId(), row.getVersion()) == null) {
            versions.snapshot(row.getId(), row.getAuthorName(), row.getAuthorUsername(), "已有公开版本");
        }
    }

    private static void requireDifferent(long source, long target) {
        if (source < 1 || target < 1 || source == target) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "请选择两个不同的已发布词条");
        }
    }

    private static void requireVersion(ArticleEntity article, int expected) {
        if (!Objects.equals(article.getVersion(), expected)) {
            throw new BusinessException(HttpStatus.CONFLICT, "词条版本已更新，请重新查看影响");
        }
    }

    private static BusinessException notFound(String message) {
        return new BusinessException(HttpStatus.NOT_FOUND, message);
    }

    private static String label(ArticleEntity article) {
        return "《" + article.getTitle() + "》（#" + article.getId() + "）";
    }

    private static ArticleObject object(ArticleEntity row) {
        return new ArticleObject(row.getId(), row.getTitle(), row.getCategoryId(), row.getVersion());
    }

    public record ArticleObject(long id, String title, long categoryId, int version) {}
    public record MergePreview(ArticleObject source, ArticleObject target, String aliases, long references,
                               long oldLinks, long favoriteUsers, long discussionComments) {}
    public record RollbackPreview(ArticleObject article, int selectedVersion, String restoredTitle, long references,
                                   long favoriteUsers, int newVersion) {}
}
