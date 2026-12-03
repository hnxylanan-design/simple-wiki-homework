package com.simplewiki.controller;

import com.simplewiki.auth.AuthService;
import com.simplewiki.auth.RequireRole;
import com.simplewiki.auth.UserRole;
import com.simplewiki.common.PageResult;
import com.simplewiki.common.Result;
import com.simplewiki.mapper.MaintenanceMapper;
import com.simplewiki.service.MaintenanceService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/maintenance")
@RequireRole(UserRole.ADMIN)
@RequiredArgsConstructor
public class MaintenanceController {
    private final MaintenanceService maintenance;
    private final AuthService auth;

    @PostMapping("/categorize")
    public Result<Void> categorize(@RequestBody CategorizeRequest body, HttpServletRequest request) {
        maintenance.categorize(body.articleIds(), body.categoryId(), actor(request));
        return Result.success("已重新归类", null);
    }

    @GetMapping("/merge/preview")
    public Result<MaintenanceService.MergePreview> previewMerge(@RequestParam long sourceId, @RequestParam long targetId) {
        return Result.success(maintenance.previewMerge(sourceId, targetId));
    }

    @PostMapping("/merge")
    public Result<Void> merge(@RequestBody MergeRequest body, HttpServletRequest request) {
        maintenance.merge(body.sourceId(), body.targetId(), body.sourceVersion(), body.targetVersion(), actor(request));
        return Result.success("已合并词条", null);
    }

    @GetMapping("/articles/{id}/rollback/preview")
    public Result<MaintenanceService.RollbackPreview> previewRollback(@PathVariable long id, @RequestParam int version) {
        return Result.success(maintenance.previewRollback(id, version));
    }

    @PostMapping("/articles/{id}/rollback")
    public Result<Void> rollback(@PathVariable long id, @RequestBody RollbackRequest body, HttpServletRequest request) {
        maintenance.rollback(id, body.version(), body.currentVersion(), actor(request));
        return Result.success("已发布回退内容", null);
    }

    @GetMapping("/operations")
    public Result<PageResult<MaintenanceMapper.Operation>> history(@RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size) {
        return Result.success(maintenance.history(current, size));
    }

    private String actor(HttpServletRequest request) {
        return auth.currentUser(request).username();
    }

    public record CategorizeRequest(List<Long> articleIds, long categoryId) {}
    public record MergeRequest(long sourceId, long targetId, int sourceVersion, int targetVersion) {}
    public record RollbackRequest(int version, int currentVersion) {}
}
