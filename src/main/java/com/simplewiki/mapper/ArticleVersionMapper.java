package com.simplewiki.mapper;

import com.simplewiki.entity.ArticleVersion;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface ArticleVersionMapper {
    @Insert("""
            INSERT INTO article_versions
                (article_id, version, title, summary, body, category_id, source_url, aliases, basic_info,
                 author_name, reviewed_at, change_note)
            SELECT id, version, title, summary, body, category_id, source_url, aliases, basic_info,
                   #{author}, COALESCE(reviewed_at, created_at), #{note}
            FROM articles WHERE id = #{id}
            """)
    void snapshot(@Param("id") long id, @Param("author") String author, @Param("note") String note);

    @Select("""
            SELECT version, title, author_name, reviewed_at, change_note FROM article_versions
            WHERE article_id = #{id} ORDER BY version DESC
            """)
    List<ArticleVersion.Summary> history(long id);

    @Select("SELECT * FROM article_versions WHERE article_id = #{id} AND version = #{version}")
    ArticleVersion find(@Param("id") long id, @Param("version") int version);
}
