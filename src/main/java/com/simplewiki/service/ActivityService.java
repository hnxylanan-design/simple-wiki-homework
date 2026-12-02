package com.simplewiki.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.simplewiki.common.BusinessException;
import com.simplewiki.common.InputText;
import com.simplewiki.common.PageResult;
import com.simplewiki.mapper.ActivityMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ActivityService {
    private final ActivityMapper activity;
    private final ArticleService articles;

    public List<ActivityMapper.Group> groups(String username) {
        return activity.groups(username);
    }

    @Transactional
    public void saveGroup(String username, Long id, String name) {
        String clean = InputText.required(name, "分组名称", 64);
        try {
            if (id == null) {
                activity.createGroup(username, clean);
            } else {
                requireGroup(username, id);
                activity.renameGroup(username, id, clean);
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(HttpStatus.CONFLICT, "分组名称已存在");
        }
    }

    @Transactional
    public void deleteGroup(String username, long id) {
        requireGroup(username, id);
        activity.ungroupFavorites(username, id);
        activity.deleteGroup(username, id);
    }

    private void requireGroup(String username, long id) {
        if (activity.lockGroup(username, id) == null) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "收藏分组不存在");
        }
    }

    public PageResult<ActivityMapper.Favorite> favorites(String user, Long groupId, long current, long size) {
        return PageResult.from(activity.favorites(page(current, size), user, groupId));
    }

    public boolean favorite(String user, long id) {
        return activity.isFavorite(user, articles.detail(id).id());
    }

    @Transactional
    public void addFavorite(String user, long id) {
        activity.favorite(user, articles.detail(id).id());
    }

    @Transactional
    public void editFavorite(String user, long id, Long groupId, String note) {
        if (groupId != null) requireGroup(user, groupId);
        if (!activity.isFavorite(user, id)) throw new BusinessException(HttpStatus.NOT_FOUND, "收藏不存在");
        activity.editFavorite(user, id, groupId, InputText.optional(note, "收藏备注", 500));
    }

    public void removeFavorite(String user, long id) {
        activity.unfavorite(user, id);
    }

    public void record(String user, long id) {
        activity.recordView(user, articles.detail(id).id());
    }

    public PageResult<ActivityMapper.Visit> history(String user, long current, long size) {
        return PageResult.from(activity.history(page(current, size), user));
    }

    public void clearHistory(String user) {
        activity.clearHistory(user);
    }

    public PageResult<ActivityMapper.Notification> notifications(String user, long current, long size) {
        return PageResult.from(activity.notifications(page(current, size), user));
    }

    public long unread(String user) {
        return activity.unread(user);
    }

    public void markRead(String user, Long id) {
        activity.readNotifications(user, id);
    }

    public static <T> Page<T> page(long current, long size) {
        if (current < 1 || size < 1 || size > 100 || current - 1 > Long.MAX_VALUE / size) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "分页参数超出有效范围");
        }
        return new Page<>(current, size);
    }
}
