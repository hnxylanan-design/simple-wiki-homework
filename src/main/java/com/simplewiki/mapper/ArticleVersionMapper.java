package com.simplewiki.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.simplewiki.entity.ArticleVersion;
import com.simplewiki.vo.RecentChangeVO;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface ArticleVersionMapper {
    @Insert("""
            INSERT INTO article_versions
                (article_id, version, title, summary, body, category_id, source_url, aliases, basic_info,
                 author_name, author_username, reviewed_at, change_note)
            SELECT id, version, title, summary, body, category_id, source_url, aliases, basic_info,
                   #{author}, #{username}, COALESCE(reviewed_at, created_at), #{note}
            FROM articles WHERE id = #{id}
            """)
    void snapshot(@Param("id") long id, @Param("author") String author, @Param("username") String username,
                  @Param("note") String note);

    @Select("""
            SELECT version, title, author_name, reviewed_at, change_note FROM article_versions
            WHERE article_id = #{id} ORDER BY version DESC
            """)
    List<ArticleVersion.Summary> history(long id);

    @Update("""
            UPDATE article_versions v JOIN articles a ON a.id = v.article_id
            SET v.author_name = '已注销用户'
            WHERE v.author_username = #{username}
               OR (v.author_username IS NULL AND a.author_username = #{username} AND v.author_name = #{oldDisplayName})
            """)
    void anonymizeAuthor(@Param("username") String username, @Param("oldDisplayName") String oldDisplayName);

    @Select("""
            <script>
            SELECT v.article_id, a.title, a.category_id, c.name AS category_name, v.version, v.author_name,
                   v.reviewed_at, v.change_note
            FROM article_versions v JOIN articles a ON a.id = v.article_id
            LEFT JOIN categories c ON c.id = a.category_id
            WHERE
            """ + ArticleMapper.PUBLIC_ARTICLE + """
            <if test="since != null">AND v.reviewed_at &gt;= #{since}</if>
            <if test="authorPattern != null">AND v.author_name LIKE #{authorPattern} ESCAPE '!'</if>
            <if test="categoryIds != null">
                AND a.category_id IN
                <foreach collection="categoryIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            </if>
            ORDER BY v.reviewed_at DESC, v.article_id DESC, v.version DESC
            </script>
            """)
    Page<RecentChangeVO> recentChanges(Page<RecentChangeVO> page, @Param("since") LocalDateTime since,
                                      @Param("categoryIds") Set<Long> categoryIds,
                                      @Param("authorPattern") String authorPattern);

    @Select("""
            SELECT article_id, version, title, summary, body, category_id, source_url, aliases, basic_info,
                   author_name, author_username, reviewed_at, change_note
            FROM article_versions WHERE article_id = #{id} AND version = #{version}
            """)
    ArticleVersion find(@Param("id") long id, @Param("version") int version);
}
