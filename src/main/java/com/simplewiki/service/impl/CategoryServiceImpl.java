package com.simplewiki.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.simplewiki.common.BusinessException;
import com.simplewiki.dto.CategoryCreateRequest;
import com.simplewiki.entity.ArticleEntity;
import com.simplewiki.entity.Category;
import com.simplewiki.mapper.ArticleMapper;
import com.simplewiki.mapper.CategoryMapper;
import com.simplewiki.service.CategoryService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {
    private final CategoryMapper categories;
    private final ArticleMapper articles;

    @Override
    public List<Category> list() {
        return categories.selectList(Wrappers.<Category>lambdaQuery()
                .orderByAsc(Category::getSortOrder, Category::getId));
    }

    @Override
    public Category create(CategoryCreateRequest request) {
        Category category = new Category();
        category.setName(requireName(request));
        category.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
        try {
            categories.insert(category);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(HttpStatus.CONFLICT, "分类名称已被使用");
        }
        return categories.selectById(category.getId());
    }

    @Override
    @Transactional
    public Category update(long id, CategoryCreateRequest request) {
        String name = requireName(request);
        Category category = lockCategory(id);
        int sortOrder = request.sortOrder() == null ? category.getSortOrder() : request.sortOrder();
        try {
            categories.update(null, Wrappers.<Category>lambdaUpdate()
                    .eq(Category::getId, id)
                    .set(Category::getName, name)
                    .set(Category::getSortOrder, sortOrder));
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(HttpStatus.CONFLICT, "分类名称已被使用");
        }
        return categories.selectById(id);
    }

    @Override
    @Transactional
    public void delete(long id) {
        // 与投稿使用同一分类行锁，在检查引用到删除之间阻止新增引用。
        lockCategory(id);
        if (articles.selectCount(Wrappers.<ArticleEntity>lambdaQuery().eq(ArticleEntity::getCategoryId, id)) > 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "仍有词条引用该分类");
        }
        categories.deleteById(id);
    }

    private Category lockCategory(long id) {
        Category category = categories.selectOne(Wrappers.<Category>lambdaQuery()
                .eq(Category::getId, id).last("FOR UPDATE"));
        if (category == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "分类不存在");
        }
        return category;
    }

    private String requireName(CategoryCreateRequest request) {
        String name = request == null || request.name() == null ? "" : request.name().strip();
        if (name.isEmpty() || name.codePointCount(0, name.length()) > 64) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "分类名称须为 1 至 64 个字符");
        }
        return name;
    }
}
