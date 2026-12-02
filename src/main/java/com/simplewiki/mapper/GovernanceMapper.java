package com.simplewiki.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface GovernanceMapper {
    @Select("""
            SELECT c.id, c.display_name, c.content, c.created_at,
              (SELECT COUNT(*) FROM comment_likes l WHERE l.comment_id = c.id) AS likes,
              EXISTS(SELECT 1 FROM comment_likes l WHERE l.comment_id = c.id AND l.username = #{user}) AS liked,
              COALESCE(c.username = #{user}, FALSE) AS owned
            FROM article_comments c JOIN articles a ON a.id = c.article_id
            WHERE (a.id = #{id} OR a.merged_into = #{id}) AND c.is_deleted = 0 ORDER BY c.id DESC
            """)
    Page<Comment> comments(Page<Comment> page, @Param("id") long id, @Param("user") String user);

    @Select("SELECT id FROM article_comments WHERE id = #{id} AND is_deleted = 0 FOR UPDATE")
    Long lockComment(long id);

    @Insert("""
            INSERT INTO comment_likes(comment_id, username) VALUES (#{id}, #{user})
            ON DUPLICATE KEY UPDATE comment_id = comment_likes.comment_id
            """)
    void like(@Param("id") long id, @Param("user") String user);

    @Delete("DELETE FROM comment_likes WHERE comment_id = #{id} AND username = #{user}")
    void unlike(@Param("id") long id, @Param("user") String user);

    @Insert("""
            INSERT INTO article_reports(article_id, username, kind, description)
            VALUES (#{id}, #{user}, #{kind}, #{description})
            """)
    void fileReport(@Param("id") long id, @Param("user") String user, @Param("kind") Kind kind,
                    @Param("description") String description);

    @Select("""
            <script>
            SELECT r.id, r.article_id, a.title, r.username, r.kind, r.description,
                r.status, r.feedback, r.reviewer, r.created_at, r.handled_at
            FROM article_reports r JOIN articles a ON a.id = r.article_id
            <where>
                <if test="user != null">r.username = #{user}</if>
                <if test="status != null">AND r.status = #{status}</if>
            </where>
            ORDER BY r.id DESC
            </script>
            """)
    Page<Report> reports(Page<Report> page, @Param("user") String user, @Param("status") Status status);

    @Select("""
            SELECT r.id, r.article_id, a.title, r.username, r.kind, r.description,
                r.status, r.feedback, r.reviewer, r.created_at, r.handled_at
            FROM article_reports r JOIN articles a ON a.id = r.article_id WHERE r.id = #{id}
            """)
    Report report(long id);

    @Update("""
            UPDATE article_reports SET status = #{status}, feedback = #{feedback}, reviewer = #{reviewer},
                handled_at = CURRENT_TIMESTAMP WHERE id = #{id} AND status = 'PENDING'
            """)
    int handle(@Param("id") long id, @Param("status") Status status, @Param("feedback") String feedback,
               @Param("reviewer") String reviewer);

    enum Kind { CORRECTION, REPORT }
    enum Status { PENDING, RESOLVED, DISMISSED }

    record Comment(long id, String displayName, String content, LocalDateTime createdAt,
                   long likes, boolean liked, boolean owned) {}
    record Report(long id, long articleId, String title, String username, Kind kind, String description,
                  Status status, String feedback, String reviewer, LocalDateTime createdAt, LocalDateTime handledAt) {}
}
