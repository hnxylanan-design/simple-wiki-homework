package com.simplewiki.mapper;

import com.simplewiki.entity.Article;
import com.simplewiki.entity.ArticleSummary;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Optional;

@Mapper
public interface ArticleMapper {

    @Select("""
            SELECT id, title, summary
            FROM articles
            WHERE status = 'PUBLISHED'
              AND (LOCATE(#{keyword}, title) > 0 OR LOCATE(#{keyword}, summary) > 0)
            ORDER BY title, id
            LIMIT 50
            """)
    List<ArticleSummary> searchPublished(@Param("keyword") String keyword);

    @Select("""
            SELECT id, title, summary, body
            FROM articles
            WHERE id = #{id} AND status = 'PUBLISHED'
            """)
    Optional<Article> findPublishedById(@Param("id") long id);
}
