package com.simplewiki.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface MaintenanceMapper {
    @Insert("""
            INSERT INTO maintenance_operations(operation, actor, detail) VALUES (#{operation}, #{actor}, #{detail})
            """)
    void log(@Param("operation") String operation, @Param("actor") String actor, @Param("detail") String detail);

    @Select("SELECT id, operation, actor, detail, created_at FROM maintenance_operations ORDER BY id DESC")
    Page<Operation> history(Page<Operation> page);

    @Select("""
            SELECT COUNT(*) FROM articles a
            WHERE a.status = 'PUBLISHED' AND a.is_deleted = 0 AND a.revision_of IS NULL AND a.merged_into IS NULL
              AND (LOCATE(CONCAT('](#/article/', #{id}, ')'), a.body) > 0 OR EXISTS (
                  SELECT 1 FROM articles old WHERE old.merged_into = #{id}
                    AND LOCATE(CONCAT('](#/article/', old.id, ')'), a.body) > 0
              ))
            """)
    long referencingArticles(long id);

    @Select("""
            SELECT COUNT(DISTINCT f.username) FROM article_favorites f JOIN articles a ON a.id = f.article_id
            WHERE a.id = #{id} OR a.merged_into = #{id}
            """)
    long favoriteUsers(long id);

    @Select("SELECT COUNT(*) FROM articles WHERE merged_into = #{id}")
    long oldLinks(long id);

    @Select("""
            SELECT COUNT(*) FROM article_comments c JOIN articles a ON a.id = c.article_id
            WHERE (a.id = #{id} OR a.merged_into = #{id}) AND c.is_deleted = 0
            """)
    long comments(long id);

    @Update("UPDATE articles SET merged_into = #{target} WHERE id = #{source} OR merged_into = #{source}")
    void redirect(@Param("source") long source, @Param("target") long target);

    record Operation(long id, String operation, String actor, String detail, LocalDateTime createdAt) {}
}
