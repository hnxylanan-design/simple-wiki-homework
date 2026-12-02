package com.simplewiki.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.InputText;
import com.simplewiki.dto.CategoryCreateRequest;
import com.simplewiki.entity.Category;
import com.simplewiki.mapper.ArticleMapper;
import com.simplewiki.mapper.CategoryMapper;
import com.simplewiki.mapper.MaintenanceMapper;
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
    private final MaintenanceMapper maintenance;

    @Override
    public List<Category> list() {
        return categories.selectList(Wrappers.<Category>lambdaQuery()
                .orderByAsc(Category::getSortOrder, Category::getId));
    }

    @Override
    @Transactional
    public Category create(CategoryCreateRequest request, String actor) {
        Category category = new Category();
        category.setName(InputText.required(request.name(), "分类名称", 64));
        Category parent = request.parentId() == null ? null : lockCategory(request.parentId());
        category.setParentId(request.parentId());
        category.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
        try {
            categories.insert(category);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(HttpStatus.CONFLICT, "分类名称已被使用");
        }
        maintenance.log("CATEGORY_CREATE", actor, "新增分类「" + category.getName() + "」"
                + (parent == null ? "" : "，上级「" + parent.getName() + "」") + "（#" + category.getId() + "）");
        return categories.selectById(category.getId());
    }

    @Override
    @Transactional
    public Category update(long id, CategoryCreateRequest request, String actor) {
        String name = InputText.required(request.name(), "分类名称", 64);
        Category category = lockCategory(id);
        if (request.parentId() != null && !request.parentId().equals(category.getParentId())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "此操作只修改名称或排序");
        }
        int sortOrder = request.sortOrder() == null ? category.getSortOrder() : request.sortOrder();
        try {
            categories.update(null, Wrappers.<Category>lambdaUpdate()
                    .eq(Category::getId, id)
                    .set(Category::getName, name)
                    .set(Category::getSortOrder, sortOrder));
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(HttpStatus.CONFLICT, "分类名称已被使用");
        }
        maintenance.log("CATEGORY_UPDATE", actor, "修改分类「" + category.getName() + "」为「"
                + name + "」（#" + id + "），排序 " + sortOrder);
        return categories.selectById(id);
    }

    @Override
    @Transactional
    public void delete(long id, String actor) {
        // 与投稿使用同一分类行锁，在检查引用到删除之间阻止新增引用。
        Category category = lockCategory(id);
        if (categories.exists(Wrappers.<Category>lambdaQuery().eq(Category::getParentId, id))) {
            throw new BusinessException(HttpStatus.CONFLICT, "请先处理该分类的子类");
        }
        if (articles.referencesCategory(id)) {
            throw new BusinessException(HttpStatus.CONFLICT, "仍有词条引用该分类");
        }
        categories.deleteById(id);
        maintenance.log("CATEGORY_DELETE", actor, "删除分类「" + category.getName() + "」（#" + id + "）");
    }

    private Category lockCategory(long id) {
        Category category = categories.selectOne(Wrappers.<Category>lambdaQuery()
                .eq(Category::getId, id).last("FOR UPDATE"));
        if (category == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "分类不存在");
        }
        return category;
    }
}
