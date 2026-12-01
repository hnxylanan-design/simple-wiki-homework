package com.simplewiki.mapper;

import com.simplewiki.entity.Article;
import com.simplewiki.entity.ArticleSubmission;
import com.simplewiki.entity.ArticleSummary;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Optional;

@Mapper
public interface ArticleMapper {

    String SELECT_SUBMISSION = """
            SELECT id, slug, title, summary, body, status,
                   author_username, author_name,
                   reviewer_username, reviewer_name, reject_reason,
                   created_at, updated_at, reviewed_at
            FROM articles
            """;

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
            SELECT id, title, summary
            FROM articles
            WHERE status = 'PUBLISHED'
            ORDER BY id DESC
            LIMIT 100
            """)
    List<ArticleSummary> listPublished();

    @Select("""
            SELECT id, title, summary, body
            FROM articles
            WHERE id = #{id} AND status = 'PUBLISHED'
            """)
    Optional<Article> findPublishedById(@Param("id") long id);

    @Insert("""
            INSERT INTO articles (slug, title, summary, body, status, author_username, author_name)
            VALUES (#{slug}, #{title}, #{summary}, #{body}, #{status}, #{authorUsername}, #{authorName})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertPending(ArticleSubmission article);

    @Select(SELECT_SUBMISSION + "WHERE id = #{id}")
    Optional<ArticleSubmission> findById(@Param("id") long id);

    @Select(SELECT_SUBMISSION + "WHERE author_username = #{authorUsername} ORDER BY created_at DESC, id DESC")
    List<ArticleSubmission> findByAuthor(@Param("authorUsername") String authorUsername);

    @Select(SELECT_SUBMISSION + "WHERE status = 'PENDING' ORDER BY created_at ASC, id ASC")
    List<ArticleSubmission> findPending();

    @Update("""
            UPDATE articles
            SET status = 'PUBLISHED',
                reviewer_username = #{reviewerUsername},
                reviewer_name = #{reviewerName},
                reject_reason = NULL,
                reviewed_at = NOW()
            WHERE id = #{id} AND status = 'PENDING'
            """)
    int approvePending(@Param("id") long id,
                       @Param("reviewerUsername") String reviewerUsername,
                       @Param("reviewerName") String reviewerName);

    @Update("""
            UPDATE articles
            SET status = 'REJECTED',
                reviewer_username = #{reviewerUsername},
                reviewer_name = #{reviewerName},
                reject_reason = #{rejectReason},
                reviewed_at = NOW()
            WHERE id = #{id} AND status = 'PENDING'
            """)
    int rejectPending(@Param("id") long id,
                      @Param("reviewerUsername") String reviewerUsername,
                      @Param("reviewerName") String reviewerName,
                      @Param("rejectReason") String rejectReason);
}
