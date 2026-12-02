package com.simplewiki.service;

import com.simplewiki.dto.CategoryCreateRequest;
import com.simplewiki.entity.Category;
import java.util.List;

public interface CategoryService {
    List<Category> list();
    Category create(CategoryCreateRequest request);
    Category update(long id, CategoryCreateRequest request);
    void delete(long id);
}
