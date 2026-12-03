package com.simplewiki.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.simplewiki.entity.ArticleComment;
import com.simplewiki.entity.CommentReport;
import com.simplewiki.mapper.GovernanceMapper.Status;
import com.simplewiki.vo.CommentReportGroupVO;
import com.simplewiki.vo.CommentReportGroupVO.CommentReportItem;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface CommentReportMapper {
    @Select("SELECT * FROM article_comments WHERE id = #{commentId} FOR UPDATE")
    ArticleComment lockComment(long commentId);

    @Select("""
            SELECT id FROM comment_reports
            WHERE username = #{username} AND comment_id = #{id} AND status = 'PENDING'
            LIMIT 1 FOR UPDATE
            """)
    Long pendingReport(@Param("id") long commentId, @Param("username") String username);

    @Insert("""
            INSERT INTO comment_reports(comment_id, username, kind, description)
            VALUES (#{id}, #{username}, #{kind}, #{description})
            """)
    void file(@Param("id") long commentId, @Param("username") String username,
              @Param("kind") CommentReport.Kind kind, @Param("description") String description);

    @Select("""
            SELECT MIN(id) AS first_id, MAX(id) AS last_id
            FROM comment_reports WHERE comment_id = #{commentId} AND status = 'PENDING'
            HAVING COUNT(*) > 0
            """)
    PendingBatch pendingBatch(long commentId);

    record PendingBatch(long firstId, long lastId) {}

    @Insert("""
            INSERT INTO user_notifications(username, message, destination, article_id)
            SELECT DISTINCT r.username, #{message}, 'ARTICLE', #{articleId}
            FROM comment_reports r JOIN users u ON u.username = r.username AND u.is_deleted = 0
            WHERE r.comment_id = #{id} AND r.handle_batch_id = #{batchId}
            """)
    void notifyReporters(@Param("id") long commentId, @Param("batchId") long batchId,
                         @Param("articleId") long articleId, @Param("message") String message);

    @Update("""
            UPDATE comment_reports
            SET status = #{status}, feedback = #{feedback}, reviewer = #{reviewer},
                handled_at = NOW(), handle_batch_id = #{batchId}
            WHERE comment_id = #{id} AND status = 'PENDING'
            """)
    void handle(@Param("id") long commentId, @Param("batchId") long batchId, @Param("status") Status status,
                @Param("feedback") String feedback, @Param("reviewer") String reviewer);

    @Select("SELECT COUNT(DISTINCT comment_id) FROM comment_reports WHERE status = 'PENDING'")
    long pendingCount();

    @Select("""
            <script>
            SELECT g.comment_id, c.article_id, a.title AS article_title, c.username AS comment_author_username,
                   c.display_name AS comment_author_name, c.content AS comment_content,
                   c.created_at AS comment_created_at, c.is_deleted AS comment_deleted,
                   g.status, g.report_count, g.latest_reported_at, r.reviewer, r.feedback, r.handled_at,
                   g.handle_batch_id, g.last_id
            FROM (
                SELECT comment_id, status, handle_batch_id, COUNT(*) AS report_count,
                       MAX(created_at) AS latest_reported_at, MAX(id) AS last_id
                FROM comment_reports
                <if test="status != null">WHERE status = #{status}</if>
                GROUP BY comment_id, status, handle_batch_id
            ) g
            JOIN comment_reports r ON r.id = g.last_id
            JOIN article_comments c ON c.id = g.comment_id
            JOIN articles a ON a.id = c.article_id
            ORDER BY g.latest_reported_at DESC, g.last_id DESC
            </script>
            """)
    Page<GroupRow> groups(Page<GroupRow> page, @Param("status") Status status);

    @Select("""
            <script>
            SELECT id, comment_id, username, kind, description, status, created_at, handle_batch_id
            FROM (
                SELECT r.*, ROW_NUMBER() OVER (
                    PARTITION BY comment_id, status, handle_batch_id ORDER BY id DESC
                ) AS item_rank
                FROM comment_reports r
                WHERE
                <foreach collection="groups" item="group" separator=" OR ">
                    (comment_id = #{group.commentId} AND status = #{group.status}
                     <choose>
                         <when test="group.handleBatchId != null">AND handle_batch_id = #{group.handleBatchId}</when>
                         <otherwise>AND handle_batch_id IS NULL</otherwise>
                     </choose>)
                </foreach>
            ) ranked
            WHERE item_rank &lt;= 5
            ORDER BY id DESC
            </script>
            """)
    List<CommentReport> reportsForGroups(@Param("groups") List<GroupRow> groups);

    @Select("""
            SELECT r.id, r.comment_id, r.username, r.kind, r.description, r.status, r.created_at, r.handle_batch_id
            FROM comment_reports anchor
            JOIN comment_reports r ON r.comment_id = anchor.comment_id AND r.status = anchor.status
                AND (r.handle_batch_id = anchor.handle_batch_id
                    OR (r.handle_batch_id IS NULL AND anchor.handle_batch_id IS NULL))
            WHERE anchor.id = #{id} AND anchor.status = #{status} AND r.id <= anchor.id
            ORDER BY r.id DESC
            """)
    Page<CommentReport> groupDetails(Page<CommentReport> page, @Param("id") long id, @Param("status") Status status);

    record GroupKey(long commentId, Status status, Long handleBatchId) {}

    record GroupRow(long commentId, long articleId, String articleTitle, String commentAuthorUsername,
                    String commentAuthorName, String commentContent, LocalDateTime commentCreatedAt,
                    boolean commentDeleted, Status status, long reportCount, LocalDateTime latestReportedAt,
                    String reviewer, String feedback, LocalDateTime handledAt, Long handleBatchId, long lastId) {
        public GroupKey key() {
            return new GroupKey(commentId, status, handleBatchId);
        }

        public CommentReportGroupVO toVO(List<CommentReportItem> reports) {
            return new CommentReportGroupVO(commentId, articleId, articleTitle, commentAuthorUsername, commentAuthorName,
                    commentContent, commentCreatedAt, commentDeleted, status, reportCount, latestReportedAt,
                    reviewer, feedback, handledAt, lastId, reports);
        }
    }
}
