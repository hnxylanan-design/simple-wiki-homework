package com.simplewiki.controller;

import com.simplewiki.auth.AuthService;
import com.simplewiki.auth.RequireRole;
import com.simplewiki.auth.UserRole;
import com.simplewiki.common.Result;
import com.simplewiki.dto.CategoryCreateRequest;
import com.simplewiki.entity.Category;
import com.simplewiki.service.CategoryService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {
    private final CategoryService categories;
    private final AuthService auth;

    @GetMapping
    public Result<List<Category>> list() {
        return Result.success(categories.list());
    }

    @PostMapping
    @RequireRole(UserRole.ADMIN)
    public Result<Category> create(@RequestBody CategoryCreateRequest request, HttpServletRequest http) {
        return Result.success(categories.create(request, auth.currentUser(http).username()));
    }

    @PutMapping("/{id}")
    @RequireRole(UserRole.ADMIN)
    public Result<Category> update(@PathVariable long id, @RequestBody CategoryCreateRequest request, HttpServletRequest http) {
        return Result.success(categories.update(id, request, auth.currentUser(http).username()));
    }

    @PostMapping("/{id}/delete")
    @RequireRole(UserRole.ADMIN)
    public Result<Void> delete(@PathVariable long id, HttpServletRequest http) {
        categories.delete(id, auth.currentUser(http).username());
        return Result.success("已删除分类", null);
    }
}
