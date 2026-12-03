package com.simplewiki.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.simplewiki.entity.User;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface UserMapper extends BaseMapper<User> {
    @Select("SELECT * FROM users WHERE username = #{username} AND is_deleted = 0 FOR UPDATE")
    User lockActiveAccount(String username);

    @Select("SELECT id FROM users WHERE role = 'REVIEWER' AND is_deleted = 0 ORDER BY id FOR UPDATE")
    List<Long> lockActiveReviewers();

    @Update("""
            UPDATE users SET is_deleted = 1, display_name = '已注销用户', email = NULL
            WHERE id = #{id} AND is_deleted = 0
            """)
    void deactivate(long id);

    @Update("""
            UPDATE articles
            SET is_deleted = CASE WHEN status IN ('DRAFT', 'PENDING') THEN 2 ELSE is_deleted END,
                author_name = '已注销用户', updated_at = updated_at
            WHERE author_username = #{username}
            """)
    void closeAndAnonymizeArticles(String username);

    @Update("""
            UPDATE articles SET reviewer_name = '已注销用户', updated_at = updated_at
            WHERE reviewer_username = #{username}
            """)
    void anonymizeArticleReviewer(String username);

    @Update("""
            UPDATE article_comments SET display_name = '已注销用户', updated_at = updated_at
            WHERE username = #{username}
            """)
    void anonymizeComments(String username);

    @Update("""
            UPDATE editor_applications
            SET status = CASE WHEN status = 'PENDING' THEN 'WITHDRAWN' ELSE status END, display_name = '已注销用户'
            WHERE username = #{username}
            """)
    void withdrawAndAnonymizeApplications(String username);

    @Delete("DELETE FROM article_favorites WHERE username = #{username}")
    void deleteFavorites(String username);

    @Delete("DELETE FROM favorite_groups WHERE username = #{username}")
    void deleteFavoriteGroups(String username);

    @Delete("DELETE FROM article_views WHERE username = #{username}")
    void deleteViews(String username);

    @Delete("DELETE FROM user_notifications WHERE username = #{username}")
    void deleteNotifications(String username);
}
