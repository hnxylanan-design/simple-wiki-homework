package com.simplewiki.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface ActivityMapper {
    @Select("SELECT id, name FROM favorite_groups WHERE username = #{username} ORDER BY name, id")
    List<Group> groups(String username);

    @Insert("INSERT INTO favorite_groups(username, name) VALUES(#{user}, #{name})")
    void createGroup(@Param("user") String user, @Param("name") String name);

    @Select("SELECT id FROM favorite_groups WHERE username = #{user} AND id = #{id} FOR UPDATE")
    Long lockGroup(@Param("user") String user, @Param("id") long id);

    @Update("UPDATE favorite_groups SET name = #{name} WHERE username = #{user} AND id = #{id}")
    void renameGroup(@Param("user") String user, @Param("id") long id, @Param("name") String name);

    @Update("UPDATE article_favorites SET group_id = NULL WHERE username = #{user} AND group_id = #{id}")
    void ungroupFavorites(@Param("user") String user, @Param("id") long id);

    @Delete("DELETE FROM favorite_groups WHERE username = #{user} AND id = #{id}")
    void deleteGroup(@Param("user") String user, @Param("id") long id);

    @Select("""
            <script>
            SELECT a.id AS article_id, a.title, c.name AS category_name, f.group_id, f.note, f.updated_at
            FROM article_favorites f JOIN articles a ON a.id = f.article_id
            LEFT JOIN categories c ON c.id = a.category_id
            WHERE f.username = #{user} AND a.status = 'PUBLISHED' AND a.is_deleted = 0
                AND a.revision_of IS NULL AND (a.merged_into IS NULL OR EXISTS (
                    SELECT 1 FROM articles kept WHERE kept.id = a.merged_into AND kept.is_deleted = 0
                ))
            <if test="groupId != null">
                <choose>
                    <when test="groupId == 0">AND f.group_id IS NULL</when>
                    <otherwise>AND f.group_id = #{groupId}</otherwise>
                </choose>
            </if>
            ORDER BY f.updated_at DESC, a.id DESC
            </script>
            """)
    Page<Favorite> favorites(Page<Favorite> page, @Param("user") String user, @Param("groupId") Long groupId);

    @Select("SELECT EXISTS(SELECT 1 FROM article_favorites WHERE username = #{user} AND article_id = #{id})")
    boolean isFavorite(@Param("user") String user, @Param("id") long id);

    @Insert("""
            INSERT INTO article_favorites(username, article_id) VALUES (#{user}, #{id})
            ON DUPLICATE KEY UPDATE article_id = article_favorites.article_id
            """)
    void favorite(@Param("user") String user, @Param("id") long id);

    @Update("""
            UPDATE article_favorites SET group_id = #{groupId}, note = #{note}
            WHERE username = #{user} AND article_id = #{id}
            """)
    void editFavorite(@Param("user") String user, @Param("id") long id,
                      @Param("groupId") Long groupId, @Param("note") String note);

    @Delete("DELETE FROM article_favorites WHERE username = #{user} AND article_id = #{id}")
    void unfavorite(@Param("user") String user, @Param("id") long id);

    @Insert("""
            INSERT INTO article_views(username, article_id) VALUES (#{user}, #{id})
            ON DUPLICATE KEY UPDATE viewed_at = CURRENT_TIMESTAMP
            """)
    void recordView(@Param("user") String user, @Param("id") long id);

    @Select("""
            SELECT a.id AS article_id, a.title, v.viewed_at
            FROM article_views v JOIN articles a ON a.id = v.article_id
            WHERE v.username = #{user} AND a.status = 'PUBLISHED' AND a.is_deleted = 0 AND a.revision_of IS NULL
              AND (a.merged_into IS NULL OR EXISTS (
                    SELECT 1 FROM articles kept WHERE kept.id = a.merged_into AND kept.is_deleted = 0
              ))
            ORDER BY v.viewed_at DESC, a.id DESC
            """)
    Page<Visit> history(Page<Visit> page, @Param("user") String user);

    @Delete("DELETE FROM article_views WHERE username = #{user}")
    void clearHistory(String user);

    @Insert("""
            INSERT INTO user_notifications(username, message, destination, article_id)
            VALUES (#{user}, #{message}, #{destination}, #{articleId})
            """)
    void notifyUser(@Param("user") String user, @Param("message") String message,
                    @Param("destination") String destination, @Param("articleId") Long articleId);

    @Select("""
            SELECT id, message, destination, article_id, created_at, read_at FROM user_notifications
            WHERE username = #{user} ORDER BY id DESC
            """)
    Page<Notification> notifications(Page<Notification> page, @Param("user") String user);

    @Select("SELECT COUNT(*) FROM user_notifications WHERE username = #{user} AND read_at IS NULL")
    long unread(String user);

    @Update("""
            UPDATE user_notifications SET read_at = CURRENT_TIMESTAMP
            WHERE username = #{user} AND read_at IS NULL AND (#{id} IS NULL OR id = #{id})
            """)
    void readNotifications(@Param("user") String user, @Param("id") Long id);

    record Group(long id, String name) {}
    record Favorite(long articleId, String title, String categoryName, Long groupId, String note, LocalDateTime updatedAt) {}
    record Visit(long articleId, String title, LocalDateTime viewedAt) {}
    record Notification(long id, String message, String destination, Long articleId, LocalDateTime createdAt, LocalDateTime readAt) {}
}
