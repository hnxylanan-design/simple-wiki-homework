package com.simplewiki.controller;

import com.simplewiki.auth.AuthService;
import com.simplewiki.auth.RequireRole;
import com.simplewiki.common.PageResult;
import com.simplewiki.common.Result;
import com.simplewiki.mapper.ActivityMapper;
import com.simplewiki.service.ActivityService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
@RequireRole
@RequiredArgsConstructor
public class ActivityController {
    private final ActivityService activity;
    private final AuthService auth;

    @GetMapping("/favorite-groups")
    public Result<List<ActivityMapper.Group>> groups(HttpServletRequest request) {
        return Result.success(activity.groups(user(request)));
    }

    @PostMapping("/favorite-groups")
    public Result<Void> createGroup(@RequestBody GroupRequest body, HttpServletRequest request) {
        activity.saveGroup(user(request), null, body.name());
        return Result.success("已新建收藏分组", null);
    }

    @PutMapping("/favorite-groups/{id}")
    public Result<Void> renameGroup(@PathVariable long id, @RequestBody GroupRequest body, HttpServletRequest request) {
        activity.saveGroup(user(request), id, body.name());
        return Result.success("已更新分组", null);
    }

    @DeleteMapping("/favorite-groups/{id}")
    public Result<Void> deleteGroup(@PathVariable long id, HttpServletRequest request) {
        activity.deleteGroup(user(request), id);
        return Result.success("已删除分组，组内词条移至未分组", null);
    }

    @GetMapping("/favorites")
    public Result<PageResult<ActivityMapper.Favorite>> favorites(@RequestParam(required = false) Long groupId,
            @RequestParam(defaultValue = "1") long current, @RequestParam(defaultValue = "10") long size,
            HttpServletRequest request) {
        return Result.success(activity.favorites(user(request), groupId, current, size));
    }

    @GetMapping("/favorites/{id}")
    public Result<Boolean> favorite(@PathVariable long id, HttpServletRequest request) {
        return Result.success(activity.favorite(user(request), id));
    }

    @PostMapping("/favorites/{id}")
    public Result<Void> addFavorite(@PathVariable long id, HttpServletRequest request) {
        activity.addFavorite(user(request), id);
        return Result.success("已收藏", null);
    }

    @PutMapping("/favorites/{id}")
    public Result<Void> editFavorite(@PathVariable long id, @RequestBody FavoriteRequest body,
                                     HttpServletRequest request) {
        activity.editFavorite(user(request), id, body.groupId(), body.note());
        return Result.success("已保存收藏信息", null);
    }

    @DeleteMapping("/favorites/{id}")
    public Result<Void> removeFavorite(@PathVariable long id, HttpServletRequest request) {
        activity.removeFavorite(user(request), id);
        return Result.success("已取消收藏", null);
    }

    @GetMapping("/history")
    public Result<PageResult<ActivityMapper.Visit>> history(@RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size, HttpServletRequest request) {
        return Result.success(activity.history(user(request), current, size));
    }

    @PostMapping("/history/{id}")
    public Result<Void> record(@PathVariable long id, HttpServletRequest request) {
        activity.record(user(request), id);
        return Result.success(null);
    }

    @DeleteMapping("/history")
    public Result<Void> clearHistory(HttpServletRequest request) {
        activity.clearHistory(user(request));
        return Result.success("已清空浏览历史", null);
    }

    @GetMapping("/notifications")
    public Result<PageResult<ActivityMapper.Notification>> notifications(@RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size, HttpServletRequest request) {
        return Result.success(activity.notifications(user(request), current, size));
    }

    @GetMapping("/notifications/unread")
    public Result<Long> unread(HttpServletRequest request) {
        return Result.success(activity.unread(user(request)));
    }

    @PostMapping("/notifications/read")
    public Result<Void> read(@RequestParam(required = false) Long id, HttpServletRequest request) {
        activity.markRead(user(request), id);
        return Result.success(null);
    }

    private String user(HttpServletRequest request) {
        return auth.currentUser(request).username();
    }

    public record GroupRequest(String name) {}
    public record FavoriteRequest(Long groupId, String note) {}
}
