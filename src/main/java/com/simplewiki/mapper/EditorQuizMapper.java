package com.simplewiki.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.simplewiki.entity.EditorQuizAttempt;
import com.simplewiki.entity.EditorQuizQuestion;
import com.simplewiki.vo.EditorQuizVO;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface EditorQuizMapper extends BaseMapper<EditorQuizAttempt> {
    @Select("""
            SELECT id, topic, question, option_a, option_b, option_c, option_d
            FROM editor_quiz_questions WHERE is_active = 1 ORDER BY RAND() LIMIT #{count}
            """)
    List<EditorQuizVO.Question> randomQuestions(int count);

    @Select("""
            SELECT * FROM editor_quiz_attempts WHERE username = #{username} ORDER BY id DESC LIMIT 1
            """)
    EditorQuizAttempt latestAttempt(String username);

    @Select("""
            <script>
            SELECT q.* FROM editor_quiz_attempts q
            WHERE q.username = #{username} AND q.passed = 1 AND q.submitted_at IS NOT NULL
            <if test="id != null">AND q.id = #{id}</if>
            AND NOT EXISTS (
                SELECT 1 FROM editor_applications a
                WHERE a.quiz_attempt_id = q.id
            )
            ORDER BY q.submitted_at DESC, q.id DESC LIMIT 1
            </script>
            """)
    EditorQuizAttempt passedAttempt(@Param("username") String username, @Param("id") Long id);

    @Update("""
            UPDATE editor_quiz_attempts SET passed = 0
            WHERE username = #{username} AND passed = 1
            """)
    void invalidatePassedAttempts(String username);

    @Select("""
            SELECT * FROM editor_quiz_attempts
            WHERE username = #{username} AND submitted_at IS NULL
            ORDER BY id DESC LIMIT 1 FOR UPDATE
            """)
    EditorQuizAttempt openAttempt(String username);

    @Select("""
            <script>
            SELECT id, topic, question, option_a, option_b, option_c, option_d
            FROM editor_quiz_questions WHERE is_active = 1 AND id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<EditorQuizVO.Question> questions(@Param("ids") List<Long> ids);

    @Update("""
            UPDATE editor_quiz_attempts SET score = 0, passed = 0, submitted_at = NOW()
            WHERE username = #{username} AND submitted_at IS NULL
            """)
    void closeOpenAttempts(String username);

    @Select("""
            SELECT * FROM editor_quiz_attempts WHERE id = #{id} AND username = #{username} FOR UPDATE
            """)
    EditorQuizAttempt lockAttempt(@Param("id") long id, @Param("username") String username);

    @Select("""
            <script>
            SELECT id, correct_option, explanation FROM editor_quiz_questions
            WHERE is_active = 1 AND id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<EditorQuizQuestion> answerKey(@Param("ids") List<Long> ids);

    @Update("""
            UPDATE editor_quiz_attempts SET score = #{score}, passed = #{passed}, submitted_at = #{submittedAt}
            WHERE id = #{id} AND submitted_at IS NULL
            """)
    void grade(@Param("id") long id, @Param("score") int score, @Param("passed") boolean passed,
               @Param("submittedAt") LocalDateTime submittedAt);
}
