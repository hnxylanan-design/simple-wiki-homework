GRANT SELECT ON simple_wiki.editor_quiz_questions TO 'wiki'@'127.0.0.1';
GRANT SELECT, INSERT, UPDATE ON simple_wiki.editor_quiz_attempts TO 'wiki'@'127.0.0.1';
GRANT SELECT, INSERT, UPDATE ON simple_wiki.comment_reports TO 'wiki'@'127.0.0.1';

-- 账号注销仅修改版本显示名，并清理该账号的通知。
GRANT UPDATE (author_name) ON simple_wiki.article_versions TO 'wiki'@'127.0.0.1';
GRANT DELETE ON simple_wiki.user_notifications TO 'wiki'@'127.0.0.1';
