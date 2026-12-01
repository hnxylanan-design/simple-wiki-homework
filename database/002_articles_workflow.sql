USE simple_wiki;

-- 为已初始化的 articles 表追加提交与审核流转字段（MySQL 8.0）
ALTER TABLE articles
    ADD COLUMN author_username VARCHAR(64) NULL AFTER status,
    ADD COLUMN author_name VARCHAR(64) NULL AFTER author_username,
    ADD COLUMN reviewer_username VARCHAR(64) NULL AFTER author_name,
    ADD COLUMN reviewer_name VARCHAR(64) NULL AFTER reviewer_username,
    ADD COLUMN reject_reason VARCHAR(500) NULL AFTER reviewer_name,
    ADD COLUMN created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP AFTER reject_reason,
    ADD COLUMN updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP AFTER created_at,
    ADD COLUMN reviewed_at DATETIME NULL AFTER updated_at,
    ADD KEY idx_articles_author_created (author_username, created_at),
    ADD KEY idx_articles_status_created (status, created_at);
