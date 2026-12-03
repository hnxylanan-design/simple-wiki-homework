package com.simplewiki.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.simplewiki.entity.EditorApplication;
import com.simplewiki.entity.User;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

public interface EditorApplicationMapper extends BaseMapper<EditorApplication> {
    @Select("SELECT * FROM users WHERE username = #{username} AND is_deleted = 0 FOR UPDATE")
    User lockUserForApply(@Param("username") String username);

    @Update("""
            UPDATE users SET role = 'EDITOR'
            WHERE username = #{username} AND role = 'USER' AND is_deleted = 0
            """)
    int promoteToEditor(@Param("username") String username);

    @Update("UPDATE users SET role = 'USER' WHERE username = #{username} AND role = 'EDITOR' AND is_deleted = 0")
    int revokeEditor(String username);

    @Select("""
            SELECT username, display_name FROM users WHERE role = 'EDITOR' AND is_deleted = 0 ORDER BY username
            """)
    Page<EditorAccount> activeEditors(Page<EditorAccount> page);

    record EditorAccount(String username, String displayName) {}

    @Select("""
            <script>
            SELECT * FROM editor_applications
            WHERE is_deleted = 0
            <if test='status != ""'>AND status = #{status}</if>
            <if test='keyword != ""'>
                AND (username LIKE CONCAT('%', #{keyword}, '%') ESCAPE '!'
                    OR display_name LIKE CONCAT('%', #{keyword}, '%') ESCAPE '!')
            </if>
            ORDER BY CASE WHEN status = 'PENDING' THEN 0 ELSE 1 END,
                     CASE WHEN status = 'PENDING' THEN created_at END ASC,
                     id DESC
            </script>
            """)
    Page<EditorApplication> selectReviewPage(Page<EditorApplication> page, @Param("status") String status,
                                             @Param("keyword") String keyword);
}
