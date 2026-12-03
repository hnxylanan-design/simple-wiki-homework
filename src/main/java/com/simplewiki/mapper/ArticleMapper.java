package com.simplewiki.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.simplewiki.entity.ArticleEntity;
import com.simplewiki.vo.ArticlePublicVO;
import java.util.Set;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface ArticleMapper extends BaseMapper<ArticleEntity> {
    String PUBLIC_ARTICLE = """
            a.status = 'PUBLISHED' AND a.is_deleted = 0 AND a.revision_of IS NULL AND a.merged_into IS NULL
            """;

    @Select("""
            <script>
            SELECT a.id, a.title, a.summary, a.category_id, c.name AS category_name, a.source_url,
                   a.aliases, a.version,
            <choose>
                <when test='term != ""'>
                    CASE
                        WHEN a.title = #{term} THEN 'TITLE_EXACT'
                        WHEN a.title LIKE #{pattern} ESCAPE '!' THEN 'TITLE'
                        WHEN a.aliases LIKE #{pattern} ESCAPE '!' THEN 'ALIASES'
                        WHEN a.summary LIKE #{pattern} ESCAPE '!' THEN 'SUMMARY'
                        ELSE 'BODY'
                    END AS match_field,
                    CASE WHEN LOCATE(#{term}, a.body) > 0 THEN CONCAT(
                        IF(LOCATE(#{term}, a.body) > 41, '... ', ''),
                        SUBSTRING(a.body, GREATEST(1, LOCATE(#{term}, a.body) - 40), 150),
                        IF(CHAR_LENGTH(a.body) >= GREATEST(1, LOCATE(#{term}, a.body) - 40) + 150, ' ...', '')
                    ) END AS match_snippet
                </when>
                <otherwise>NULL AS match_field, NULL AS match_snippet</otherwise>
            </choose>
            FROM articles a LEFT JOIN categories c ON c.id = a.category_id AND c.is_deleted = 0
            WHERE
            """ + PUBLIC_ARTICLE + """
            <if test='term != ""'>
                AND (a.title = #{term} OR a.title LIKE #{pattern} ESCAPE '!'
                     OR a.aliases LIKE #{pattern} ESCAPE '!' OR a.summary LIKE #{pattern} ESCAPE '!'
                     OR a.body LIKE #{pattern} ESCAPE '!')
            </if>
            <if test="categoryIds != null">
                AND a.category_id IN
                <foreach collection="categoryIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            </if>
            ORDER BY
            <if test='term != ""'>
                CASE
                    WHEN a.title = #{term} THEN 1
                    WHEN a.title LIKE #{pattern} ESCAPE '!' THEN 2
                    WHEN a.aliases LIKE #{pattern} ESCAPE '!' THEN 3
                    WHEN a.summary LIKE #{pattern} ESCAPE '!' THEN 4
                    ELSE 5
                END,
                COALESCE(a.reviewed_at, a.updated_at, a.created_at) DESC,
            </if>
            a.id DESC
            </script>
            """)
    Page<ArticlePublicVO> selectPublicPage(Page<ArticlePublicVO> page, @Param("term") String term,
                                           @Param("pattern") String pattern, @Param("categoryIds") Set<Long> categoryIds);

    // 仅审核员列表需要读取已下架的记录。公开查询继续由逻辑删除过滤。
    @Select("""
            <script>
            SELECT * FROM articles
            <where>
                merged_into IS NULL AND
                <choose>
                    <when test='status == "OFFLINE"'>is_deleted = 1</when>
                    <when test='status != ""'>is_deleted = 0 AND status = #{status}</when>
                    <otherwise>is_deleted IN (0, 1) AND status &lt;&gt; 'DRAFT'</otherwise>
                </choose>
                <if test='keyword != ""'>
                    AND (title LIKE CONCAT('%', #{keyword}, '%') ESCAPE '!'
                        OR author_name LIKE CONCAT('%', #{keyword}, '%') ESCAPE '!'
                        OR author_username LIKE CONCAT('%', #{keyword}, '%') ESCAPE '!')
                </if>
                <if test='categoryId != null'>AND category_id = #{categoryId}</if>
            </where>
            ORDER BY CASE WHEN is_deleted = 0 AND status = 'PENDING' THEN 0 ELSE 1 END,
                     CASE WHEN is_deleted = 0 AND status = 'PENDING' THEN created_at END ASC,
                     id DESC
            </script>
            """)
    Page<ArticleEntity> selectReviewPage(Page<ArticleEntity> page, @Param("status") String status,
                                         @Param("keyword") String keyword, @Param("categoryId") Long categoryId);

    @Select("SELECT * FROM articles WHERE id = #{id} AND is_deleted = 0 FOR UPDATE")
    ArticleEntity lock(long id);

    @Update("""
            UPDATE articles SET title = #{change.title}, summary = #{change.summary}, body = #{change.body},
                category_id = #{change.categoryId}, aliases = #{change.aliases}, basic_info = #{change.basicInfo},
                status = #{change.status}, change_note = #{change.changeNote}, base_version = #{change.baseVersion}
            WHERE id = #{id} AND status = 'DRAFT' AND is_deleted = 0
            """)
    void saveDraft(@Param("id") long id, @Param("change") ArticleEntity change);

    @Select("""
            SELECT EXISTS(SELECT 1 FROM articles WHERE category_id = #{id}
                AND (is_deleted = 0 OR (is_deleted = 1 AND status IN ('PENDING', 'PUBLISHED'))))
            """)
    boolean referencesCategory(long id);

    // 1 表示审核员下架，2 表示作者撤回。两者都由普通查询的 is_deleted = 0 排除。
    @Update("""
            UPDATE articles SET is_deleted = 2
            WHERE id = #{id} AND author_username = #{username} AND status = 'PENDING' AND is_deleted = 0
            """)
    int withdraw(@Param("id") long id, @Param("username") String username);

    @Select("SELECT * FROM articles WHERE id = #{id} AND is_deleted IN (0, 1) FOR UPDATE")
    ArticleEntity selectRawById(@Param("id") long id);

    @Update("UPDATE articles SET is_deleted = 0 WHERE id = #{id} AND is_deleted = 1")
    int restore(@Param("id") long id);
}
